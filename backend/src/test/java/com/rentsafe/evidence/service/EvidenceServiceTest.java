package com.rentsafe.evidence.service;

import com.rentsafe.audit.repository.InMemoryAuditLogRepository;
import com.rentsafe.audit.service.AuditLogService;
import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ConflictException;
import com.rentsafe.common.exception.ForbiddenException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import com.rentsafe.evidence.dto.EvidenceDto;
import com.rentsafe.evidence.model.EvidenceItem;
import com.rentsafe.evidence.repository.EvidenceRepository;
import com.rentsafe.evidence.repository.InMemoryEvidenceRepository;
import com.rentsafe.evidence.storage.EvidenceStorageService;
import com.rentsafe.evidence.storage.LocalEvidenceStorageService;
import com.rentsafe.inspection.model.AcknowledgementRecord;
import com.rentsafe.inspection.model.ConditionRating;
import com.rentsafe.inspection.model.Inspection;
import com.rentsafe.inspection.model.InspectionRoom;
import com.rentsafe.inspection.model.InspectionStatus;
import com.rentsafe.inspection.model.InspectionType;
import com.rentsafe.inspection.model.RoomCategory;
import com.rentsafe.inspection.repository.InMemoryInspectionRepository;
import com.rentsafe.notification.repository.InMemoryNotificationRepository;
import com.rentsafe.notification.service.NotificationService;
import com.rentsafe.property.model.AreaUnit;
import com.rentsafe.property.model.FurnishingStatus;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.model.PropertyStatus;
import com.rentsafe.property.model.PropertyType;
import com.rentsafe.property.repository.InMemoryPropertyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class EvidenceServiceTest {

    private static final byte[] PNG_BYTES = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01};
    private static final byte[] JPEG_BYTES = new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 0x00, 0x10};
    private static final byte[] WEBP_BYTES = new byte[]{'R', 'I', 'F', 'F', 0x00, 0x00, 0x00, 0x00, 'W', 'E', 'B', 'P'};
    private static final byte[] GIF_BYTES = "GIF89a\u0001\u0000".getBytes(StandardCharsets.US_ASCII);

    @TempDir
    Path tempDir;

    private EvidenceService evidenceService;
    private InMemoryEvidenceRepository evidenceRepo;
    private LocalEvidenceStorageService storageService;
    private InMemoryInspectionRepository inspectionRepo;
    private InMemoryPropertyRepository propertyRepo;
    private InMemoryNotificationRepository notificationRepo;
    private InMemoryAuditLogRepository auditRepo;

    private final AuthenticatedUser owner = new AuthenticatedUser("usr-owner-1", "o@test.local", UserRole.OWNER, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser assignedManager = new AuthenticatedUser("usr-mgr-1", "m1@test.local", UserRole.MANAGER, "t2", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherManager = new AuthenticatedUser("usr-mgr-2", "m2@test.local", UserRole.MANAGER, "t3", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenant = new AuthenticatedUser("usr-tenant-1", "t@test.local", UserRole.TENANT, "t4", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherTenant = new AuthenticatedUser("usr-tenant-2", "t2@test.local", UserRole.TENANT, "t5", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser admin = new AuthenticatedUser("usr-admin-1", "a@test.local", UserRole.ADMIN, "t6", Instant.now().plusSeconds(3600));

    @BeforeEach
    void setUp() {
        evidenceRepo = new InMemoryEvidenceRepository();
        storageService = new LocalEvidenceStorageService(tempDir.toString());
        inspectionRepo = new InMemoryInspectionRepository();
        propertyRepo = new InMemoryPropertyRepository();
        InMemoryUserRepository userRepo = new InMemoryUserRepository();
        notificationRepo = new InMemoryNotificationRepository();
        auditRepo = new InMemoryAuditLogRepository();

        evidenceService = new EvidenceService(
                evidenceRepo,
                storageService,
                inspectionRepo,
                propertyRepo,
                userRepo,
                new NotificationService(notificationRepo, userRepo),
                new AuditLogService(auditRepo)
        );

        userRepo.save(user("usr-owner-1", "Owner One", UserRole.OWNER));
        userRepo.save(user("usr-mgr-1", "Manager One", UserRole.MANAGER));
        userRepo.save(user("usr-mgr-2", "Manager Two", UserRole.MANAGER));
        userRepo.save(user("usr-tenant-1", "Tenant One", UserRole.TENANT));
        userRepo.save(user("usr-tenant-2", "Tenant Two", UserRole.TENANT));
        userRepo.save(user("usr-admin-1", "Admin One", UserRole.ADMIN));

        propertyRepo.save(propertyWithManager(assignedManager.id()));
        inspectionRepo.save(inspectionWithStatus(InspectionStatus.IN_PROGRESS));
    }

    private User user(String id, String name, UserRole role) {
        return new User(id, name, id + "@test.local", "hash", role, "IN", "+91", "9876543210", null, "", Instant.now(),
                NotificationPreferences.defaults(), PrivacySettings.defaults());
    }

    private Property propertyWithManager(String managerId) {
        return new Property("prop-1", "Oakwood", "Desc", PropertyType.APARTMENT, "10 Main St", "Chennai", "TN", "600001",
                2, 2, new BigDecimal("1000"), AreaUnit.SQFT, new BigDecimal("20000"), new BigDecimal("40000"),
                3, 2, PropertyStatus.AVAILABLE, List.of(), List.of(), FurnishingStatus.FURNISHED, true, null,
                owner.id(), managerId, Instant.now(), Instant.now());
    }

    private Inspection inspectionWithStatus(InspectionStatus status) {
        return new Inspection(
                "insp-1", "Move-In 101", InspectionType.MOVE_IN, "prop-1", "Oakwood", "rent-1",
                tenant.id(), owner.id(), null, null, "101", owner.id(), "Owner One",
                LocalDate.now(), null, status, "",
                List.of(new InspectionRoom("room-1", RoomCategory.KITCHEN, "Kitchen", ConditionRating.GOOD, "", List.of())),
                AcknowledgementRecord.pending(), AcknowledgementRecord.pending(), Instant.now(), Instant.now()
        );
    }

    @Test
    void shouldAcceptValidImageSignaturesPreserveOriginalAndComputeSha256() throws Exception {
        EvidenceDto png = evidenceService.upload("insp-1", "room-1", "Sink photo", "sink.png", "image/png", PNG_BYTES, tenant);
        String expectedSha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(PNG_BYTES));

        assertThat(png.isOriginalPreserved()).isTrue();
        assertThat(png.originalSha256()).isEqualTo(expectedSha);
        assertThat(png.mimeType()).isEqualTo("image/png");
        assertThat(evidenceService.loadOriginal(png.id(), tenant).bytes()).isEqualTo(PNG_BYTES);
        assertThat(evidenceService.loadPreview(png.id(), owner).bytes()).isEqualTo(PNG_BYTES);

        // Distinct storage keys for original and preview
        EvidenceItem stored = evidenceRepo.findById(png.id()).orElseThrow();
        assertThat(stored.originalStorageKey()).isNotEqualTo(stored.previewStorageKey());

        // Notifications for tenant's upload sent to owner & assigned manager, NOT self (tenant)
        assertThat(notificationRepo.findByTargetUserId(owner.id())).isNotEmpty();
        assertThat(notificationRepo.findByTargetUserId(assignedManager.id())).isNotEmpty();
        assertThat(notificationRepo.findByTargetUserId(tenant.id())).isEmpty();

        assertThat(evidenceService.upload("insp-1", "room-1", "JPG", "wall.jpg", "image/jpeg", JPEG_BYTES, owner).mimeType()).isEqualTo("image/jpeg");
        assertThat(evidenceService.upload("insp-1", "room-1", "WEBP", "door.webp", "image/webp", WEBP_BYTES, owner).mimeType()).isEqualTo("image/webp");
        assertThat(evidenceService.upload("insp-1", "room-1", "GIF", "anim.gif", "image/gif", GIF_BYTES, owner).mimeType()).isEqualTo("image/gif");
    }

    @Test
    void shouldRejectSvgHtmlExecutableSpoofedMimeEmptyAndOversizedFiles() {
        byte[] svg = "<svg xmlns='http://www.w3.org/2000/svg'></svg>".getBytes(StandardCharsets.UTF_8);
        byte[] html = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);
        byte[] exe = new byte[]{'M', 'Z', 0x00, 0x01, 0x02, 0x03};

        assertThatThrownBy(() -> evidenceService.upload("insp-1", "room-1", "bad", "x.svg", "image/svg+xml", svg, tenant))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> evidenceService.upload("insp-1", "room-1", "bad", "x.html", "text/html", html, tenant))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> evidenceService.upload("insp-1", "room-1", "bad", "x.png", "image/png", exe, tenant))
                .isInstanceOf(BadRequestException.class);
        // Spoofed MIME type mismatch
        assertThatThrownBy(() -> evidenceService.upload("insp-1", "room-1", "bad", "x.jpg", "image/jpeg", PNG_BYTES, tenant))
                .isInstanceOf(BadRequestException.class);
        // Extension mismatch
        assertThatThrownBy(() -> evidenceService.upload("insp-1", "room-1", "bad", "x.jpg", "image/png", PNG_BYTES, tenant))
                .isInstanceOf(BadRequestException.class);
        // Empty file
        assertThatThrownBy(() -> evidenceService.upload("insp-1", "room-1", "bad", "x.png", "image/png", new byte[0], tenant))
                .isInstanceOf(BadRequestException.class);
        // >10 MB file
        byte[] tooBig = new byte[(int) EvidenceService.MAX_FILE_SIZE_BYTES + 1];
        System.arraycopy(PNG_BYTES, 0, tooBig, 0, PNG_BYTES.length);
        assertThatThrownBy(() -> evidenceService.upload("insp-1", "room-1", "bad", "big.png", "image/png", tooBig, tenant))
                .isInstanceOf(BadRequestException.class);

        // Zero audit logs or notifications emitted on failures
        assertThat(auditRepo.findAll()).isEmpty();
        assertThat(notificationRepo.findByTargetUserId(owner.id())).isEmpty();
    }

    @Test
    void shouldPreventPathTraversalInDisplayNameAndStorageKeys() {
        EvidenceDto dto = evidenceService.upload(
                "insp-1", "room-1", "Traversal test", "../../evil\\path/photo.png", "image/png", PNG_BYTES, tenant);
        assertThat(dto.fileName()).isEqualTo("photo.png");

        EvidenceItem item = evidenceRepo.findById(dto.id()).orElseThrow();
        assertThat(item.originalStorageKey()).matches("^[a-f0-9\\-]{36}\\.png$");
        assertThatThrownBy(() -> storageService.load("../secret.txt"))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldEnforceRolePermissionsLiveManagerReassignmentAndAcknowledgedLock() {
        EvidenceDto uploaded = evidenceService.upload("insp-1", "room-1", "Photo", "p.png", "image/png", PNG_BYTES, tenant);

        // Unrelated tenant cannot view or upload
        assertThatThrownBy(() -> evidenceService.getById(uploaded.id(), otherTenant))
                .isInstanceOf(ForbiddenException.class);

        // Tenant and Owner cannot delete
        assertThatThrownBy(() -> evidenceService.removeAuthorized(uploaded.id(), "nope", tenant))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> evidenceService.removeAuthorized(uploaded.id(), "nope", owner))
                .isInstanceOf(ForbiddenException.class);

        // Reassign property from mgr-1 to mgr-2
        propertyRepo.save(propertyWithManager(otherManager.id()));
        assertThatThrownBy(() -> evidenceService.getById(uploaded.id(), assignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> evidenceService.removeAuthorized(uploaded.id(), "cleanup", assignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThat(evidenceService.getById(uploaded.id(), otherManager).id()).isEqualTo(uploaded.id());

        // Lock inspection -> block upload and delete
        inspectionRepo.save(inspectionWithStatus(InspectionStatus.ACKNOWLEDGED));
        assertThatThrownBy(() -> evidenceService.upload("insp-1", "room-1", "Late", "l.png", "image/png", PNG_BYTES, admin))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> evidenceService.removeAuthorized(uploaded.id(), "late delete", admin))
                .isInstanceOf(ConflictException.class);

        // Unlock -> blank reason rejected -> valid removal by new manager succeeds
        inspectionRepo.save(inspectionWithStatus(InspectionStatus.IN_PROGRESS));
        assertThatThrownBy(() -> evidenceService.removeAuthorized(uploaded.id(), "   ", otherManager))
                .isInstanceOf(BadRequestException.class);

        evidenceService.removeAuthorized(uploaded.id(), "Duplicate capture", otherManager);
        assertThatThrownBy(() -> evidenceService.getById(uploaded.id(), admin))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldCleanUpBothStoredFilesWhenRepositorySaveFails() throws Exception {
        EvidenceRepository failingRepo = new EvidenceRepository() {
            @Override
            public EvidenceItem save(EvidenceItem item) {
                throw new IllegalStateException("Simulated metadata persistence failure");
            }

            @Override
            public Optional<EvidenceItem> findById(String id) {
                return Optional.empty();
            }

            @Override
            public List<EvidenceItem> findAll() {
                return List.of();
            }

            @Override
            public boolean deleteById(String id) {
                return false;
            }
        };

        InMemoryUserRepository userRepo = new InMemoryUserRepository();
        userRepo.save(user("usr-tenant-1", "Tenant One", UserRole.TENANT));

        EvidenceService failingService = new EvidenceService(
                failingRepo, storageService, inspectionRepo, propertyRepo, userRepo,
                new NotificationService(notificationRepo, userRepo), new AuditLogService(auditRepo)
        );

        assertThatThrownBy(() -> failingService.upload(
                "insp-1", "room-1", "Will fail", "fail.png", "image/png", PNG_BYTES, tenant))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Simulated metadata persistence failure");

        // Both original and preview files must be cleaned up on save failure
        try (var stream = Files.list(tempDir)) {
            assertThat(stream.toList()).isEmpty();
        }
        assertThat(auditRepo.findAll()).isEmpty();
    }

    @Test
    void shouldHandleOctetStreamMimePerValidatorPolicy() {
        // Valid PNG bytes with application/octet-stream are accepted and detected as image/png
        EvidenceDto valid = evidenceService.upload(
                "insp-1", "room-1", "CLI upload", "cli.png", "application/octet-stream", PNG_BYTES, tenant);
        assertThat(valid.mimeType()).isEqualTo("image/png");

        // Invalid bytes with application/octet-stream are rejected
        assertThatThrownBy(() -> evidenceService.upload(
                "insp-1", "room-1", "Bad CLI upload", "bad.png", "application/octet-stream",
                "not-a-real-image".getBytes(StandardCharsets.UTF_8), tenant))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldReturn404ForMissingInspectionOrRoomAndSupportAdminDeletionAndFiltering() {
        assertThatThrownBy(() -> evidenceService.upload(
                "missing-insp", "room-1", "Missing insp", "a.png", "image/png", PNG_BYTES, owner))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThatThrownBy(() -> evidenceService.upload(
                "insp-1", "missing-room", "Missing room", "a.png", "image/png", PNG_BYTES, owner))
                .isInstanceOf(ResourceNotFoundException.class);

        EvidenceDto ev1 = evidenceService.upload("insp-1", "room-1", "Kitchen sink", "sink.png", "image/png", PNG_BYTES, tenant);
        evidenceService.upload("insp-1", "room-1", "Kitchen stove", "stove.png", "image/png", PNG_BYTES, tenant);

        PagedResponse<EvidenceDto> filtered = evidenceService.list(
                "prop-1", "insp-1", "room-1", RoomCategory.KITCHEN, "sink", 0, 10, owner);
        assertThat(filtered.totalElements()).isEqualTo(1);
        assertThat(filtered.items().get(0).id()).isEqualTo(ev1.id());

        PagedResponse<EvidenceDto> outOfRange = evidenceService.list(
                null, null, null, null, null, 5, 1, owner);
        assertThat(outOfRange.items()).isEmpty();
        assertThat(outOfRange.totalElements()).isEqualTo(2);
        assertThat(outOfRange.totalPages()).isEqualTo(2);

        notificationRepo.clear();
        auditRepo.clearForTests();

        // Admin authorized deletion emits audit log and notifies tenant, owner, and assigned manager
        evidenceService.removeAuthorized(ev1.id(), "Policy violation", admin);
        assertThat(auditRepo.findAll()).hasSize(1);
        assertThat(auditRepo.findAll().get(0).action()).contains("Policy violation");
        assertThat(notificationRepo.findByTargetUserId(tenant.id())).hasSize(1);
        assertThat(notificationRepo.findByTargetUserId(owner.id())).hasSize(1);
        assertThat(notificationRepo.findByTargetUserId(assignedManager.id())).hasSize(1);
        assertThat(notificationRepo.findByTargetUserId(admin.id())).isEmpty();
    }

    @Test
    void shouldPreserveMetadataWhenStorageDeletionFailsOnRemove() {
        EvidenceDto uploaded = evidenceService.upload("insp-1", "room-1", "Keep metadata", "k.png", "image/png", PNG_BYTES, tenant);
        EvidenceItem item = evidenceRepo.findById(uploaded.id()).orElseThrow();

        EvidenceStorageService failingDeleteStorage = new EvidenceStorageService() {
            @Override
            public String store(byte[] content, String safeExtension) {
                return storageService.store(content, safeExtension);
            }

            @Override
            public byte[] load(String storageKey) {
                return storageService.load(storageKey);
            }

            @Override
            public void delete(String storageKey) {
                throw new IllegalStateException("Disk I/O error deleting " + storageKey);
            }
        };

        InMemoryUserRepository userRepo = new InMemoryUserRepository();
        userRepo.save(user("usr-admin-1", "Admin One", UserRole.ADMIN));
        EvidenceService failingService = new EvidenceService(
                evidenceRepo, failingDeleteStorage, inspectionRepo, propertyRepo, userRepo,
                new NotificationService(notificationRepo, userRepo), new AuditLogService(auditRepo)
        );

        assertThatThrownBy(() -> failingService.removeAuthorized(uploaded.id(), "Cleanup", admin))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(item.originalStorageKey())
                .satisfies(ex -> assertThat(ex.getSuppressed()).hasSize(1));

        // Metadata record preserved because file deletion failed
        assertThat(evidenceRepo.findById(uploaded.id())).isPresent();
    }
}
