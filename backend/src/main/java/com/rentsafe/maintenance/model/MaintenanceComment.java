package com.rentsafe.maintenance.model;

import com.rentsafe.auth.model.UserRole;

import java.time.Instant;

public record MaintenanceComment(
        String id,
        String authorId,
        String authorName,
        UserRole authorRole,
        String text,
        Instant createdAt
) {
}
