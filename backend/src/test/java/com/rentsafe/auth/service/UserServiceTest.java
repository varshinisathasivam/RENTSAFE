package com.rentsafe.auth.service;

import com.rentsafe.auth.dto.ChangePasswordRequest;
import com.rentsafe.auth.dto.UpdateProfileRequest;
import com.rentsafe.auth.dto.UserDto;
import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UserServiceTest {

    private InMemoryUserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = new InMemoryUserRepository();
        passwordEncoder = new BCryptPasswordEncoder();
        userService = new UserService(userRepository, passwordEncoder);

        userRepository.save(new User(
                "usr-1", "Alice", "alice@test.local", passwordEncoder.encode("OldPass123!"),
                UserRole.TENANT, "IN", "+91", "9876543210", null, "Bio",
                Instant.now(), NotificationPreferences.defaults(), PrivacySettings.defaults()
        ));
    }

    @Test
    void shouldUpdateProfileWithValidHttpsAvatarUrl() {
        UserDto updated = userService.updateProfile("usr-1", new UpdateProfileRequest(
                "Alice Updated", "us", "+1", "555-0199",
                "https://example.com/avatar.png", "Updated bio", null, null
        ));

        assertThat(updated.name()).isEqualTo("Alice Updated");
        assertThat(updated.phoneCountryCode()).isEqualTo("US");
        assertThat(updated.avatarUrl()).isEqualTo("https://example.com/avatar.png");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "javascript:alert(1)",
            "data:image/png;base64,AAAA",
            "ftp://example.com/a.png",
            "https://",
            "not-a-url"
    })
    void shouldRejectUnsafeOrMalformedAvatarUrl(String badUrl) {
        assertThatThrownBy(() -> userService.updateProfile("usr-1", new UpdateProfileRequest(
                null, null, null, null, badUrl, null, null, null
        ))).isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldRejectOversizedAvatarUrl() {
        String oversized = "https://example.com/" + "a".repeat(490);
        assertThatThrownBy(() -> userService.updateProfile("usr-1", new UpdateProfileRequest(
                null, null, null, null, oversized, null, null, null
        ))).isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldChangePasswordAndRejectInvalidOrSamePassword() {
        assertThatThrownBy(() -> userService.changePassword("usr-1",
                new ChangePasswordRequest("WrongPass!", "NewPass123!")))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> userService.changePassword("usr-1",
                new ChangePasswordRequest("OldPass123!", "OldPass123!")))
                .isInstanceOf(BadRequestException.class);

        userService.changePassword("usr-1", new ChangePasswordRequest("OldPass123!", "NewPass123!"));
        User saved = userRepository.findById("usr-1").orElseThrow();
        assertThat(passwordEncoder.matches("NewPass123!", saved.passwordHash())).isTrue();
    }

    @Test
    void shouldThrowNotFoundForMissingUser() {
        assertThatThrownBy(() -> userService.getProfile("missing"))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
