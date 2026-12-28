package com.rentsafe.auth.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.security.jwt")
public record JwtProperties(
        String secret,
        String issuer,
        long expirationSeconds,
        boolean allowEphemeralSecret
) {
    public JwtProperties {
        if (issuer == null || issuer.isBlank()) {
            issuer = "rentsafe-backend";
        }
        if (expirationSeconds <= 0) {
            expirationSeconds = 3600;
        }
    }
}
