package com.rentsafe.audit.repository;

import com.rentsafe.audit.model.AuditLog;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Thread-safe append-only in-memory {@link AuditLogRepository}.
 */
@Repository
public class InMemoryAuditLogRepository implements AuditLogRepository {

    private final CopyOnWriteArrayList<AuditLog> entries = new CopyOnWriteArrayList<>();

    @Override
    public AuditLog append(AuditLog auditLog) {
        entries.add(auditLog);
        return auditLog;
    }

    @Override
    public Optional<AuditLog> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return entries.stream()
                .filter(entry -> id.equals(entry.id()))
                .findFirst();
    }

    @Override
    public List<AuditLog> findAll() {
        return List.copyOf(entries);
    }

    /**
     * Test-only reset helper; never exposed via {@link AuditLogRepository} or HTTP endpoints.
     */
    public void clearForTests() {
        entries.clear();
    }
}
