package com.safetyalert.users;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.JsonPath;
import io.zonky.test.db.postgres.embedded.EmbeddedPostgres;
import java.io.IOException;
import java.util.UUID;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** Runs the whole service against a real, temporary PostgreSQL. No Docker needed. */
@SpringBootTest(properties = {
        "app.jwt.private-key-path=target/test-jwt-private.pem",
        "app.admin.email=admin@example.com",
        "app.admin.password=admin-password",
        // Tests run on their own, even if a config server or registry happens to be running.
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false"
})
@AutoConfigureMockMvc
class UserServiceTests {

    @TestConfiguration
    static class Database {

        @Bean(destroyMethod = "close")
        EmbeddedPostgres embeddedPostgres() throws IOException {
            return EmbeddedPostgres.start();
        }

        @Bean
        DataSource dataSource(EmbeddedPostgres postgres) {
            return postgres.getPostgresDatabase();
        }
    }

    @Autowired
    MockMvcTester mvc;

    @Test
    void registersThenLogsInAndReadsOwnProfile() {
        String email = newEmail();
        MvcTestResult registered = register(email.toUpperCase());
        assertThat(registered).hasStatus(201);
        assertThat(body(registered)).doesNotContainIgnoringCase("password");

        MvcTestResult me = call(HttpMethod.GET, "/api/users/me", login(email, "password123"), null);
        assertThat(me).hasStatusOk();
        assertThat(this.<String>read(me, "$.email")).isEqualTo(email);
        assertThat(this.<String>read(me, "$.role")).isEqualTo("CITIZEN");
    }

    @Test
    void rejectsDuplicateEmailIgnoringCase() {
        String email = newEmail();
        register(email);
        assertThat(register(email.toUpperCase())).hasStatus(409);
    }

    @Test
    void reportsEachInvalidField() {
        MvcTestResult result = call(HttpMethod.POST, "/api/auth/register", null,
                """
                {"email": "nope", "password": "short", "fullName": ""}""");
        assertThat(result).hasStatus(400);
        assertThat(this.<java.util.Map<String, String>>read(result, "$.errors"))
                .containsOnlyKeys("email", "password", "fullName");
    }

    @Test
    void ignoresRoleSentDuringRegistration() {
        MvcTestResult result = call(HttpMethod.POST, "/api/auth/register", null,
                """
                {"email": "%s", "password": "password123", "fullName": "Eve", "role": "ADMIN"}"""
                        .formatted(newEmail()));
        if (result.getResponse().getStatus() == 201) {
            assertThat(this.<String>read(result, "$.role")).isEqualTo("CITIZEN");
        } else {
            assertThat(result).hasStatus(400);
        }
    }

    @Test
    void givesTheSameAnswerForWrongPasswordAndUnknownEmail() {
        String email = newEmail();
        register(email);
        MvcTestResult wrongPassword = attemptLogin(email, "wrong-password");
        MvcTestResult unknownEmail = attemptLogin(newEmail(), "password123");
        assertThat(wrongPassword).hasStatus(401);
        assertThat(unknownEmail).hasStatus(401);
        assertThat(body(wrongPassword)).isEqualTo(body(unknownEmail));
    }

    @Test
    void rejectsMissingAndTamperedTokens() {
        assertThat(call(HttpMethod.GET, "/api/users/me", null, null)).hasStatus(401);

        String[] token = login("admin@example.com", "admin-password").split("\\.");
        String email = newEmail();
        register(email);
        String[] citizen = login(email, "password123").split("\\.");
        String forged = citizen[0] + "." + token[1] + "." + citizen[2];
        assertThat(call(HttpMethod.GET, "/api/users/me", forged, null)).hasStatus(401);
    }

