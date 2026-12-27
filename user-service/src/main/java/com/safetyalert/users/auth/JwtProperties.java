package com.safetyalert.users.auth;

import java.nio.file.Path;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("app.jwt")
public record JwtProperties(String issuer, Duration accessTokenTtl, Path privateKeyPath) {
}
