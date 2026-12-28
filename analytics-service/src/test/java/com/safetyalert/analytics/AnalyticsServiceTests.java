package com.safetyalert.analytics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import com.jayway.jsonpath.JsonPath;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.listener.AbstractMessageListenerContainer;
import org.springframework.amqp.rabbit.listener.RabbitListenerEndpointRegistry;
import org.springframework.amqp.rabbit.listener.api.ChannelAwareMessageListener;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Runs the whole service against a real, temporary PostgreSQL. Messages are handed to the listener as RabbitMQ
 * would deliver them, but RabbitMQ itself is not needed.
 */
@SpringBootTest(properties = {
        // Tests run on their own, even if a config server or registry happens to be running.
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false",
        "spring.rabbitmq.listener.simple.auto-startup=false"
})
@AutoConfigureMockMvc
class AnalyticsServiceTests {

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

        /** Stands in for real tokens: the token is the role. Signature checks are tested in the gateway. */
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> Jwt.withTokenValue(token).header("alg", "none").claim("role", token)
                    .subject(UUID.randomUUID().toString()).issuedAt(Instant.now()).build();
        }
    }

    @Autowired
    MockMvcTester mvc;

    @Autowired
    RabbitListenerEndpointRegistry listeners;

    @Autowired
    JdbcClient jdbc;

    @BeforeEach
    void deleteEvents() {
        jdbc.sql("DELETE FROM alert_events").update();
    }

    @Test
    void storesAnEventAsAlertServiceSendsIt() throws Exception {
        UUID alert = UUID.randomUUID();
        deliver(message(UUID.randomUUID().toString(), alert, "FIRE", "OPEN", Instant.parse("2026-01-02T03:04:05Z")));

        var row = jdbc.sql("SELECT * FROM alert_events").query().singleRow();
        assertThat(row).containsEntry("alert_id", alert).containsEntry("type", "FIRE")
                .containsEntry("severity", "HIGH").containsEntry("status", "OPEN")
                .containsEntry("latitude", 36.8).containsEntry("longitude", 10.18)
                .containsEntry("responder_id", null);
    }

    @Test
    void countsAMessageDeliveredTwiceOnlyOnce() throws Exception {
        Message message = message(UUID.randomUUID().toString(), UUID.randomUUID(), "FIRE", "OPEN", Instant.now());
        deliver(message);
        deliver(message);
        assertThat(this.<Integer>read("/api/analytics/summary", "$.total")).isEqualTo(1);
    }

    @Test
    void failsOnMessagesItCannotStoreSoThatTheyAreDeadLettered() {
        String id = UUID.randomUUID().toString();
        assertThatThrownBy(() -> deliver(message(null, UUID.randomUUID(), "FIRE", "OPEN", Instant.now())))
                .isInstanceOf(Exception.class);
        assertThatThrownBy(() -> deliver(message(id, UUID.randomUUID(), "FLOOD", "OPEN", Instant.now())))
                .isInstanceOf(Exception.class);
        assertThatThrownBy(() -> deliver(message(id, null, "FIRE", "OPEN", Instant.now())))
                .isInstanceOf(Exception.class);
        assertThat(jdbc.sql("SELECT count(*) FROM alert_events").query(Long.class).single()).isZero();
    }

    @Test
    void summarizesByCurrentStatusAndType() throws Exception {
        Instant now = Instant.now();
        alert("FIRE", now, null, null);
        alert("FIRE", now, 5, null);
        alert("MEDICAL", now, 5, 20);

        MvcTestResult summary = get("/api/analytics/summary", "RESPONDER");
        assertThat(summary).hasStatusOk().bodyJson().isStrictlyEqualTo("""
                {"total": 3,
                 "byStatus": {"OPEN": 1, "ACKNOWLEDGED": 1, "RESOLVED": 1},
                 "byType": {"FIRE": 2, "MEDICAL": 1, "ACCIDENT": 0, "THREAT": 0, "OTHER": 0}}""");
    }

    @Test
    void countsCreatedAlertsPerLocalDayIncludingEmptyDays() throws Exception {
        ZoneId tunis = ZoneId.of("Africa/Tunis");
        LocalDate today = LocalDate.now(tunis);
        // Half past midnight in Tunis is still the day before in UTC.
        alert("FIRE", today.atTime(0, 30).atZone(tunis).toInstant(), 5, 20);
        alert("FIRE", today.minusDays(2).atTime(23, 30).atZone(tunis).toInstant(), null, null);
        alert("FIRE", today.minusDays(3).atTime(12, 0).atZone(tunis).toInstant(), null, null);

        assertThat(this.<List<Integer>>read("/api/analytics/trend?days=3", "$[*].count")).containsExactly(1, 0, 1);
        assertThat(this.<List<String>>read("/api/analytics/trend?days=3", "$[*].date")).containsExactly(
                today.minusDays(2).toString(), today.minusDays(1).toString(), today.toString());
        assertThat(this.<List<Object>>read("/api/analytics/trend", "$")).hasSize(14);
        assertThat(get("/api/analytics/trend?days=0", "ADMIN")).hasStatus(400);
        assertThat(get("/api/analytics/trend?days=91", "ADMIN")).hasStatus(400);
    }

    @Test
    void measuresAverageAndMedianResponseTimes() throws Exception {
        Instant now = Instant.now();
        alert("FIRE", now, 1, 10);
        alert("FIRE", now, 2, 20);
        alert("FIRE", now, 9, null);
        alert("FIRE", now, null, null);

        String path = "/api/analytics/response-times";
        assertThat(this.<Double>read(path, "$.acknowledge.averageMinutes")).isCloseTo(4, within(0.001));
        assertThat(this.<Double>read(path, "$.acknowledge.medianMinutes")).isCloseTo(2, within(0.001));
        assertThat(this.<Double>read(path, "$.resolve.averageMinutes")).isCloseTo(15, within(0.001));
        assertThat(this.<Double>read(path, "$.resolve.medianMinutes")).isCloseTo(15, within(0.001));
    }

    @Test
    void hasNoResponseTimesWithoutAlerts() throws Exception {
        assertThat(this.<Double>read("/api/analytics/response-times", "$.acknowledge.averageMinutes")).isNull();
    }

    @Test
    void isOnlyForRespondersAndAdmins() {
        for (String path : List.of("summary", "trend", "response-times")) {
            assertThat(get("/api/analytics/" + path, null)).hasStatus(401);
            assertThat(get("/api/analytics/" + path, "CITIZEN")).hasStatus(403);
            assertThat(get("/api/analytics/" + path, "ADMIN")).hasStatusOk();
        }
    }

    /** Delivers the events of one alert, acknowledged and resolved after the given minutes, if any. */
    private void alert(String type, Instant created, Integer acknowledged, Integer resolved) throws Exception {
        UUID id = UUID.randomUUID();
        deliver(message(UUID.randomUUID().toString(), id, type, "OPEN", created));
        if (acknowledged != null) {
            deliver(message(UUID.randomUUID().toString(), id, type, "ACKNOWLEDGED",
                    created.plus(acknowledged, ChronoUnit.MINUTES)));
        }
        if (resolved != null) {
            deliver(message(UUID.randomUUID().toString(), id, type, "RESOLVED",
                    created.plus(resolved, ChronoUnit.MINUTES)));
        }
    }

    private void deliver(Message message) throws Exception {
        var container = (AbstractMessageListenerContainer) listeners.getListenerContainer("alert-events");
        ((ChannelAwareMessageListener) container.getMessageListener()).onMessage(message, null);
    }

    private static Message message(String messageId, UUID alertId, String type, String status, Instant occurredAt) {
        String json = """
                {"alertId": %s, "type": "%s", "severity": "HIGH", "status": "%s", "lat": 36.8, "lng": 10.18,
                 "reporterId": "%s", "responderId": null, "occurredAt": "%s"}"""
                .formatted(alertId == null ? null : "\"" + alertId + "\"", type, status, UUID.randomUUID(), occurredAt);
        return MessageBuilder.withBody(json.getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON).setMessageId(messageId).build();
    }

    private MvcTestResult get(String path, String role) {
        var request = mvc.get().uri(path);
        if (role != null) {
            request.header("Authorization", "Bearer " + role);
        }
        return request.exchange();
    }

    private <T> T read(String path, String jsonPath) throws Exception {
        MvcTestResult result = get(path, "RESPONDER");
        assertThat(result).hasStatusOk();
        return JsonPath.read(result.getResponse().getContentAsString(), jsonPath);
    }
}
