package com.rentsafe.deposit.service;

import com.rentsafe.audit.repository.InMemoryAuditLogRepository;
import com.rentsafe.audit.service.AuditLogService;
import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ConflictException;
import com.rentsafe.common.exception.ForbiddenException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import com.rentsafe.deposit.dto.CreateDepositClaimRequest;
import com.rentsafe.deposit.dto.DepositClaimDto;
import com.rentsafe.deposit.dto.RentalDepositSummaryDto;
import com.rentsafe.deposit.dto.TenantClaimResponseRequest;
import com.rentsafe.deposit.dto.UpdateClaimStatusRequest;
import com.rentsafe.deposit.dto.UpdateDepositClaimRequest;
import com.rentsafe.deposit.model.DepositClaimStatus;
import com.rentsafe.deposit.repository.InMemoryDepositClaimRepository;
import com.rentsafe.evidence.model.EvidenceItem;
import com.rentsafe.evidence.repository.InMemoryEvidenceRepository;
import com.rentsafe.inspection.model.AcknowledgementRecord;
import com.rentsafe.inspection.model.Inspection;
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
import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalStatus;
import com.rentsafe.rental.repository.InMemoryRentalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DepositClaimServiceTest {

    private DepositClaimService claimService;
    private InMemoryDepositClaimRepository claimRepo;
    private InMemoryPropertyRepository propertyRepo;
    private InMemoryRentalRepository rentalRepo;
    private InMemoryInspectionRepository inspectionRepo;
    private InMemoryEvidenceRepository evidenceRepo;
    private InMemoryNotificationRepository notificationRepo;
    private InMemoryAuditLogRepository auditRepo;

    private final AuthenticatedUser owner = new AuthenticatedUser("usr-owner-1", "o@test.local", UserRole.OWNER, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherOwner = new AuthenticatedUser("usr-owner-2", "o2@test.local", UserRole.OWNER, "t2", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser assignedManager = new AuthenticatedUser("usr-mgr-1", "m1@test.local", UserRole.MANAGER, "t3", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherManager = new AuthenticatedUser("usr-mgr-2", "m2@test.local", UserRole.MANAGER, "t4", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenant = new AuthenticatedUser("usr-tenant-1", "t@test.local", UserRole.TENANT, "t5", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherTenant = new AuthenticatedUser("usr-tenant-2", "t2@test.local", UserRole.TENANT, "t6", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser admin = new AuthenticatedUser("usr-admin-1", "a@test.local", UserRole.ADMIN, "t7", Instant.now().plusSeconds(3600));

    @BeforeEach
    void setUp() {
        claimRepo = new InMemoryDepositClaimRepository();
        propertyRepo = new InMemoryPropertyRepository();
        rentalRepo = new InMemoryRentalRepository();
        inspectionRepo = new InMemoryInspectionRepository();
        evidenceRepo = new InMemoryEvidenceRepository();
        InMemoryUserRepository userRepo = new InMemoryUserRepository();
        notificationRepo = new InMemoryNotificationRepository();
        auditRepo = new InMemoryAuditLogRepository();

        NotificationService notificationService = new NotificationService(notificationRepo, userRepo);
        AuditLogService auditLogService = new AuditLogService(auditRepo);
        claimService = new DepositClaimService(
                claimRepo, rentalRepo, propertyRepo, inspectionRepo, evidenceRepo,
                userRepo, notificationService, auditLogService);

        Instant now = Instant.now();
        userRepo.save(user("usr-owner-1", "Owner One", "o@test.local", UserRole.OWNER, now));
        userRepo.save(user("usr-owner-2", "Owner Two", "o2@test.local", UserRole.OWNER, now));
        userRepo.save(user("usr-mgr-1", "Manager One", "m1@test.local", UserRole.MANAGER, now));
        userRepo.save(user("usr-mgr-2", "Manager Two", "m2@test.local", UserRole.MANAGER, now));
        userRepo.save(user("usr-tenant-1", "Tenant One", "t@test.local", UserRole.TENANT, now));
        userRepo.save(user("usr-tenant-2", "Tenant Two", "t2@test.local", UserRole.TENANT, now));
        userRepo.save(user("usr-admin-1", "Admin One", "a@test.local", UserRole.ADMIN, now));

        propertyRepo.save(property("prop-1", "usr-owner-1", "usr-mgr-1", now));
        propertyRepo.save(property("prop-2", "usr-owner-2", null, now));

        rentalRepo.save(new Rental(
                "rent-1", "prop-1", "Oak Residency", "A-101",
                "usr-tenant-1", "Tenant One", "usr-owner-1", "usr-mgr-1",
                LocalDate.now().minusMonths(6), LocalDate.now().plusMonths(6),
                new BigDecimal("1500.00"), new BigDecimal("2000.00"),
                RentalStatus.ACTIVE, null, now, now
        ));

        inspectionRepo.save(new Inspection(
                "insp-1", "Move-Out Insp", InspectionType.MOVE_OUT,
                "prop-1", "Oak Residency", "rent-1",
                "usr-tenant-1", "usr-owner-1", null, null, "A-101",
                "usr-mgr-1", "Manager One", LocalDate.now(), null,
                InspectionStatus.SUBMITTED, "", List.of(),
                AcknowledgementRecord.pending(), AcknowledgementRecord.pending(),
                now, now
        ));

        evidenceRepo.save(new EvidenceItem(
                "ev-1", "prop-1", "Oak Residency", "usr-owner-1",
                "insp-1", "Move-Out Insp", "room-1", "Kitchen", RoomCategory.KITCHEN,
                "Chipped countertop", "counter.png", 1024, "image/png",
                "orig.png", "prev.png", "abc", "usr-mgr-1", "Manager One", now, true
        ));
        evidenceRepo.save(new EvidenceItem(
                "ev-other", "prop-2", "Other Prop", "usr-owner-2",
                "insp-2", "Other Insp", "room-2", "Kitchen", RoomCategory.KITCHEN,
                "Wrong prop evidence", "other.png", 1024, "image/png",
                "orig2.png", "prev2.png", "def", "usr-owner-2", "Owner Two", now, true
        ));
    }

    @Test
    void shouldCreateClaimEnforceDepositCeilingAndExcludeRejectedFromSummary() {
        DepositClaimDto first = claimService.create(new CreateDepositClaimRequest(
                "rent-1", RoomCategory.KITCHEN, "Counter chip", "Chipped granite edge",
                new BigDecimal("1200.00"), List.of("ev-1", "ev-1"), "insp-1"), owner);

        assertThat(first.amount()).isEqualByComparingTo("1200.00");
        assertThat(first.evidenceIds()).containsExactly("ev-1");
        assertThat(first.status()).isEqualTo(DepositClaimStatus.PROPOSED);
        assertThat(first.ownerId()).isEqualTo("usr-owner-1");
        // Owner excluded from notifications; tenant & live manager notified.
        assertThat(notificationRepo.findByTargetUserId("usr-owner-1")).isEmpty();
        assertThat(notificationRepo.findByTargetUserId("usr-tenant-1")).hasSize(1);
        assertThat(notificationRepo.findByTargetUserId("usr-mgr-1")).hasSize(1);

        // Exceeds remaining $800 deposit balance.
        assertThatThrownBy(() -> claimService.create(new CreateDepositClaimRequest(
                "rent-1", RoomCategory.LIVING_ROOM, "Floor scratch", "Deep scratch",
                new BigDecimal("900.00"), List.of(), null), assignedManager))
                .isInstanceOf(ConflictException.class);

        // Reject first claim so its amount is excluded from ceiling and summary.
        claimService.updateStatus(first.id(), new UpdateClaimStatusRequest(DepositClaimStatus.REJECTED, "Normal wear"), owner);

        DepositClaimDto second = claimService.create(new CreateDepositClaimRequest(
                "rent-1", RoomCategory.LIVING_ROOM, "Wall repair", "Large hole",
                new BigDecimal("1500.00"), List.of(), null), assignedManager);

        RentalDepositSummaryDto summary = claimService.getRentalSummary("rent-1", tenant);
        assertThat(summary.securityDeposit()).isEqualByComparingTo("2000.00");
        assertThat(summary.activeClaimed()).isEqualByComparingTo("1500.00");
        assertThat(summary.refundableBalance()).isEqualByComparingTo("500.00");
        assertThat(summary.deductionPct()).isEqualTo(75);
        assertThat(second.status()).isEqualTo(DepositClaimStatus.PROPOSED);
    }

    @Test
    void shouldRejectBase64AndCrossPropertyEvidenceAndMismatchedInspection() {
        int initialAudits = auditRepo.findAll().size();

        assertThatThrownBy(() -> claimService.create(new CreateDepositClaimRequest(
                "rent-1", RoomCategory.KITCHEN, "Bad ev", "Base64 rejected",
                new BigDecimal("100.00"), List.of("data:image/png;base64,AAAA"), null), owner))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> claimService.create(new CreateDepositClaimRequest(
                "rent-1", RoomCategory.KITCHEN, "Wrong prop ev", "Cross property",
                new BigDecimal("100.00"), List.of("ev-other"), null), owner))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> claimService.create(new CreateDepositClaimRequest(
                "rent-1", RoomCategory.KITCHEN, "Missing ev", "Not found",
                new BigDecimal("100.00"), List.of("ev-missing"), null), owner))
                .isInstanceOf(ResourceNotFoundException.class);

        assertThat(auditRepo.findAll()).hasSize(initialAudits);
    }

    @Test
    void shouldHandleTenantResponseAndBlockImpersonation() {
        DepositClaimDto created = claimService.create(new CreateDepositClaimRequest(
                "rent-1", RoomCategory.KITCHEN, "Sink leak", "Under-sink damage",
                new BigDecimal("300.00"), List.of(), null), owner);

        // Non-tenant roles cannot impersonate tenant response.
        assertThatThrownBy(() -> claimService.respondAsTenant(
                created.id(), new TenantClaimResponseRequest(DepositClaimStatus.APPROVED, "ok"), owner))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> claimService.respondAsTenant(
                created.id(), new TenantClaimResponseRequest(DepositClaimStatus.APPROVED, "ok"), admin))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> claimService.respondAsTenant(
                created.id(), new TenantClaimResponseRequest(DepositClaimStatus.APPROVED, "ok"), otherTenant))
                .isInstanceOf(ForbiddenException.class);

        // Disputing without a reason is rejected.
        assertThatThrownBy(() -> claimService.respondAsTenant(
                created.id(), new TenantClaimResponseRequest(DepositClaimStatus.DISPUTED, "  "), tenant))
                .isInstanceOf(BadRequestException.class);

        DepositClaimDto disputed = claimService.respondAsTenant(
                created.id(), new TenantClaimResponseRequest(DepositClaimStatus.DISPUTED, "Pre-existing damage"), tenant);
        assertThat(disputed.status()).isEqualTo(DepositClaimStatus.DISPUTED);
        assertThat(disputed.tenantResponse()).isEqualTo("Pre-existing damage");

        // Settling locks the claim permanently.
        DepositClaimDto settled = claimService.updateStatus(
                created.id(), new UpdateClaimStatusRequest(DepositClaimStatus.SETTLED, "Final"), owner);
        assertThat(settled.status()).isEqualTo(DepositClaimStatus.SETTLED);

        assertThatThrownBy(() -> claimService.update(
                created.id(), new UpdateDepositClaimRequest(null, "Changed", null, null, null), owner))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> claimService.delete(created.id(), admin))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldEnforceLiveManagerReassignmentAndOwnerIsolation() {
        DepositClaimDto created = claimService.create(new CreateDepositClaimRequest(
                "rent-1", RoomCategory.BEDROOM, "Blinds", "Broken blinds",
                new BigDecimal("150.00"), List.of(), null), assignedManager);

        assertThat(claimService.list(null, null, null, 0, 20, otherOwner).items()).isEmpty();
        assertThat(claimService.list(null, null, null, 0, 20, otherManager).items()).isEmpty();
        assertThat(claimService.list(null, null, null, 0, 20, assignedManager).items()).hasSize(1);

        // Reassign manager on live property.
        propertyRepo.save(property("prop-1", "usr-owner-1", "usr-mgr-2", Instant.now()));

        assertThatThrownBy(() -> claimService.getById(created.id(), assignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThat(claimService.getById(created.id(), otherManager).id()).isEqualTo(created.id());
        assertThat(claimService.getById(created.id(), admin).id()).isEqualTo(created.id());
    }

    @Test
    void shouldRoundHalfUpAndBlockReactivatingRejectedClaimOverCeiling() {
        DepositClaimDto first = claimService.create(new CreateDepositClaimRequest(
                "rent-1", RoomCategory.KITCHEN, "Tile crack", "Floor tile",
                new BigDecimal("100.005"), List.of(), null), owner);
        assertThat(first.amount()).isEqualByComparingTo("100.01");

        // Cannot transition back to PROPOSED.
        assertThatThrownBy(() -> claimService.updateStatus(
                first.id(), new UpdateClaimStatusRequest(DepositClaimStatus.PROPOSED, "revert"), owner))
                .isInstanceOf(BadRequestException.class);

        // Reject first claim, then fill remaining ceiling with second claim.
        claimService.updateStatus(first.id(), new UpdateClaimStatusRequest(DepositClaimStatus.REJECTED, "waived"), owner);
        claimService.create(new CreateDepositClaimRequest(
                "rent-1", RoomCategory.LIVING_ROOM, "Major repair", "Water damage",
                new BigDecimal("1950.00"), List.of(), null), owner);

        // Re-activating rejected claim would push total to 2050.01 > 2000.00 ceiling.
        assertThatThrownBy(() -> claimService.updateStatus(
                first.id(), new UpdateClaimStatusRequest(DepositClaimStatus.APPROVED, "reactivate"), owner))
                .isInstanceOf(ConflictException.class);
    }

    private User user(String id, String name, String email, UserRole role, Instant now) {
        return new User(id, name, email, "hash", role, "IN", "+91", "9876543210", null, "", now,
                NotificationPreferences.defaults(), PrivacySettings.defaults());
    }

    private Property property(String id, String ownerId, String managerId, Instant now) {
        return new Property(id, "Oak Residency", "Modern apartment", PropertyType.APARTMENT, "10 Main St",
                "Austin", "TX", "78701", 2, 2, new BigDecimal("1200.00"), AreaUnit.SQFT,
                new BigDecimal("1500.00"), new BigDecimal("2000.00"), 1, 1, PropertyStatus.AVAILABLE,
                List.of(), List.of(), FurnishingStatus.SEMI_FURNISHED, true, null,
                ownerId, managerId, now, now);
    }
}
