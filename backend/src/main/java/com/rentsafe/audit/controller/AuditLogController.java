package com.rentsafe.audit.controller;

import com.rentsafe.audit.dto.AuditLogDto;
import com.rentsafe.audit.model.AuditEntityType;
import com.rentsafe.audit.service.AuditLogService;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin-only, read-only audit log endpoints.
 * Intentionally exposes NO POST, PUT, PATCH, or DELETE mappings.
 */
@RestController
@RequestMapping("/api/v1/audit-logs")
@PreAuthorize("hasRole('ADMIN')")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    @GetMapping
    public ApiResponse<PagedResponse<AuditLogDto>> list(
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) String actorId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser actor) {

        AuditEntityType parsedType = null;
        if (entityType != null && !entityType.isBlank()) {
            try {
                parsedType = AuditEntityType.fromValue(entityType);
            } catch (IllegalArgumentException ex) {
                throw new BadRequestException("Unsupported audit entity type: " + entityType);
            }
        }

        return ApiResponse.ok(auditLogService.list(parsedType, entityId, actorId, search, page, size, actor));
    }

    @GetMapping("/{id}")
    public ApiResponse<AuditLogDto> getById(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(auditLogService.getById(id, actor));
    }
}
