package com.rentsafe.audit.repository;

import com.rentsafe.audit.model.AuditLog;

import java.util.List;
import java.util.Optional;

/**
 * Append-only storage abstraction for audit logs.
 * Intentionally exposes NO update or delete methods to guarantee immutability.
 */
public interface AuditLogRepository {

    AuditLog append(AuditLog auditLog);

    Optional<AuditLog> findById(String id);

    List<AuditLog> findAll();
}