    @Test
    void onlyAdminsListUsersAndGrantRoles() {
        String email = newEmail();
        String userId = read(register(email), "$.id");
        String citizen = login(email, "password123");
        String admin = login("admin@example.com", "admin-password");
        String rolePath = "/api/users/" + userId + "/role";
        String responder = "{\"role\": \"RESPONDER\"}";

        assertThat(call(HttpMethod.GET, "/api/users", citizen, null)).hasStatus(403);
        assertThat(call(HttpMethod.PUT, rolePath, citizen, responder)).hasStatus(403);

        assertThat(call(HttpMethod.GET, "/api/users", admin, null)).hasStatusOk();
        assertThat(call(HttpMethod.GET, "/api/users?size=1000", admin, null)).hasStatus(400);
        MvcTestResult changed = call(HttpMethod.PUT, rolePath, admin, responder);
        assertThat(changed).hasStatusOk();
        assertThat(this.<String>read(changed, "$.role")).isEqualTo("RESPONDER");
    }

    @Test
    void adminCannotChangeOwnRole() {
        String admin = login("admin@example.com", "admin-password");
        String id = read(call(HttpMethod.GET, "/api/users/me", admin, null), "$.id");
        assertThat(call(HttpMethod.PUT, "/api/users/" + id + "/role", admin, "{\"role\": \"CITIZEN\"}"))
                .hasStatus(409);
    }

    @Test
    void updatesProfile() {
        String email = newEmail();
        register(email);
        String token = login(email, "password123");
        assertThat(call(HttpMethod.PUT, "/api/users/me", token,
                "{\"fullName\": \"New Name\", \"phone\": \"+216 20 123 456\"}")).hasStatusOk();
        MvcTestResult me = call(HttpMethod.GET, "/api/users/me", token, null);
        assertThat(this.<String>read(me, "$.fullName")).isEqualTo("New Name");
        assertThat(this.<String>read(me, "$.phone")).isEqualTo("+216 20 123 456");
    }

    @Test
    void usersCannotSeeOrDeleteEachOthersContacts() {
        String ownerEmail = newEmail();
        String otherEmail = newEmail();
        register(ownerEmail);
        register(otherEmail);
        String owner = login(ownerEmail, "password123");
        String other = login(otherEmail, "password123");
        String path = "/api/users/me/contacts";

        MvcTestResult added = call(HttpMethod.POST, path, owner,
                "{\"name\": \"Sam\", \"phone\": \"20123456\", \"relationship\": \"Sibling\"}");
        assertThat(added).hasStatus(201);
        String contact = path + "/" + this.<String>read(added, "$.id");

        assertThat(body(call(HttpMethod.GET, path, other, null))).isEqualTo("[]");
        assertThat(call(HttpMethod.DELETE, contact, other, null)).hasStatus(404);
        assertThat(call(HttpMethod.DELETE, contact, owner, null)).hasStatus(204);
        assertThat(body(call(HttpMethod.GET, path, owner, null))).isEqualTo("[]");
    }

    @Test
    void publishesOnlyThePublicKey() {
        MvcTestResult result = call(HttpMethod.GET, "/.well-known/jwks.json", null, null);
        assertThat(result).hasStatusOk();
        assertThat(this.<java.util.Map<String, Object>>read(result, "$.keys[0]"))
                .containsKeys("n", "e", "kid")
                .doesNotContainKeys("d", "p", "q", "dp", "dq", "qi");
    }

    private static String newEmail() {
        return "user-" + UUID.randomUUID() + "@example.com";
    }

    private MvcTestResult register(String email) {
        return call(HttpMethod.POST, "/api/auth/register", null,
                """
                {"email": "%s", "password": "password123", "fullName": "Test User"}""".formatted(email));
    }

    private MvcTestResult attemptLogin(String email, String password) {
        return call(HttpMethod.POST, "/api/auth/login", null,
                """
                {"email": "%s", "password": "%s"}""".formatted(email, password));
    }

    private String login(String email, String password) {
        MvcTestResult result = attemptLogin(email, password);
        assertThat(result).hasStatusOk();
        return read(result, "$.accessToken");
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

    private static String body(MvcTestResult result) {
        try {
            return result.getResponse().getContentAsString();
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        }
    }

    private <T> T read(MvcTestResult result, String path) {
        return JsonPath.read(body(result), path);
    }
}
