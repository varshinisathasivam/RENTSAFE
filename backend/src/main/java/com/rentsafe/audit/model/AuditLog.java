package com.rentsafe.audit.model;

import com.rentsafe.auth.model.UserRole;

import java.time.Instant;

/**
 * Immutable append-only audit log entry.
 * Must never contain passwords, JWTs, reset tokens, signatures, or sensitive personal data.
 */
public record AuditLog(
        String id,
        String actorId,
        String actorName,
        UserRole actorRole,
        String action,
        AuditEntityType entityType,
        String entityId,
        Instant timestamp
) {
}
