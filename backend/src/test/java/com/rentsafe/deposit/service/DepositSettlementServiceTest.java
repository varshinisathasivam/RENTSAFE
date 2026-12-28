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
import com.rentsafe.deposit.dto.AddDeductionRequest;
import com.rentsafe.deposit.dto.CreateSettlementRequest;
import com.rentsafe.deposit.dto.DepositSettlementDto;
import com.rentsafe.deposit.dto.OwnerDisputeResponseRequest;
import com.rentsafe.deposit.dto.ResolveDeductionRequest;
import com.rentsafe.deposit.dto.TenantDeductionResponseRequest;
import com.rentsafe.deposit.dto.UpdateDeductionRequest;
import com.rentsafe.deposit.model.DeductionCategory;
import com.rentsafe.deposit.model.DeductionStatus;
import com.rentsafe.deposit.model.ResolvedOutcome;
import com.rentsafe.deposit.model.SettlementStatus;
import com.rentsafe.deposit.repository.InMemoryDepositSettlementRepository;
import com.rentsafe.evidence.model.EvidenceItem;
import com.rentsafe.evidence.repository.InMemoryEvidenceRepository;
import com.rentsafe.inspection.model.RoomCategory;
import com.rentsafe.notification.repository.InMemoryNotificationRepository;
import com.rentsafe.notification.service.NotificationService;
import com.rentsafe.property.model.AreaUnit;
import com.rentsafe.property.model.FurnishingStatus;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.model.PropertyStatus;
import com.rentsafe.property.model.PropertyType;
import com.rentsafe.property.repository.InMemoryPropertyRepository;
import com.rentsafe.rental.model.AgreementStatus;
import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalAgreement;
import com.rentsafe.rental.model.RentalStatus;
import com.rentsafe.rental.repository.InMemoryRentalAgreementRepository;
import com.rentsafe.rental.repository.InMemoryRentalRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DepositSettlementServiceTest {

    private DepositSettlementService settlementService;
    private InMemoryPropertyRepository propertyRepo;
    private InMemoryNotificationRepository notificationRepo;
    private InMemoryAuditLogRepository auditRepo;

    private final AuthenticatedUser owner = new AuthenticatedUser("usr-owner-1", "o@test.local", UserRole.OWNER, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser assignedManager = new AuthenticatedUser("usr-mgr-1", "m1@test.local", UserRole.MANAGER, "t2", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherManager = new AuthenticatedUser("usr-mgr-2", "m2@test.local", UserRole.MANAGER, "t3", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenant = new AuthenticatedUser("usr-tenant-1", "t@test.local", UserRole.TENANT, "t4", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser admin = new AuthenticatedUser("usr-admin-1", "a@test.local", UserRole.ADMIN, "t5", Instant.now().plusSeconds(3600));

    @BeforeEach
    void setUp() {
        InMemoryDepositSettlementRepository settlementRepo = new InMemoryDepositSettlementRepository();
        InMemoryRentalRepository rentalRepo = new InMemoryRentalRepository();
        InMemoryRentalAgreementRepository agreementRepo = new InMemoryRentalAgreementRepository();
        propertyRepo = new InMemoryPropertyRepository();
        InMemoryEvidenceRepository evidenceRepo = new InMemoryEvidenceRepository();
        InMemoryUserRepository userRepo = new InMemoryUserRepository();
        notificationRepo = new InMemoryNotificationRepository();
        auditRepo = new InMemoryAuditLogRepository();

        settlementService = new DepositSettlementService(
                settlementRepo, rentalRepo, agreementRepo, propertyRepo, evidenceRepo,
                userRepo, new NotificationService(notificationRepo, userRepo), new AuditLogService(auditRepo));

        Instant now = Instant.now();
        userRepo.save(user("usr-owner-1", "Owner One", "o@test.local", UserRole.OWNER, now));
        userRepo.save(user("usr-mgr-1", "Manager One", "m1@test.local", UserRole.MANAGER, now));
        userRepo.save(user("usr-mgr-2", "Manager Two", "m2@test.local", UserRole.MANAGER, now));
        userRepo.save(user("usr-tenant-1", "Tenant One", "t@test.local", UserRole.TENANT, now));
        userRepo.save(user("usr-admin-1", "Admin One", "a@test.local", UserRole.ADMIN, now));

        propertyRepo.save(property("prop-1", "usr-owner-1", "usr-mgr-1", now));
        rentalRepo.save(new Rental(
                "rent-1", "prop-1", "Oak Residency", "A-101",
                "usr-tenant-1", "Tenant One", "usr-owner-1", "usr-mgr-1",
                LocalDate.now().minusMonths(12), LocalDate.now(),
                new BigDecimal("1500.00"), new BigDecimal("2000.00"),
                RentalStatus.ENDED, null, now, now
        ));
        agreementRepo.save(new RentalAgreement(
                "agr-1", "Lease A-101", "Standard Residential", "prop-1", "Oak Residency", "10 Main St", "A-101",
                "usr-tenant-1", "Tenant One", "usr-owner-1", "Owner One", "usr-mgr-1",
                new BigDecimal("1500.00"), new BigDecimal("2000.00"),
                LocalDate.now().minusMonths(12), LocalDate.now(), 5, "",
                List.of(), AgreementStatus.SIGNED, null, null,
                "usr-owner-1", "Owner One", now, now
        ));
        evidenceRepo.save(new EvidenceItem(
                "ev-1", "prop-1", "Oak Residency", "usr-owner-1",
                "insp-1", "Move-Out", "room-1", "Kitchen", RoomCategory.KITCHEN,
                "Deep cleaning needed", "clean.png", 512, "image/png",
                "orig.png", "prev.png", "sha", "usr-mgr-1", "Manager One", now, true
        ));
        evidenceRepo.save(new EvidenceItem(
                "ev-tenant", "prop-1", "Oak Residency", "usr-owner-1",
                "insp-1", "Move-Out", "room-1", "Kitchen", RoomCategory.KITCHEN,
                "Tenant counter photo", "tenant.png", 512, "image/png",
                "orig2.png", "prev2.png", "sha2", "usr-tenant-1", "Tenant One", now, true
        ));
    }

    @Test
    void shouldEnforceOneNonFinalizedSettlementPerRentalAndDeriveRentalFinancials() {
        DepositSettlementDto created = settlementService.create(
                new CreateSettlementRequest("rent-1", "agr-1", LocalDate.now(), "Move-out settlement"), owner);

        assertThat(created.status()).isEqualTo(SettlementStatus.DRAFT);
        assertThat(created.securityDeposit()).isEqualByComparingTo("2000.00");
        assertThat(created.ownerId()).isEqualTo("usr-owner-1");
        assertThat(created.tenantId()).isEqualTo("usr-tenant-1");
        assertThat(created.isDemoRecord()).isTrue();

        assertThatThrownBy(() -> settlementService.create(
                new CreateSettlementRequest("rent-1", null, LocalDate.now(), "Duplicate"), owner))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldRunFullDisputeResolutionAndFinalizeLockWorkflow() {
        DepositSettlementDto created = settlementService.create(
                new CreateSettlementRequest("rent-1", "agr-1", LocalDate.now(), "Final move-out"), owner);

        // Add two deductions totaling $1200.
        DepositSettlementDto withDed1 = settlementService.addDeduction(created.id(), new AddDeductionRequest(
                "Deep Cleaning", DeductionCategory.CLEANING, "Kitchen grease cleanup",
                new BigDecimal("400.00"), List.of("ev-1")), owner);
        String ded1Id = withDed1.deductions().get(0).id();

        DepositSettlementDto withDed2 = settlementService.addDeduction(created.id(), new AddDeductionRequest(
                "Carpet Repair", DeductionCategory.PROPERTY_DAMAGE, "Burn mark",
                new BigDecimal("800.00"), List.of()), assignedManager);
        String ded2Id = withDed2.deductions().get(1).id();

        // Exceeds remaining $800 refundable balance.
        assertThatThrownBy(() -> settlementService.addDeduction(created.id(), new AddDeductionRequest(
                "Paint", DeductionCategory.MAINTENANCE, "Repaint",
                new BigDecimal("900.00"), List.of()), owner))
                .isInstanceOf(ConflictException.class);

        // Tenant cannot respond while still Draft.
        assertThatThrownBy(() -> settlementService.tenantRespondDeduction(
                created.id(), ded1Id,
                new TenantDeductionResponseRequest(DeductionStatus.ACCEPTED, "", List.of()), tenant))
                .isInstanceOf(ConflictException.class);

        DepositSettlementDto submitted = settlementService.submitForReview(created.id(), owner);
        assertThat(submitted.status()).isEqualTo(SettlementStatus.PENDING_TENANT_REVIEW);
        assertThat(notificationRepo.findByTargetUserId("usr-tenant-1")).hasSize(1);
        assertThat(notificationRepo.findByTargetUserId("usr-owner-1")).isEmpty();

        // Admin cannot impersonate tenant.
        assertThatThrownBy(() -> settlementService.tenantRespondDeduction(
                created.id(), ded1Id,
                new TenantDeductionResponseRequest(DeductionStatus.ACCEPTED, "", List.of()), admin))
                .isInstanceOf(ForbiddenException.class);

        // Tenant disputes ded1 with evidence and accepts ded2.
        DepositSettlementDto afterDispute = settlementService.tenantRespondDeduction(
                created.id(), ded1Id,
                new TenantDeductionResponseRequest(DeductionStatus.DISPUTED, "Already cleaned", List.of("ev-tenant")), tenant);
        assertThat(afterDispute.status()).isEqualTo(SettlementStatus.IN_DISPUTE);

        // Rejecting dispute without explanation fails.
        assertThatThrownBy(() -> settlementService.ownerRespondDispute(
                created.id(), ded1Id,
                new OwnerDisputeResponseRequest(ResolvedOutcome.REJECTED_DISPUTE, " "), owner))
                .isInstanceOf(BadRequestException.class);

        // Cannot finalize while dispute is active.
        assertThatThrownBy(() -> settlementService.finalizeSettlement(created.id(), owner))
                .isInstanceOf(ConflictException.class);

        // Reject dispute -> OWNER_RESPONDED still blocks finalization.
        DepositSettlementDto ownerResponded = settlementService.ownerRespondDispute(
                created.id(), ded1Id,
                new OwnerDisputeResponseRequest(ResolvedOutcome.REJECTED_DISPUTE, "Grease remained on stove"), owner);
        assertThat(ownerResponded.deductions().get(0).status()).isEqualTo(DeductionStatus.OWNER_RESPONDED);
        assertThatThrownBy(() -> settlementService.finalizeSettlement(created.id(), owner))
                .isInstanceOf(ConflictException.class);

        // Accept dispute -> waives amount to 0.00 and marks RESOLVED.
        DepositSettlementDto waived = settlementService.ownerRespondDispute(
                created.id(), ded1Id,
                new OwnerDisputeResponseRequest(ResolvedOutcome.ACCEPTED_DISPUTE, "Fair point, waived"), owner);
        assertThat(waived.deductions().get(0).amount()).isEqualByComparingTo("0.00");
        assertThat(waived.deductions().get(0).status()).isEqualTo(DeductionStatus.RESOLVED);
        assertThat(waived.totals().totalDeductions()).isEqualByComparingTo("800.00");
        assertThat(waived.totals().refundableAmount()).isEqualByComparingTo("1200.00");

        // Cannot respond as owner on a non-disputed deduction or tenant-respond to a resolved deduction.
        assertThatThrownBy(() -> settlementService.ownerRespondDispute(
                created.id(), ded2Id,
                new OwnerDisputeResponseRequest(ResolvedOutcome.ACCEPTED_DISPUTE, "Not disputed"), owner))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> settlementService.tenantRespondDeduction(
                created.id(), ded1Id,
                new TenantDeductionResponseRequest(DeductionStatus.DISPUTED, "Re-dispute", List.of()), tenant))
                .isInstanceOf(ConflictException.class);

        settlementService.tenantRespondDeduction(
                created.id(), ded2Id,
                new TenantDeductionResponseRequest(DeductionStatus.ACCEPTED, "Agreed", List.of()), tenant);

        DepositSettlementDto finalized = settlementService.finalizeSettlement(created.id(), owner);
        assertThat(finalized.status()).isEqualTo(SettlementStatus.FINALIZED);

        // All mutations (including resolveDeduction) are blocked after Finalized.
        assertThatThrownBy(() -> settlementService.resolveDeduction(
                created.id(), ded2Id, new ResolveDeductionRequest("late"), admin))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> settlementService.updateDeduction(
                created.id(), ded2Id, new UpdateDeductionRequest("New", null, null, null, null), owner))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> settlementService.removeDeduction(created.id(), ded2Id, owner))
                .isInstanceOf(ConflictException.class);
        assertThat(auditRepo.findAll()).isNotEmpty();
    }

    @Test
    void shouldRejectUnassignedManagerAndBase64EvidenceIds() {
        DepositSettlementDto created = settlementService.create(
                new CreateSettlementRequest("rent-1", null, LocalDate.now(), "Notes"), owner);

        assertThatThrownBy(() -> settlementService.getById(created.id(), otherManager))
                .isInstanceOf(ForbiddenException.class);

        assertThatThrownBy(() -> settlementService.addDeduction(created.id(), new AddDeductionRequest(
                "Bad", DeductionCategory.OTHER, "Base64 rejected",
                new BigDecimal("50.00"), List.of("data:image/png;base64,XYZ")), owner))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldRecalculateStatusOnDisputedDeductionRemovalAndAllowNewSettlementAfterFinalized() {
        DepositSettlementDto first = settlementService.create(
                new CreateSettlementRequest("rent-1", null, LocalDate.now(), "First"), owner);
        DepositSettlementDto withDed = settlementService.addDeduction(first.id(), new AddDeductionRequest(
                "Wall mark", DeductionCategory.PROPERTY_DAMAGE, "Scuff",
                new BigDecimal("100.00"), List.of()), owner);
        String dedId = withDed.deductions().get(0).id();

        settlementService.submitForReview(first.id(), owner);
        DepositSettlementDto disputed = settlementService.tenantRespondDeduction(
                first.id(), dedId,
                new TenantDeductionResponseRequest(DeductionStatus.DISPUTED, "Normal wear", List.of()), tenant);
        assertThat(disputed.status()).isEqualTo(SettlementStatus.IN_DISPUTE);

        DepositSettlementDto removed = settlementService.removeDeduction(first.id(), dedId, owner);
        assertThat(removed.status()).isEqualTo(SettlementStatus.PENDING_TENANT_REVIEW);
        assertThat(removed.totals().refundableAmount()).isEqualByComparingTo("2000.00");

        DepositSettlementDto finalized = settlementService.finalizeSettlement(first.id(), owner);
        assertThat(finalized.status()).isEqualTo(SettlementStatus.FINALIZED);

        // Once the previous settlement is finalized, creating a new settlement for the rental is permitted.
        DepositSettlementDto second = settlementService.create(
                new CreateSettlementRequest("rent-1", null, LocalDate.now(), "Adjustment"), owner);
        assertThat(second.id()).isNotEqualTo(first.id());
        assertThat(second.status()).isEqualTo(SettlementStatus.DRAFT);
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
