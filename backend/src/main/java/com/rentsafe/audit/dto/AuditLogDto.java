package com.rentsafe.audit.dto;

import com.rentsafe.audit.model.AuditEntityType;
import com.rentsafe.audit.model.AuditLog;
import com.rentsafe.auth.model.UserRole;

import java.time.Instant;

public record AuditLogDto(
        String id,
        String actorId,
        String actorName,
        UserRole actorRole,
        String action,
        AuditEntityType entityType,
        String entityId,
        Instant timestamp
) {
    public static AuditLogDto from(AuditLog log) {
        return new AuditLogDto(
                log.id(),
                log.actorId(),
                log.actorName(),
                log.actorRole(),
                log.action(),
                log.entityType(),
                log.entityId(),
                log.timestamp()
        );
    }
}
