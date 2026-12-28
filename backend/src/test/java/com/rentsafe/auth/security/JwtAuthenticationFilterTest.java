package com.rentsafe.auth.security;

import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Instant;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

class JwtAuthenticationFilterTest {

    private JwtService jwtService;
    private TokenRevocationService revocationService;
    private JwtAuthenticationFilter filter;
    private User user;

    @BeforeEach
    void setUp() {
        String secret = Base64.getEncoder().encodeToString("rentsafe-test-jwt-secret-key-32b!".getBytes());
        JwtProperties props = new JwtProperties(secret, "rentsafe-backend", 3600, false);
        jwtService = new JwtService(props);
        revocationService = new TokenRevocationService();
        filter = new JwtAuthenticationFilter(jwtService, revocationService);
        user = new User(
                "usr-1", "Alice", "alice@test.local", "hash", UserRole.OWNER,
                "IN", "+91", "9876543210", null, "", Instant.now(),
                NotificationPreferences.defaults(), PrivacySettings.defaults()
        );
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldAuthenticateValidBearerToken() throws Exception {
        String token = jwtService.generateToken(user).token();
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/properties");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNotNull();
        AuthenticatedUser principal = (AuthenticatedUser) SecurityContextHolder.getContext()
                .getAuthentication().getPrincipal();
        assertThat(principal.id()).isEqualTo("usr-1");
        assertThat(principal.role()).isEqualTo(UserRole.OWNER);
    }

    @Test
    void shouldRejectRevokedBearerToken() throws Exception {
        JwtService.IssuedToken issued = jwtService.generateToken(user);
        revocationService.revoke(issued.tokenId(), issued.expiresAt());

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/v1/properties");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + issued.token());

        filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain());

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void shouldIgnoreMissingNonBearerAndInvalidHeaders() throws Exception {
        filter.doFilter(new MockHttpServletRequest("GET", "/api/v1/properties"),
                new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        MockHttpServletRequest basic = new MockHttpServletRequest("GET", "/api/v1/properties");
        basic.addHeader(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz");
        filter.doFilter(basic, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();

        MockHttpServletRequest malformed = new MockHttpServletRequest("GET", "/api/v1/properties");
        malformed.addHeader(HttpHeaders.AUTHORIZATION, "Bearer not.a.valid.jwt");
        filter.doFilter(malformed, new MockHttpServletResponse(), new MockFilterChain());
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
