package com.rentsafe.auth.security;

import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class JwtServiceTest {

    private static String randomBase64Key(int byteLength) {
        byte[] bytes = new byte[byteLength];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    private User sampleUser() {
        return new User(
                "usr-test-1",
                "Test Tenant",
                "tenant@example.test",
                "hashed-password",
                UserRole.TENANT,
                "IN",
                "+91",
                "9876543210",
                null,
                "",
                Instant.now(),
                NotificationPreferences.defaults(),
                PrivacySettings.defaults()
        );
    }

    @Test
    void shouldGenerateAndValidateJwtWithConfiguredSecret() {
        String key = randomBase64Key(32);
        JwtService service = new JwtService(new JwtProperties(key, "rentsafe-test", 3600, false));

        JwtService.IssuedToken issued = service.generateToken(sampleUser());
        Optional<AuthenticatedUser> parsed = service.parseAndValidate(issued.token());

        assertThat(parsed).isPresent();
        assertThat(parsed.get().id()).isEqualTo("usr-test-1");
        assertThat(parsed.get().email()).isEqualTo("tenant@example.test");
        assertThat(parsed.get().role()).isEqualTo(UserRole.TENANT);
        assertThat(parsed.get().tokenId()).isEqualTo(issued.tokenId());
    }

    @Test
    void shouldRejectTamperedOrWrongIssuerTokens() {
        String key = randomBase64Key(32);
        JwtService issuerA = new JwtService(new JwtProperties(key, "issuer-a", 3600, false));
        JwtService issuerB = new JwtService(new JwtProperties(key, "issuer-b", 3600, false));

        JwtService.IssuedToken issued = issuerA.generateToken(sampleUser());

        assertThat(issuerB.parseAndValidate(issued.token())).isEmpty();
        assertThat(issuerA.parseAndValidate(issued.token() + "x")).isEmpty();
    }

    @Test
    void shouldFailFastWhenSecretMissingAndEphemeralDisabled() {
        assertThatThrownBy(() ->
                new JwtService(new JwtProperties("", "rentsafe-prod", 3600, false)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void shouldRejectWeakSecretShorterThan32Bytes() {
        String shortKey = randomBase64Key(16);
        assertThatThrownBy(() ->
                new JwtService(new JwtProperties(shortKey, "rentsafe-prod", 3600, false)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void shouldAllowEphemeralKeyInDevMode() {
        JwtService service = new JwtService(new JwtProperties("", "rentsafe-dev", 3600, true));
        JwtService.IssuedToken issued = service.generateToken(sampleUser());
        assertThat(service.parseAndValidate(issued.token())).isPresent();
    }
}
