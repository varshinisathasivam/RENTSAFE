package com.rentsafe.rental.service;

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
import com.rentsafe.property.model.AreaUnit;
import com.rentsafe.property.model.FurnishingStatus;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.model.PropertyStatus;
import com.rentsafe.property.model.PropertyType;
import com.rentsafe.property.repository.InMemoryPropertyRepository;
import com.rentsafe.rental.dto.AgreementDto;
import com.rentsafe.rental.dto.AgreementRequest;
import com.rentsafe.rental.dto.SignAgreementRequest;
import com.rentsafe.rental.model.AgreementClause;
import com.rentsafe.rental.model.AgreementStatus;
import com.rentsafe.rental.repository.InMemoryRentalAgreementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class RentalAgreementServiceTest {

    private static final String VALID_PNG_SIG = "data:image/png;base64,iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mNk+M9QDwADhgGAWjR9awAAAABJRU5ErkJggg==";

    private InMemoryPropertyRepository propertyRepo;
    private RentalAgreementService agreementService;

    private final AuthenticatedUser owner = new AuthenticatedUser("usr-owner-1", "o@test.local", UserRole.OWNER, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherOwner = new AuthenticatedUser("usr-owner-2", "o2@test.local", UserRole.OWNER, "t6", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser assignedManager = new AuthenticatedUser("usr-mgr-1", "m@test.local", UserRole.MANAGER, "t2", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser unassignedManager = new AuthenticatedUser("usr-mgr-2", "m2@test.local", UserRole.MANAGER, "t3", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenant = new AuthenticatedUser("usr-tenant-1", "t@test.local", UserRole.TENANT, "t4", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherTenant = new AuthenticatedUser("usr-tenant-2", "t2@test.local", UserRole.TENANT, "t7", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser admin = new AuthenticatedUser("usr-admin-1", "a@test.local", UserRole.ADMIN, "t5", Instant.now().plusSeconds(3600));

    @BeforeEach
    void setUp() {
        propertyRepo = new InMemoryPropertyRepository();
        InMemoryUserRepository userRepo = new InMemoryUserRepository();
        agreementService = new RentalAgreementService(new InMemoryRentalAgreementRepository(), propertyRepo, userRepo);

        userRepo.save(user("usr-owner-1", "Owner One", "o@test.local", UserRole.OWNER));
        userRepo.save(user("usr-owner-2", "Owner Two", "o2@test.local", UserRole.OWNER));
        userRepo.save(user("usr-mgr-1", "Manager One", "m@test.local", UserRole.MANAGER));
        userRepo.save(user("usr-tenant-1", "Tenant One", "t@test.local", UserRole.TENANT));
        userRepo.save(user("usr-tenant-2", "Tenant Two", "t2@test.local", UserRole.TENANT));

        propertyRepo.save(new Property(
                "prop-1", "Oakwood", "Desc", PropertyType.APARTMENT, "10 Main St", "Chennai", "TN", "600001",
                2, 2, new BigDecimal("1000"), AreaUnit.SQFT, new BigDecimal("20000"), new BigDecimal("40000"),
                3, 2, PropertyStatus.AVAILABLE, List.of(), List.of(), FurnishingStatus.FURNISHED, true, null,
                owner.id(), assignedManager.id(), Instant.now(), Instant.now()
        ));
    }

    private User user(String id, String name, String email, UserRole role) {
        return new User(id, name, email, "hash", role, "IN", "+91", "9876543210", null, "", Instant.now(),
                NotificationPreferences.defaults(), PrivacySettings.defaults());
    }

    private AgreementRequest sampleRequest(LocalDate start, LocalDate end, int paymentDueDay, List<AgreementClause> clauses) {
        return new AgreementRequest(
                "Oakwood Lease 2027",
                "Standard Residential Lease",
                "prop-1",
                "10 Main St, Chennai",
                "A-101",
                tenant.id(),
                new BigDecimal("20000"),
                new BigDecimal("40000"),
                start,
                end,
                paymentDueDay,
                "No smoking indoors.",
                clauses
        );
    }

    private AgreementRequest sampleRequest(LocalDate start, LocalDate end) {
        return sampleRequest(
                start,
                end,
                5,
                List.of(new AgreementClause(null, "Rent Payment", "Rent is due by the 5th of every month."))
        );
    }

    @Test
    void shouldCreateDraftAgreementWithDerivedOwnershipAndSanitizedClauses() {
        AgreementDto draft = agreementService.createDraft(
                sampleRequest(LocalDate.now(), LocalDate.now().plusMonths(12)),
                assignedManager
        );

        assertThat(draft.id()).startsWith("agr-");
        assertThat(draft.status()).isEqualTo(AgreementStatus.DRAFT);
        assertThat(draft.ownerId()).isEqualTo(owner.id());
        assertThat(draft.managerId()).isEqualTo(assignedManager.id());
        assertThat(draft.createdById()).isEqualTo(assignedManager.id());
        assertThat(draft.tenantSignature()).isNull();
        assertThat(draft.ownerSignature()).isNull();
        assertThat(draft.clauses()).hasSize(1);
        assertThat(draft.clauses().get(0).id()).startsWith("cl-");
    }

    @Test
    void shouldUpdateAndDeleteDraftAgreement() {
        AgreementDto draft = agreementService.createDraft(
                sampleRequest(LocalDate.now(), LocalDate.now().plusMonths(12)),
                owner
        );

        AgreementRequest updatedReq = new AgreementRequest(
                "Oakwood Lease Revised",
                "Custom Lease",
                "prop-1",
                "10 Main St, Chennai",
                "A-102",
                tenant.id(),
                new BigDecimal("22000"),
                new BigDecimal("44000"),
                LocalDate.now(),
                LocalDate.now().plusMonths(12),
                10,
                "Pets allowed with deposit.",
                List.of(new AgreementClause("cl-1", "Pets", "Pets permitted with approval."))
        );

        AgreementDto updated = agreementService.updateDraft(draft.id(), updatedReq, owner);
        assertThat(updated.title()).isEqualTo("Oakwood Lease Revised");
        assertThat(updated.unitNumber()).isEqualTo("A-102");
        assertThat(updated.monthlyRent()).isEqualByComparingTo(new BigDecimal("22000"));
        assertThat(updated.paymentDueDay()).isEqualTo(10);
        assertThat(updated.status()).isEqualTo(AgreementStatus.DRAFT);

        agreementService.deleteDraft(draft.id(), owner);
        assertThatThrownBy(() -> agreementService.getById(draft.id(), owner))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldRejectUpdateAndDeleteForNonDraftAgreement() {
        AgreementDto draft = agreementService.createDraft(
                sampleRequest(LocalDate.now(), LocalDate.now().plusMonths(12)),
                owner
        );
        agreementService.submitForSignature(draft.id(), owner);

        assertThatThrownBy(() -> agreementService.updateDraft(draft.id(), sampleRequest(LocalDate.now(), LocalDate.now().plusMonths(12)), owner))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> agreementService.deleteDraft(draft.id(), owner))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldValidatePaymentDueDayBoundariesAndRejectEmptyClauses() {
        LocalDate start = LocalDate.now();
        LocalDate end = start.plusMonths(6);
        List<AgreementClause> validClauses = List.of(new AgreementClause(null, "Term", "6-month term."));

        assertThat(agreementService.createDraft(sampleRequest(start, end, 1, validClauses), owner).paymentDueDay()).isEqualTo(1);
        assertThat(agreementService.createDraft(sampleRequest(start, end, 28, validClauses), owner).paymentDueDay()).isEqualTo(28);

        assertThatThrownBy(() -> agreementService.createDraft(sampleRequest(start, end, 0, validClauses), owner))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Payment due day");
        assertThatThrownBy(() -> agreementService.createDraft(sampleRequest(start, end, 29, validClauses), owner))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Payment due day");

        assertThatThrownBy(() -> agreementService.createDraft(sampleRequest(start, end, 5, List.of()), owner))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("clause");
    }

    @Test
    void shouldSubmitForSignatureAndRejectResubmission() {
        AgreementDto draft = agreementService.createDraft(
                sampleRequest(LocalDate.now(), LocalDate.now().plusMonths(12)),
                owner
        );

        AgreementDto submitted = agreementService.submitForSignature(draft.id(), assignedManager);
        assertThat(submitted.status()).isEqualTo(AgreementStatus.PENDING_SIGNATURE);

        assertThatThrownBy(() -> agreementService.submitForSignature(draft.id(), owner))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldHandleExpiredAgreementBehavior() {
        AgreementDto expired = agreementService.createDraft(
                sampleRequest(LocalDate.now().minusMonths(12), LocalDate.now().minusDays(1)),
                owner
        );

        assertThat(agreementService.getById(expired.id(), owner).status()).isEqualTo(AgreementStatus.EXPIRED);
        assertThatThrownBy(() -> agreementService.submitForSignature(expired.id(), owner))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> agreementService.sign(expired.id(), new SignAgreementRequest(VALID_PNG_SIG), tenant))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldSupportTenantThenOwnerSigningToSignedAndBlockDuplicates() {
        AgreementDto draft = agreementService.createDraft(
                sampleRequest(LocalDate.now(), LocalDate.now().plusMonths(12)),
                owner
        );
        assertThatThrownBy(() -> agreementService.sign(draft.id(), new SignAgreementRequest(VALID_PNG_SIG), tenant))
                .isInstanceOf(ConflictException.class);

        agreementService.submitForSignature(draft.id(), owner);

        AgreementDto afterTenant = agreementService.sign(draft.id(), new SignAgreementRequest(VALID_PNG_SIG), tenant);
        assertThat(afterTenant.status()).isEqualTo(AgreementStatus.PENDING_SIGNATURE);
        assertThat(afterTenant.tenantSignature().isDemoRecord()).isTrue();
        assertThat(afterTenant.ownerSignature()).isNull();

        assertThatThrownBy(() -> agreementService.sign(draft.id(), new SignAgreementRequest(VALID_PNG_SIG), tenant))
                .isInstanceOf(ConflictException.class);

        AgreementDto afterOwner = agreementService.sign(draft.id(), new SignAgreementRequest(VALID_PNG_SIG), owner);
        assertThat(afterOwner.status()).isEqualTo(AgreementStatus.SIGNED);
        assertThat(afterOwner.ownerSignature().isDemoRecord()).isTrue();

        assertThatThrownBy(() -> agreementService.sign(draft.id(), new SignAgreementRequest(VALID_PNG_SIG), owner))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldSupportOwnerThenTenantSigningOrder() {
        AgreementDto draft = agreementService.createDraft(
                sampleRequest(LocalDate.now(), LocalDate.now().plusMonths(12)),
                owner
        );
        agreementService.submitForSignature(draft.id(), owner);

        AgreementDto afterOwner = agreementService.sign(draft.id(), new SignAgreementRequest(VALID_PNG_SIG), owner);
        assertThat(afterOwner.status()).isEqualTo(AgreementStatus.PENDING_SIGNATURE);
        assertThat(afterOwner.ownerSignature().isDemoRecord()).isTrue();
        assertThat(afterOwner.tenantSignature()).isNull();

        AgreementDto afterTenant = agreementService.sign(draft.id(), new SignAgreementRequest(VALID_PNG_SIG), tenant);
        assertThat(afterTenant.status()).isEqualTo(AgreementStatus.SIGNED);
        assertThat(afterTenant.tenantSignature().isDemoRecord()).isTrue();
    }

    @Test
    void shouldRejectSigningByWrongTenantWrongOwnerManagerAndAdmin() {
        AgreementDto draft = agreementService.createDraft(
                sampleRequest(LocalDate.now(), LocalDate.now().plusMonths(12)),
                owner
        );
        agreementService.submitForSignature(draft.id(), owner);

        assertThatThrownBy(() -> agreementService.sign(draft.id(), new SignAgreementRequest(VALID_PNG_SIG), otherTenant))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> agreementService.sign(draft.id(), new SignAgreementRequest(VALID_PNG_SIG), otherOwner))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> agreementService.sign(draft.id(), new SignAgreementRequest(VALID_PNG_SIG), assignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> agreementService.sign(draft.id(), new SignAgreementRequest(VALID_PNG_SIG), admin))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> agreementService.getById(draft.id(), unassignedManager))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void shouldRejectInvalidAndOversizedSignaturePayloads() {
        AgreementDto draft = agreementService.createDraft(
                sampleRequest(LocalDate.now(), LocalDate.now().plusMonths(12)),
                owner
        );
        agreementService.submitForSignature(draft.id(), owner);

        assertThatThrownBy(() -> agreementService.sign(draft.id(), new SignAgreementRequest(""), tenant))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> agreementService.sign(draft.id(), new SignAgreementRequest("not-an-image"), tenant))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> agreementService.sign(draft.id(), new SignAgreementRequest("data:image/svg+xml;base64,PHN2Zz4="), tenant))
                .isInstanceOf(BadRequestException.class);

        String oversized = "data:image/png;base64," + "A".repeat(RentalAgreementService.MAX_SIGNATURE_DATA_URL_LENGTH);
        assertThatThrownBy(() -> agreementService.sign(draft.id(), new SignAgreementRequest(oversized), tenant))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("maximum allowed size");
    }

    @Test
    void shouldEnforceLivePropertyManagerReassignmentForAgreements() {
        AgreementDto draft = agreementService.createDraft(
                sampleRequest(LocalDate.now(), LocalDate.now().plusMonths(12)),
                owner
        );
        assertThat(agreementService.getById(draft.id(), assignedManager).id()).isEqualTo(draft.id());
        assertThatThrownBy(() -> agreementService.getById(draft.id(), unassignedManager))
                .isInstanceOf(ForbiddenException.class);

        propertyRepo.save(new Property(
                "prop-1", "Oakwood", "Desc", PropertyType.APARTMENT, "10 Main St", "Chennai", "TN", "600001",
                2, 2, new BigDecimal("1000"), AreaUnit.SQFT, new BigDecimal("20000"), new BigDecimal("40000"),
                3, 2, PropertyStatus.AVAILABLE, List.of(), List.of(), FurnishingStatus.FURNISHED, true, null,
                owner.id(), unassignedManager.id(), Instant.now(), Instant.now()
        ));

        assertThatThrownBy(() -> agreementService.getById(draft.id(), assignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThat(agreementService.getById(draft.id(), unassignedManager).id()).isEqualTo(draft.id());
    }
}
