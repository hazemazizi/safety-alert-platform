package com.safetyalert.gateway;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

/** Runs the real gateway in front of a stand-in user-service that echoes the path and token it receives. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.cloud.config.enabled=false",
        "eureka.client.enabled=false"
})
class ApiGatewayTests {

    private static final String ISSUER = "safety-alert-platform";

    private static final RSAKey KEY = newKey();
    private static final HttpServer USER_SERVICE = startUserService();

    @LocalServerPort
    private int port;

    private WebTestClient client;

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        String url = "http://localhost:" + USER_SERVICE.getAddress().getPort();
        registry.add("spring.cloud.discovery.client.simple.instances.user-service[0].uri", () -> url);
        registry.add("spring.security.oauth2.resourceserver.jwt.jwk-set-uri", () -> url + "/.well-known/jwks.json");
    }

    @AfterAll
    static void stopUserService() {
        USER_SERVICE.stop(0);
    }

    @BeforeEach
    void createClient() {
        client = WebTestClient.bindToServer().baseUrl("http://localhost:" + port).build();
    }

    @Test
    void loginRegisterAndPublicKeyNeedNoToken() {
        client.post().uri("/api/auth/login").exchange().expectStatus().isOk()
                .expectBody(String.class).isEqualTo("/api/auth/login null");
        client.post().uri("/api/auth/register").exchange().expectStatus().isOk();
        client.get().uri("/.well-known/jwks.json").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.keys.length()").isEqualTo(1);
    }

    @Test
    void rejectsMissingToken() {
        for (String path : new String[] {"/api/users/me", "/api/alerts/mine", "/api/analytics/summary", "/other"}) {
            client.get().uri(path).exchange().expectStatus().isUnauthorized();
        }
    }

    @Test
    void forwardsValidToken() throws JOSEException {
        String token = token(KEY, ISSUER, Instant.now().plusSeconds(60));
        get(token).expectStatus().isOk()
                .expectBody(String.class).isEqualTo("/api/users/me Bearer " + token);
    }

    @Test
    void rejectsForgedExpiredAndForeignTokens() throws JOSEException {
        Instant later = Instant.now().plusSeconds(60);
        get(token(newKey(), ISSUER, later)).expectStatus().isUnauthorized();
        get(token(KEY, ISSUER, Instant.now().minusSeconds(300))).expectStatus().isUnauthorized();
        get(token(KEY, "someone-else", later)).expectStatus().isUnauthorized();
    }

    @Test
    void answersPreflightOnlyForKnownOrigins() {
        for (String origin : new String[] {"http://localhost:4200", "http://localhost:3000"}) {
            preflight(origin).expectStatus().isOk()
                    .expectHeader().valueEquals("Access-Control-Allow-Origin", origin);
        }
        preflight("http://evil.example").expectStatus().isForbidden();
    }

    private WebTestClient.ResponseSpec get(String token) {
        return client.get().uri("/api/users/me").headers(headers -> headers.setBearerAuth(token)).exchange();
    }

    private WebTestClient.ResponseSpec preflight(String origin) {
        return client.options().uri("/api/users/me")
                .header("Origin", origin)
                .header("Access-Control-Request-Method", "GET")
                .header("Access-Control-Request-Headers", "authorization")
                .exchange();
    }

    private static String token(RSAKey key, String issuer, Instant expiresAt) throws JOSEException {
        SignedJWT jwt = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(KEY.getKeyID()).build(),
                new JWTClaimsSet.Builder().issuer(issuer).subject("1").claim("role", "CITIZEN")
                        .issueTime(Date.from(expiresAt.minusSeconds(60)))
                        .expirationTime(Date.from(expiresAt)).build());
        jwt.sign(new RSASSASigner(key));
        return jwt.serialize();
    }

    private static RSAKey newKey() {
        try {
            return new RSAKeyGenerator(2048).keyID("test").algorithm(JWSAlgorithm.RS256).generate();
        } catch (JOSEException e) {
            throw new IllegalStateException(e);
        }
    }

    private static HttpServer startUserService() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            server.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                boolean keys = path.equals("/.well-known/jwks.json");
                byte[] body = (keys ? new JWKSet(KEY.toPublicJWK()).toString()
                        : path + " " + exchange.getRequestHeaders().getFirst("Authorization"))
                        .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", keys ? "application/json" : "text/plain");
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
