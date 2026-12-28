package com.rentsafe.auth.security;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class JwtPropertiesTest {

    @Test
    void shouldApplySafeDefaultsWhenIssuerOrExpirationAreMissingOrInvalid() {
        JwtProperties nullDefaults = new JwtProperties("secret", null, 0, false);
        assertThat(nullDefaults.issuer()).isEqualTo("rentsafe-backend");
        assertThat(nullDefaults.expirationSeconds()).isEqualTo(3600L);

        JwtProperties blankDefaults = new JwtProperties("secret", "   ", -10, true);
        assertThat(blankDefaults.issuer()).isEqualTo("rentsafe-backend");
        assertThat(blankDefaults.expirationSeconds()).isEqualTo(3600L);
        assertThat(blankDefaults.allowEphemeralSecret()).isTrue();
    }

    @Test
    void shouldPreserveValidConfiguredValues() {
        JwtProperties custom = new JwtProperties("my-key", "custom-issuer", 7200, false);
        assertThat(custom.secret()).isEqualTo("my-key");
        assertThat(custom.issuer()).isEqualTo("custom-issuer");
        assertThat(custom.expirationSeconds()).isEqualTo(7200L);
        assertThat(custom.allowEphemeralSecret()).isFalse();
    }
}
