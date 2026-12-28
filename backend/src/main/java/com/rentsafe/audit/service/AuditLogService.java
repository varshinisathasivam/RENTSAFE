package com.rentsafe.audit.service;

import com.rentsafe.audit.dto.AuditLogDto;
import com.rentsafe.audit.model.AuditEntityType;
import com.rentsafe.audit.model.AuditLog;
import com.rentsafe.audit.repository.AuditLogRepository;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.ForbiddenException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import com.rentsafe.common.util.TextSanitizer;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Append-only audit logging service.
 * Callers must never pass passwords, JWTs, reset tokens, signatures, or private phone numbers.
 */
@Service
public class AuditLogService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final AuditLogRepository auditLogRepository;

    public AuditLogService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    public AuditLogDto record(
            String actorId,
            String actorName,
            UserRole actorRole,
            String action,
            AuditEntityType entityType,
            String entityId) {

        String cleanAction = TextSanitizer.sanitize(action, 300);
        String cleanActorName = TextSanitizer.sanitize(actorName, 120);
        String cleanActorId = TextSanitizer.sanitize(actorId, 80);
        String cleanEntityId = TextSanitizer.sanitize(entityId, 80);

        AuditLog entry = new AuditLog(
                "aud-" + UUID.randomUUID(),
                cleanActorId.isBlank() ? "system" : cleanActorId,
                cleanActorName.isBlank() ? "System" : cleanActorName,
                actorRole,
                cleanAction,
                entityType,
                cleanEntityId,
                Instant.now()
        );

        return AuditLogDto.from(auditLogRepository.append(entry));
    }

    public PagedResponse<AuditLogDto> list(
            AuditEntityType entityType,
            String entityId,
            String actorId,
            String search,
            int page,
            int size,
            AuthenticatedUser actor) {

        requireAdmin(actor);

        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<AuditLogDto> filtered = auditLogRepository.findAll().stream()
                .filter(e -> entityType == null || e.entityType() == entityType)
                .filter(e -> entityId == null || entityId.isBlank() || entityId.trim().equals(e.entityId()))
                .filter(e -> actorId == null || actorId.isBlank() || actorId.trim().equals(e.actorId()))
                .filter(e -> query.isEmpty() || matchesSearch(e, query))
                .sorted(Comparator.comparing(AuditLog::timestamp).reversed())
                .map(AuditLogDto::from)
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());

        return new PagedResponse<>(
                filtered.subList(fromIndex, toIndex),
                safePage,
                safeSize,
                totalElements,
                totalPages,
                "timestamp",
                "desc"
        );
    }

    public AuditLogDto getById(String id, AuthenticatedUser actor) {
        requireAdmin(actor);
        return auditLogRepository.findById(id)
                .map(AuditLogDto::from)
                .orElseThrow(() -> new ResourceNotFoundException("Audit log not found."));
    }

    private void requireAdmin(AuthenticatedUser actor) {
        if (actor == null || actor.role() != UserRole.ADMIN) {
            throw new ForbiddenException("Only administrators can access audit logs.");
        }
    }

    private boolean matchesSearch(AuditLog log, String query) {
        return (log.action() != null && log.action().toLowerCase(Locale.ROOT).contains(query))
                || (log.actorName() != null && log.actorName().toLowerCase(Locale.ROOT).contains(query))
                || (log.entityId() != null && log.entityId().toLowerCase(Locale.ROOT).contains(query));
    }
}
