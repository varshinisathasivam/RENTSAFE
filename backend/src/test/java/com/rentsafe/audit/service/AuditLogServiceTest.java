package com.rentsafe.audit.service;

import com.rentsafe.audit.dto.AuditLogDto;
import com.rentsafe.audit.model.AuditEntityType;
import com.rentsafe.audit.repository.InMemoryAuditLogRepository;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.ForbiddenException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AuditLogServiceTest {

    private AuditLogService auditLogService;

    private final AuthenticatedUser admin = new AuthenticatedUser("usr-admin", "admin@test.local", UserRole.ADMIN, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser owner = new AuthenticatedUser("usr-owner", "owner@test.local", UserRole.OWNER, "t2", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenant = new AuthenticatedUser("usr-tenant", "tenant@test.local", UserRole.TENANT, "t3", Instant.now().plusSeconds(3600));

    @BeforeEach
    void setUp() {
        auditLogService = new AuditLogService(new InMemoryAuditLogRepository());
    }

    @Test
    void shouldRecordAndFilterAuditLogsForAdminOnly() {
        AuditLogDto auth = auditLogService.record("usr-owner", "Owner One", UserRole.OWNER, "Signed in", AuditEntityType.AUTH, "usr-owner");
        auditLogService.record("usr-owner", "Owner One", UserRole.OWNER, "Added property \"Oakwood\"", AuditEntityType.PROPERTY, "prop-1");

        // Non-admin blocked from listing and fetching
        assertThatThrownBy(() -> auditLogService.list(null, null, null, null, 0, 20, owner))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> auditLogService.list(null, null, null, null, 0, 20, tenant))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> auditLogService.getById(auth.id(), owner))
                .isInstanceOf(ForbiddenException.class);

        // Admin filters by entityType and search
        PagedResponse<AuditLogDto> properties = auditLogService.list(AuditEntityType.PROPERTY, "prop-1", null, "oakwood", 0, 20, admin);
        assertThat(properties.totalElements()).isEqualTo(1);
        assertThat(properties.items().get(0).entityId()).isEqualTo("prop-1");

        assertThat(auditLogService.getById(auth.id(), admin).action()).isEqualTo("Signed in");
        assertThatThrownBy(() -> auditLogService.getById("missing-id", admin))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldFallbackToSystemActorAndSanitizeControlChars() {
        AuditLogDto entry = auditLogService.record("  ", null, UserRole.ADMIN, "  Boot\u0000 event  ", AuditEntityType.AUTH, "e\n1");
        assertThat(entry.actorId()).isEqualTo("system");
        assertThat(entry.actorName()).isEqualTo("System");
        assertThat(entry.action()).isEqualTo("Boot event");
        assertThat(entry.entityId()).isEqualTo("e1");
    }

    @Test
    void shouldRejectNullActorAndSupportActorFilteringAndPaginationBounds() {
        assertThatThrownBy(() -> auditLogService.list(null, null, null, null, 0, 10, null))
                .isInstanceOf(ForbiddenException.class);

        for (int i = 0; i < 5; i++) {
            auditLogService.record("actor-1", "Actor One", UserRole.OWNER, "Action " + i, AuditEntityType.PROPERTY, "p-" + i);
        }
        auditLogService.record("actor-2", "Actor Two", UserRole.TENANT, "Other action", AuditEntityType.RENTAL, "r-1");

        PagedResponse<AuditLogDto> page = auditLogService.list(null, null, "actor-1", null, 1, 2, admin);
        assertThat(page.totalElements()).isEqualTo(5);
        assertThat(page.totalPages()).isEqualTo(3);
        assertThat(page.items()).hasSize(2);

        PagedResponse<AuditLogDto> outOfRange = auditLogService.list(null, null, "actor-1", null, 10, 2, admin);
        assertThat(outOfRange.items()).isEmpty();
        assertThat(outOfRange.totalElements()).isEqualTo(5);
    }
}
