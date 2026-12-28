package com.rentsafe.auth.security;

import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Optional;
import java.util.UUID;

@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);
    private static final int MIN_KEY_BYTES = 32; // 256-bit HS256 minimum

    private final SecretKey signingKey;
    private final String issuer;
    private final long expirationSeconds;

    public JwtService(JwtProperties properties) {
        this.issuer = properties.issuer();
        this.expirationSeconds = properties.expirationSeconds();
        this.signingKey = initializeSigningKey(properties);
    }

    public IssuedToken generateToken(User user) {
        Instant now = Instant.now();
        Instant expiresAt = now.plusSeconds(expirationSeconds);
        String tokenId = UUID.randomUUID().toString();

        String token = Jwts.builder()
                .id(tokenId)
                .issuer(issuer)
                .subject(user.id())
                .claim("email", user.email())
                .claim("role", user.role().getValue())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiresAt))
                .signWith(signingKey)
                .compact();

        return new IssuedToken(token, tokenId, expirationSeconds, expiresAt);
    }

    public Optional<AuthenticatedUser> parseAndValidate(String token) {
        try {
            Claims claims = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(issuer)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            String userId = claims.getSubject();
            String email = claims.get("email", String.class);
            String rawRole = claims.get("role", String.class);
            String tokenId = claims.getId();
            Date expiration = claims.getExpiration();

            if (userId == null || email == null || rawRole == null || tokenId == null || expiration == null) {
                return Optional.empty();
            }

            UserRole role = UserRole.fromValue(rawRole);
            return Optional.of(new AuthenticatedUser(userId, email, role, tokenId, expiration.toInstant()));
        } catch (JwtException | IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    public long getExpirationSeconds() {
        return expirationSeconds;
    }

    private SecretKey initializeSigningKey(JwtProperties properties) {
        String rawSecret = properties.secret();
        if (rawSecret != null && !rawSecret.isBlank()) {
            byte[] keyBytes;
            try {
                keyBytes = Base64.getDecoder().decode(rawSecret.trim());
            } catch (IllegalArgumentException ex) {
                throw new IllegalStateException("JWT_SECRET must be a valid Base64-encoded 256-bit (or larger) key.", ex);
            }
            if (keyBytes.length < MIN_KEY_BYTES) {
                throw new IllegalStateException("JWT_SECRET must decode to at least 32 bytes (256 bits) for HS256.");
            }
            return Keys.hmacShaKeyFor(keyBytes);
        }

        if (properties.allowEphemeralSecret()) {
            byte[] generated = new byte[MIN_KEY_BYTES];
            new SecureRandom().nextBytes(generated);
            log.warn("JWT_SECRET is not set; generated an ephemeral in-memory signing key for local development. "
                    + "Tokens will be invalidated on restart.");
            return Keys.hmacShaKeyFor(generated);
        }

        throw new IllegalStateException(
                "JWT_SECRET environment variable must be configured when ephemeral secrets are disabled.");
    }

    public record IssuedToken(String token, String tokenId, long expiresInSeconds, Instant expiresAt) {
    }
}
