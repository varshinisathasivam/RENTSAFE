package com.rentsafe.auth.dto;

import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;

import java.time.Instant;

/**
 * Public user representation matching {@code web/src/types/index.ts} ({@code User})
 * with {@code password} strictly omitted.
 */
public record UserDto(
        String id,
        String name,
        String email,
        UserRole role,
        String phoneCountryCode,
        String phoneCallingCode,
        String phone,
        String avatarUrl,
        String bio,
        Instant createdAt,
        NotificationPreferences notificationPreferences,
        PrivacySettings privacySettings
) {
    public static UserDto from(User user) {
        return new UserDto(
                user.id(),
                user.name(),
                user.email(),
                user.role(),
                user.phoneCountryCode(),
                user.phoneCallingCode(),
                user.phone(),
                user.avatarUrl(),
                user.bio(),
                user.createdAt(),
                user.notificationPreferences(),
                user.privacySettings()
        );
    }
}
