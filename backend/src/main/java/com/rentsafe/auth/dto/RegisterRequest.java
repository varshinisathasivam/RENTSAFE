package com.rentsafe.auth.dto;

import com.rentsafe.auth.model.UserRole;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "Full name is required.")
        @Size(max = 120, message = "Full name must be 120 characters or fewer.")
        String name,

        @NotBlank(message = "Email is required.")
        @Email(message = "Please enter a valid email address.")
        @Size(max = 254, message = "Email must be 254 characters or fewer.")
        String email,

        @NotBlank(message = "Password is required.")
        @Size(min = 6, max = 128, message = "Password must be between 6 and 128 characters.")
        String password,

        UserRole role,

        @Size(max = 4, message = "Country code must be 4 characters or fewer.")
        String phoneCountryCode,

        @Size(max = 8, message = "Calling code must be 8 characters or fewer.")
        String phoneCallingCode,

        @Size(max = 32, message = "Phone number must be 32 characters or fewer.")
        String phone
) {
}
