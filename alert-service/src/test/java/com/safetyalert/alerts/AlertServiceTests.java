package com.safetyalert.alerts;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;

import com.jayway.jsonpath.JsonPath;
import com.safetyalert.alerts.event.OutboxPublisher;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Runs the whole service against a real, temporary PostgreSQL, with RabbitMQ mocked. No Docker needed. */
@SpringBootTest(properties = {
        // Tests run on their own, even if a config server or registry happens to be running.
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        // The tests run the publisher themselves.
        "app.outbox.interval=1h"
})
@AutoConfigureMockMvc
class AlertServiceTests {

    @TestConfiguration
    static class TestBeans {

        @Bean(destroyMethod = "close")
        EmbeddedPostgres embeddedPostgres() throws IOException {
            return EmbeddedPostgres.start();
        }

        @Bean
        DataSource dataSource(EmbeddedPostgres postgres) {
            return postgres.getPostgresDatabase();
        }

        /** Stands in for real tokens: "ROLE.user-id". Signature checks are tested in the gateway. */
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> Jwt.withTokenValue(token).header("alg", "none")
                    .claim("role", token.substring(0, token.indexOf('.')))
                    .subject(token.substring(token.indexOf('.') + 1))
                    .issuedAt(Instant.now())
                    .build();
        }
    }

    @Autowired
    MockMvcTester mvc;

    @Autowired
    OutboxPublisher outbox;

    @MockitoBean
    RabbitTemplate rabbit;

    @Test
    void movesFromOpenToAcknowledgedToResolved() {
        String responder = newUser("RESPONDER");
        MvcTestResult reported = report(newUser("CITIZEN"), 10, 10);
        assertThat(reported).hasStatus(201);
        assertThat(this.<String>read(reported, "$.status")).isEqualTo("OPEN");
        String path = "/api/alerts/" + read(reported, "$.id");

        MvcTestResult acknowledged = call(HttpMethod.POST, path + "/acknowledge", responder, null);
        assertThat(acknowledged).hasStatusOk();
        assertThat(this.<String>read(acknowledged, "$.status")).isEqualTo("ACKNOWLEDGED");
        assertThat(this.<String>read(acknowledged, "$.responderId")).isEqualTo(idOf(responder));
        assertThat(this.<String>read(acknowledged, "$.acknowledgedAt")).isNotNull();

        MvcTestResult resolved = call(HttpMethod.POST, path + "/resolve", responder, null);
        assertThat(resolved).hasStatusOk();
        assertThat(this.<String>read(resolved, "$.status")).isEqualTo("RESOLVED");
        assertThat(this.<String>read(resolved, "$.resolvedAt")).isNotNull();
    }

    @Test
    void rejectsInvalidTransitions() {
        String responder = newUser("RESPONDER");
        String path = "/api/alerts/" + read(report(newUser("CITIZEN"), 10, 10), "$.id");

        assertThat(call(HttpMethod.POST, path + "/resolve", responder, null)).hasStatus(409);
        assertThat(call(HttpMethod.POST, path + "/acknowledge", responder, null)).hasStatusOk();
        assertThat(call(HttpMethod.POST, path + "/acknowledge", newUser("RESPONDER"), null)).hasStatus(409);
        assertThat(call(HttpMethod.POST, path + "/resolve", responder, null)).hasStatusOk();
        assertThat(call(HttpMethod.POST, path + "/resolve", responder, null)).hasStatus(409);

        String unknown = "/api/alerts/" + UUID.randomUUID() + "/acknowledge";
        assertThat(call(HttpMethod.POST, unknown, responder, null)).hasStatus(404);
    }

    @Test
    void publishesAnEventForEachChangeInOrderButNotForRejectedOnes() {
        rabbitIsUp();
        String citizen = newUser("CITIZEN");
        String responder = newUser("RESPONDER");
        String id = read(report(citizen, 10, 10), "$.id");
        call(HttpMethod.POST, "/api/alerts/" + id + "/resolve", responder, null);
        call(HttpMethod.POST, "/api/alerts/" + id + "/acknowledge", responder, null);
        call(HttpMethod.POST, "/api/alerts/" + id + "/resolve", responder, null);
        outbox.publishWaiting();

        List<Sent> events = eventsAbout(id);
        assertThat(events).extracting(Sent::routingKey)
                .containsExactly("alert.created", "alert.acknowledged", "alert.resolved");
        assertThat(events).extracting(Sent::messageId).doesNotHaveDuplicates().doesNotContainNull();
        assertThat(events.get(0).json()).contains(
                "\"type\":\"FIRE\"", "\"severity\":\"HIGH\"", "\"status\":\"OPEN\"", "\"lat\":10.0", "\"lng\":10.0",
                "\"reporterId\":\"" + idOf(citizen) + "\"", "\"responderId\":null");
        assertThat(events.get(1).json()).contains("\"responderId\":\"" + idOf(responder) + "\"");
        List<Instant> times = events.stream()
                .map(event -> Instant.parse(JsonPath.<String>read(event.json(), "$.occurredAt"))).toList();
        assertThat(times).isSorted();
    }

    @Test
    void deliversTheEventOnceWhenRabbitComesBack() {
        rabbitIsDown();
        MvcTestResult reported = report(newUser("CITIZEN"), 10, 10);
        assertThat(reported).hasStatus(201);
        String id = read(reported, "$.id");
        outbox.publishWaiting();
        outbox.publishWaiting();

        clearInvocations(rabbit);
        rabbitIsUp();
        outbox.publishWaiting();
        outbox.publishWaiting();
        assertThat(eventsAbout(id)).extracting(Sent::routingKey).containsExactly("alert.created");
    }

    @Test
    void sendsAgainWhenRabbitDoesNotConfirm() {
        rabbitAnswers(false);
        String id = read(report(newUser("CITIZEN"), 10, 10), "$.id");
        outbox.publishWaiting();

        clearInvocations(rabbit);
        rabbitIsUp();
        outbox.publishWaiting();
        assertThat(eventsAbout(id)).hasSize(1);
    }

    @Test
    void checksRoles() {
        String citizen = newUser("CITIZEN");
        String responder = newUser("RESPONDER");
        String path = "/api/alerts/" + read(report(citizen, 10, 10), "$.id");

        assertThat(call(HttpMethod.GET, "/api/alerts/mine", null, null)).hasStatus(401);
        assertThat(call(HttpMethod.POST, path + "/acknowledge", citizen, null)).hasStatus(403);
        assertThat(call(HttpMethod.POST, path + "/resolve", citizen, null)).hasStatus(403);
        assertThat(call(HttpMethod.GET, "/api/alerts/nearby?lat=10&lng=10", citizen, null)).hasStatus(403);
        assertThat(call(HttpMethod.GET, "/api/alerts", responder, null)).hasStatus(403);
        MvcTestResult page = call(HttpMethod.GET, "/api/alerts?size=1", newUser("ADMIN"), null);
        assertThat(page).hasStatusOk();
        assertThat(this.<List<Object>>read(page, "$.items")).hasSize(1);
    }

    @Test
    void reportersSeeOnlyTheirOwnAlerts() {
        String citizen = newUser("CITIZEN");
        String first = read(report(citizen, 10, 10), "$.id");
        String second = read(report(citizen, 10, 10), "$.id");
        report(newUser("CITIZEN"), 10, 10);

        MvcTestResult mine = call(HttpMethod.GET, "/api/alerts/mine", citizen, null);
        assertThat(this.<List<String>>read(mine, "$[*].id")).containsExactly(second, first);
    }

    @Test
    void findsOpenAlertsInsideTheCircleClosestFirst() {
        String citizen = newUser("CITIZEN");
        String responder = newUser("RESPONDER");
        String far = read(report(citizen, 36.8365, 10.1815), "$.id");       // about 3.3 km north
        String near = read(report(citizen, 36.8165, 10.1815), "$.id");      // about 1.1 km north
        report(citizen, 36.8465, 10.2315);                                  // in the box, 6.3 km away
        report(citizen, 36.9065, 10.1815);                                  // outside the box
        String taken = read(report(citizen, 36.8066, 10.1815), "$.id");
        call(HttpMethod.POST, "/api/alerts/" + taken + "/acknowledge", responder, null);

        String search = "/api/alerts/nearby?lat=36.8065&lng=10.1815";
        MvcTestResult open = call(HttpMethod.GET, search, responder, null);
        assertThat(this.<List<String>>read(open, "$[*].alert.id")).containsExactly(near, far);
        assertThat(this.<Double>read(open, "$[0].distanceKm")).isBetween(1.10, 1.12);

        MvcTestResult acknowledged = call(HttpMethod.GET, search + "&status=ACKNOWLEDGED", responder, null);
        assertThat(this.<List<String>>read(acknowledged, "$[*].alert.id")).containsExactly(taken);
        assertThat(this.<List<String>>read(
                call(HttpMethod.GET, search + "&radiusKm=2", responder, null), "$[*].alert.id"))
                .containsExactly(near);
    }

    @Test
    void findsAlertsAcrossThe180Meridian() {
        String id = read(report(newUser("CITIZEN"), -17, -179.99), "$.id");
        MvcTestResult result = call(HttpMethod.GET, "/api/alerts/nearby?lat=-17&lng=179.99",
                newUser("RESPONDER"), null);
        assertThat(this.<List<String>>read(result, "$[*].alert.id")).containsExactly(id);
    }

    @Test
    void rejectsInvalidInput() {
        String responder = newUser("RESPONDER");
        MvcTestResult result = call(HttpMethod.POST, "/api/alerts", responder,
                """
                {"severity": "LOW", "lat": 91, "lng": 10}""");
        assertThat(result).hasStatus(400);
        assertThat(this.<java.util.Map<String, String>>read(result, "$.errors")).containsOnlyKeys("type", "lat");
        assertThat(call(HttpMethod.POST, "/api/alerts", responder,
                """
                {"type": "FLOOD", "severity": "LOW", "lat": 1, "lng": 1}""")).hasStatus(400);
        for (String query : List.of("lat=91&lng=0", "lat=NaN&lng=0", "lat=0", "lat=0&lng=0&radiusKm=5000")) {
            assertThat(call(HttpMethod.GET, "/api/alerts/nearby?" + query, responder, null)).hasStatus(400);
        }
    }

    @Test
    void suggestsATypeAndSeverityWithTheRulesWhenNoAiIsSetUp() {
        String citizen = newUser("CITIZEN");
        MvcTestResult result = call(HttpMethod.POST, "/api/alerts/triage", citizen,
                """
                {"description": "Smoke coming out of the 3rd floor, an old lady is trapped inside"}""");
        assertThat(result).hasStatusOk();
        assertThat(this.<String>read(result, "$.type")).isEqualTo("FIRE");
        assertThat(this.<String>read(result, "$.severity")).isEqualTo("CRITICAL");
        assertThat(this.<String>read(result, "$.source")).isEqualTo("RULES");
        assertThat(this.<List<String>>read(result, "$.facts")).contains("Someone may be trapped");

        assertThat(call(HttpMethod.POST, "/api/alerts/triage", null,
                "{\"description\": \"There is a fire here\"}")).hasStatus(401);
        assertThat(call(HttpMethod.POST, "/api/alerts/triage", citizen, "{\"description\": \" \"}"))
                .hasStatus(400);
        assertThat(call(HttpMethod.POST, "/api/alerts/triage", citizen, "{\"description\": \"fire\"}"))
                .hasStatus(400);
    }

    @Test
    void limitsSuggestionsToTenAMinutePerUser() {
        String citizen = newUser("CITIZEN");
        String body = "{\"description\": \"There is a fire in the kitchen\"}";
        for (int i = 0; i < 10; i++) {
            assertThat(call(HttpMethod.POST, "/api/alerts/triage", citizen, body)).hasStatusOk();
        }
        assertThat(call(HttpMethod.POST, "/api/alerts/triage", citizen, body)).hasStatus(429);
        assertThat(call(HttpMethod.POST, "/api/alerts/triage", newUser("CITIZEN"), body)).hasStatusOk();
    }

    @Test
    void storesTheKeyFactsOfTheSuggestionWithTheReport() {
        String citizen = newUser("CITIZEN");
        MvcTestResult reported = call(HttpMethod.POST, "/api/alerts", citizen,
                """
                {"type": "FIRE", "severity": "CRITICAL", "description": "Smoke, old lady trapped",
                 "lat": 10, "lng": 10, "triageSource": "RULES", "suggestedType": "FIRE",
                 "suggestedSeverity": "HIGH", "keyFacts": ["Someone may be trapped", "Elderly person"]}""");
        assertThat(reported).hasStatus(201);
        assertThat(this.<List<String>>read(reported, "$.keyFacts"))
                .containsExactly("Someone may be trapped", "Elderly person");
        assertThat(this.<String>read(reported, "$.triageSource")).isEqualTo("RULES");

        MvcTestResult mine = call(HttpMethod.GET, "/api/alerts/mine", citizen, null);
        assertThat(this.<List<String>>read(mine, "$[0].keyFacts"))
                .containsExactly("Someone may be trapped", "Elderly person");
        assertThat(this.<List<String>>read(report(citizen, 10, 10), "$.keyFacts")).isEmpty();

        assertThat(call(HttpMethod.POST, "/api/alerts", citizen,
                """
                {"type": "FIRE", "severity": "HIGH", "lat": 10, "lng": 10, "triageSource": "AI",
                 "keyFacts": ["a", "b", "c", "d", "e", "f"]}""")).hasStatus(400);
        assertThat(call(HttpMethod.POST, "/api/alerts", citizen,
                """
                {"type": "FIRE", "severity": "HIGH", "lat": 10, "lng": 10, "triageSource": "AI",
                 "keyFacts": ["line one\\nline two"]}""")).hasStatus(400);
    }

    private record Sent(String routingKey, String messageId, String json) {
    }

    private void rabbitIsUp() {
        rabbitAnswers(true);
    }

    private void rabbitAnswers(boolean ack) {
        doAnswer(call -> call.<CorrelationData>getArgument(3).getFuture()
                .complete(new CorrelationData.Confirm(ack, null)))
                .when(rabbit).send(anyString(), anyString(), any(Message.class), any(CorrelationData.class));
    }

    private void rabbitIsDown() {
        doThrow(new AmqpConnectException(new IOException("down")))
                .when(rabbit).send(anyString(), anyString(), any(Message.class), any(CorrelationData.class));
    }

    /** Tests share one database, so events of other tests may be sent too: keep only this alert's. */
    private List<Sent> eventsAbout(String alertId) {
        ArgumentCaptor<String> keys = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Message> messages = ArgumentCaptor.forClass(Message.class);
        verify(rabbit, atLeastOnce()).send(eq("safetyalert.events"), keys.capture(), messages.capture(),
                any(CorrelationData.class));
        return IntStream.range(0, keys.getAllValues().size())
                .mapToObj(i -> new Sent(keys.getAllValues().get(i),
                        messages.getAllValues().get(i).getMessageProperties().getMessageId(),
                        new String(messages.getAllValues().get(i).getBody(), StandardCharsets.UTF_8)))
                .filter(sent -> sent.json().contains(alertId))
                .toList();
    }

    private static String newUser(String role) {
        return role + "." + UUID.randomUUID();
    }

    private static String idOf(String token) {
        return token.substring(token.indexOf('.') + 1);
    }

    private MvcTestResult report(String token, double lat, double lng) {
        return call(HttpMethod.POST, "/api/alerts", token,
                """
                {"type": "FIRE", "severity": "HIGH", "description": "Smoke", "lat": %s, "lng": %s}"""
                        .formatted(lat, lng));
    }

    private MvcTestResult call(HttpMethod method, String uri, String token, String json) {
        var request = mvc.method(method).uri(uri);
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return request.exchange();
    }

    private <T> T read(MvcTestResult result, String path) {
        try {
            return JsonPath.read(result.getResponse().getContentAsString(), path);
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }
}
