package com.rentsafe.auth.security;

import com.rentsafe.auth.model.UserRole;

import java.time.Instant;

public record AuthenticatedUser(
        String id,
        String email,
        UserRole role,
        String tokenId,
        Instant tokenExpiration
) {
}
