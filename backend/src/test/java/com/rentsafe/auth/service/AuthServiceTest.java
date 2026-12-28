package com.rentsafe.auth.service;

import com.rentsafe.auth.dto.AuthResponse;
import com.rentsafe.auth.dto.ChangePasswordRequest;
import com.rentsafe.auth.dto.ForgotPasswordRequest;
import com.rentsafe.auth.dto.LoginRequest;
import com.rentsafe.auth.dto.RegisterRequest;
import com.rentsafe.auth.dto.ResetPasswordRequest;
import com.rentsafe.auth.dto.UpdateProfileRequest;
import com.rentsafe.auth.dto.UserDto;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.JwtProperties;
import com.rentsafe.auth.security.JwtService;
import com.rentsafe.auth.security.TokenRevocationService;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ConflictException;
import com.rentsafe.common.exception.ForbiddenException;
import com.rentsafe.common.exception.UnauthorizedException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuthServiceTest {

    private InMemoryUserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private AuthService authService;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = new InMemoryUserRepository();
        passwordEncoder = new BCryptPasswordEncoder();
        JwtService jwtService = new JwtService(new JwtProperties("", "rentsafe-test", 3600, true));
        TokenRevocationService revocationService = new TokenRevocationService();
        authService = new AuthService(userRepository, passwordEncoder, jwtService, revocationService, 30);
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    void shouldRegisterWithBcryptHashAndRejectDuplicateEmail() {
        RegisterRequest req = new RegisterRequest(
                "Priya Nair", "PRIYA@Example.Test", "StrongPass1!",
                UserRole.TENANT, "in", "+91", "9876543210"
        );

        AuthResponse response = authService.register(req);

        assertThat(response.token()).isNotBlank();
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.user().email()).isEqualTo("priya@example.test");
        assertThat(response.user().phoneCountryCode()).isEqualTo("IN");

        String storedHash = userRepository.findById(response.user().id()).orElseThrow().passwordHash();
        assertThat(storedHash).isNotEqualTo("StrongPass1!");
        assertThat(passwordEncoder.matches("StrongPass1!", storedHash)).isTrue();

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldBlockSelfRegistrationAsAdmin() {
        RegisterRequest req = new RegisterRequest(
                "Attacker", "bad@example.test", "StrongPass1!",
                UserRole.ADMIN, "US", "+1", "2025550100"
        );

        assertThatThrownBy(() -> authService.register(req))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void shouldRejectInvalidLoginCredentials() {
        authService.register(new RegisterRequest(
                "Alex Morgan", "alex@example.test", "Password123!",
                UserRole.OWNER, "US", "+1", "2025550173"
        ));

        assertThatThrownBy(() -> authService.login(new LoginRequest("alex@example.test", "WrongPass!")))
                .isInstanceOf(UnauthorizedException.class);
    }

    @Test
    void shouldSupportSingleUsePasswordResetTokenFlow() {
        authService.register(new RegisterRequest(
                "Daniel Vance", "daniel@example.test", "OldPass123!",
                UserRole.OWNER, "US", "+1", "2025550148"
        ));

        Optional<String> token = authService.initiatePasswordReset(new ForgotPasswordRequest("daniel@example.test"));
        assertThat(token).isPresent();

        authService.resetPassword(new ResetPasswordRequest(token.get(), "NewPass456!"));

        // Token cannot be reused
        assertThatThrownBy(() -> authService.resetPassword(new ResetPasswordRequest(token.get(), "AnotherPass!")))
                .isInstanceOf(BadRequestException.class);

        // Login succeeds with new password only
        AuthResponse loggedIn = authService.login(new LoginRequest("daniel@example.test", "NewPass456!"));
        assertThat(loggedIn.user().email()).isEqualTo("daniel@example.test");
    }

    @Test
    void shouldInvalidatePreviousResetTokenWhenNewResetRequested() {
        authService.register(new RegisterRequest(
                "Sam Lee", "sam@example.test", "OldPass123!",
                UserRole.TENANT, "US", "+1", "2025550101"
        ));

        String firstToken = authService.initiatePasswordReset(new ForgotPasswordRequest("sam@example.test"))
                .orElseThrow();
        String secondToken = authService.initiatePasswordReset(new ForgotPasswordRequest("sam@example.test"))
                .orElseThrow();

        assertThat(firstToken).isNotEqualTo(secondToken);

        // Older intercepted token must be rejected immediately once a newer token is issued.
        assertThatThrownBy(() -> authService.resetPassword(new ResetPasswordRequest(firstToken, "Hijacked1!")))
                .isInstanceOf(BadRequestException.class);

        // Latest token still succeeds.
        authService.resetPassword(new ResetPasswordRequest(secondToken, "ValidNew1!"));
        assertThat(authService.login(new LoginRequest("sam@example.test", "ValidNew1!")).token()).isNotBlank();
    }

    @Test
    void shouldUpdateMutableProfileFieldsAndValidateChangePassword() {
        AuthResponse created = authService.register(new RegisterRequest(
                "Elena Rostova", "elena@example.test", "InitPass1!",
                UserRole.MANAGER, "US", "+1", "2025550192"
        ));

        UserDto updated = userService.updateProfile(
                created.user().id(),
                new UpdateProfileRequest("Elena R.", "gb", "+44", "7700900077", null, "Property manager", null, null)
        );
        assertThat(updated.name()).isEqualTo("Elena R.");
        assertThat(updated.phoneCountryCode()).isEqualTo("GB");
        assertThat(updated.role()).isEqualTo(UserRole.MANAGER);

        assertThatThrownBy(() -> userService.changePassword(
                created.user().id(),
                new ChangePasswordRequest("WrongOld!", "NextPass2!")
        )).isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> userService.changePassword(
                created.user().id(),
                new ChangePasswordRequest("InitPass1!", "InitPass1!")
        )).isInstanceOf(BadRequestException.class);

        userService.changePassword(
                created.user().id(),
                new ChangePasswordRequest("InitPass1!", "NextPass2!")
        );
        assertThat(authService.login(new LoginRequest("elena@example.test", "NextPass2!")).token()).isNotBlank();
    }
}
