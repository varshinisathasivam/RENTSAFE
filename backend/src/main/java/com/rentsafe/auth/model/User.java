package com.rentsafe.auth.model;

import java.time.Instant;

/**
 * Domain model for an authenticated RENTSAFE user.
 * Persistence mapping is intentionally deferred until Teammate 2 finalizes the database schema.
 */
public record User(
        String id,
        String name,
        String email,
        String passwordHash,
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
    public User withPasswordHash(String newPasswordHash) {
        return new User(
                id, name, email, newPasswordHash, role,
                phoneCountryCode, phoneCallingCode, phone,
                avatarUrl, bio, createdAt,
                notificationPreferences, privacySettings
        );
    }

    public User withProfileUpdates(
            String newName,
            String newPhoneCountryCode,
            String newPhoneCallingCode,
            String newPhone,
            String newAvatarUrl,
            String newBio,
            NotificationPreferences newNotificationPreferences,
            PrivacySettings newPrivacySettings
    ) {
        return new User(
                id, newName, email, passwordHash, role,
                newPhoneCountryCode, newPhoneCallingCode, newPhone,
                newAvatarUrl, newBio, createdAt,
                newNotificationPreferences, newPrivacySettings
        );
    }
}
