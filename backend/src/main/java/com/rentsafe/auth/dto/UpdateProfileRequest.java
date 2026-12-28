package com.rentsafe.auth.dto;

import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import jakarta.validation.constraints.Size;

/**
 * Explicitly restricts profile updates to mutable user fields.
 * Immutable identity and privilege fields ({@code id}, {@code email}, {@code role},
 * {@code password}, {@code createdAt}) are never accepted here.
 */
public record UpdateProfileRequest(
        @Size(max = 120, message = "Full name must be 120 characters or fewer.")
        String name,

        @Size(max = 4, message = "Country code must be 4 characters or fewer.")
        String phoneCountryCode,

        @Size(max = 8, message = "Calling code must be 8 characters or fewer.")
        String phoneCallingCode,

        @Size(max = 32, message = "Phone number must be 32 characters or fewer.")
        String phone,

        @Size(max = 500, message = "Avatar URL must be 500 characters or fewer.")
        String avatarUrl,

        @Size(max = 500, message = "Bio must be 500 characters or fewer.")
        String bio,

        NotificationPreferences notificationPreferences,

        PrivacySettings privacySettings
) {
}
