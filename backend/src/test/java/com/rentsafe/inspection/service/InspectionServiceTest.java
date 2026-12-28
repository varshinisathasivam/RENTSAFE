package com.rentsafe.inspection.service;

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
import com.rentsafe.inspection.dto.AddChecklistItemRequest;
import com.rentsafe.inspection.dto.CreateInspectionRequest;
import com.rentsafe.inspection.dto.InspectionDto;
import com.rentsafe.inspection.dto.InspectionSummaryDto;
import com.rentsafe.inspection.dto.SubmitAcknowledgementRequest;
import com.rentsafe.inspection.dto.UpdateChecklistItemRequest;
import com.rentsafe.inspection.dto.UpdateInspectionRequest;
import com.rentsafe.inspection.model.AcknowledgementStatus;
import com.rentsafe.inspection.model.ChecklistItem;
import com.rentsafe.inspection.model.ConditionRating;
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
import com.rentsafe.rental.model.AgreementClause;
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

class InspectionServiceTest {

    private InspectionService inspectionService;
    private InMemoryPropertyRepository propertyRepo;
    private InMemoryNotificationRepository notificationRepo;
    private InMemoryAuditLogRepository auditRepo;

    private final AuthenticatedUser owner = new AuthenticatedUser("usr-owner-1", "o@test.local", UserRole.OWNER, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherOwner = new AuthenticatedUser("usr-owner-2", "o2@test.local", UserRole.OWNER, "t7", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser assignedManager = new AuthenticatedUser("usr-mgr-1", "m1@test.local", UserRole.MANAGER, "t2", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser newManager = new AuthenticatedUser("usr-mgr-2", "m2@test.local", UserRole.MANAGER, "t3", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenant = new AuthenticatedUser("usr-tenant-1", "t@test.local", UserRole.TENANT, "t4", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherTenant = new AuthenticatedUser("usr-tenant-2", "t2@test.local", UserRole.TENANT, "t5", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser admin = new AuthenticatedUser("usr-admin-1", "a@test.local", UserRole.ADMIN, "t6", Instant.now().plusSeconds(3600));

    @BeforeEach
    void setUp() {
        propertyRepo = new InMemoryPropertyRepository();
        InMemoryRentalRepository rentalRepo = new InMemoryRentalRepository();
        InMemoryRentalAgreementRepository agreementRepo = new InMemoryRentalAgreementRepository();
        InMemoryUserRepository userRepo = new InMemoryUserRepository();
        notificationRepo = new InMemoryNotificationRepository();
        auditRepo = new InMemoryAuditLogRepository();

        NotificationService notificationService = new NotificationService(notificationRepo, userRepo);
        AuditLogService auditLogService = new AuditLogService(auditRepo);

        inspectionService = new InspectionService(
                new InMemoryInspectionRepository(),
                propertyRepo,
                rentalRepo,
                agreementRepo,
                userRepo,
                notificationService,
                auditLogService
        );

        userRepo.save(user("usr-owner-1", "Owner One", "o@test.local", UserRole.OWNER));
        userRepo.save(user("usr-mgr-1", "Manager One", "m1@test.local", UserRole.MANAGER));
        userRepo.save(user("usr-mgr-2", "Manager Two", "m2@test.local", UserRole.MANAGER));
        userRepo.save(user("usr-tenant-1", "Tenant One", "t@test.local", UserRole.TENANT));
        userRepo.save(user("usr-tenant-2", "Tenant Two", "t2@test.local", UserRole.TENANT));
        userRepo.save(user("usr-admin-1", "Admin One", "a@test.local", UserRole.ADMIN));

        propertyRepo.save(propertyWithManager("prop-1", assignedManager.id()));
        propertyRepo.save(propertyWithManager("prop-2", null));

        rentalRepo.save(new Rental("rent-1", "prop-1", "Oakwood", "101", tenant.id(), "Tenant One",
                owner.id(), assignedManager.id(), LocalDate.now(), LocalDate.now().plusMonths(12),
                new BigDecimal("20000"), new BigDecimal("40000"), RentalStatus.ACTIVE, "", Instant.now(), Instant.now()));

        rentalRepo.save(new Rental("rent-2", "prop-2", "Other", "201", otherTenant.id(), "Tenant Two",
                owner.id(), null, LocalDate.now(), LocalDate.now().plusMonths(12),
                new BigDecimal("25000"), new BigDecimal("50000"), RentalStatus.ACTIVE, "", Instant.now(), Instant.now()));

        agreementRepo.save(new RentalAgreement(
                "agr-1", "Oakwood 101 Lease", "Standard", "prop-1", "Oakwood", "10 Main St", "101",
                tenant.id(), "Tenant One", owner.id(), "Owner One", assignedManager.id(),
                new BigDecimal("20000"), new BigDecimal("40000"), LocalDate.now(), LocalDate.now().plusMonths(12),
                5, "", List.of(new AgreementClause("cl-1", "Term", "12 months")),
                AgreementStatus.SIGNED, null, null, owner.id(), "Owner One", Instant.now(), Instant.now()
        ));
    }

    private Property propertyWithManager(String id, String managerId) {
        return new Property(id, "Oakwood", "Desc", PropertyType.APARTMENT, "10 Main St", "Chennai", "TN", "600001",
                2, 2, new BigDecimal("1000"), AreaUnit.SQFT, new BigDecimal("20000"), new BigDecimal("40000"),
                3, 2, PropertyStatus.AVAILABLE, List.of(), List.of(), FurnishingStatus.FURNISHED, true, null,
                owner.id(), managerId, Instant.now(), Instant.now());
    }

    private User user(String id, String name, String email, UserRole role) {
        return new User(id, name, email, "hash", role, "IN", "+91", "9876543210", null, "", Instant.now(),
                NotificationPreferences.defaults(), PrivacySettings.defaults());
    }

    private CreateInspectionRequest sampleMoveIn(String propertyId, String rentalId, String agreementId, InspectionStatus status) {
        return new CreateInspectionRequest(
                "Move-In Unit 101",
                InspectionType.MOVE_IN,
                propertyId,
                rentalId,
                agreementId,
                LocalDate.now(),
                status,
                "Initial walkthrough",
                List.of(new InspectionRoom("room-1", RoomCategory.LIVING_ROOM, "Living Room", ConditionRating.GOOD, "Clean",
                        List.of(new ChecklistItem("item-1", "Walls", ConditionRating.GOOD, "", true))))
        );
    }

    @Test
    void shouldValidateRentalPropertyAndAgreementRelationships() {
        // Tenant cannot create inspections
        assertThatThrownBy(() -> inspectionService.create(sampleMoveIn("prop-1", "rent-1", "agr-1", InspectionStatus.DRAFT), tenant))
                .isInstanceOf(ForbiddenException.class);

        // Rental belongs to prop-2, not prop-1
        assertThatThrownBy(() -> inspectionService.create(sampleMoveIn("prop-1", "rent-2", null, InspectionStatus.DRAFT), owner))
                .isInstanceOf(BadRequestException.class);

        // Agreement belongs to prop-1/tenant-1, not rent-2
        assertThatThrownBy(() -> inspectionService.create(sampleMoveIn("prop-2", "rent-2", "agr-1", InspectionStatus.DRAFT), owner))
                .isInstanceOf(BadRequestException.class);

        // Cannot start in Acknowledged status
        assertThatThrownBy(() -> inspectionService.create(sampleMoveIn("prop-1", "rent-1", "agr-1", InspectionStatus.ACKNOWLEDGED), owner))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldManageChecklistItemsAndTrackSubmittedDate() {
        InspectionDto created = inspectionService.create(
                sampleMoveIn("prop-1", "rent-1", "agr-1", InspectionStatus.DRAFT), assignedManager);
        assertThat(created.submittedDate()).isNull();
        assertThat(created.inspectorId()).isEqualTo(assignedManager.id());
        assertThat(created.tenantAck().isDemoRecord()).isTrue();
        assertThat(created.ownerAck().isDemoRecord()).isTrue();

        InspectionDto withItem = inspectionService.addChecklistItem(
                created.id(), "room-1",
                new AddChecklistItemRequest("Ceiling Fan", ConditionRating.EXCELLENT, "Quiet", false),
                assignedManager
        );
        assertThat(withItem.rooms().get(0).items()).hasSize(2);
        String newItemId = withItem.rooms().get(0).items().get(1).id();

        InspectionDto toggled = inspectionService.updateChecklistItem(
                created.id(), "room-1", newItemId,
                new UpdateChecklistItemRequest(null, ConditionRating.GOOD, "Verified", true),
                owner
        );
        assertThat(toggled.rooms().get(0).items().get(1).completed()).isTrue();

        InspectionDto submitted = inspectionService.update(
                created.id(),
                new UpdateInspectionRequest(null, null, InspectionStatus.SUBMITTED, "Ready", null),
                assignedManager
        );
        assertThat(submitted.status()).isEqualTo(InspectionStatus.SUBMITTED);
        assertThat(submitted.submittedDate()).isNotNull();
    }

    @Test
    void shouldEnforceDualPartyAcknowledgementsAndLockAfterAcknowledged() {
        InspectionDto created = inspectionService.create(
                sampleMoveIn("prop-1", "rent-1", "agr-1", InspectionStatus.SUBMITTED), owner);

        // Manager and Admin rejected (cannot impersonate tenant/owner)
        assertThatThrownBy(() -> inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "ok"), assignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "ok"), admin))
                .isInstanceOf(ForbiddenException.class);

        // Other tenant rejected
        assertThatThrownBy(() -> inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "ok"), otherTenant))
                .isInstanceOf(ForbiddenException.class);

        // Changes Requested requires a comment
        assertThatThrownBy(() -> inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.CHANGES_REQUESTED, "   "), tenant))
                .isInstanceOf(BadRequestException.class);

        // Tenant requests changes
        InspectionDto changesReq = inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.CHANGES_REQUESTED, "Scratch on wall"), tenant);
        assertThat(changesReq.status()).isEqualTo(InspectionStatus.CHANGES_REQUESTED);
        assertThat(changesReq.tenantAck().isDemoRecord()).isTrue();

        // Owner resubmits -> resets acknowledgements
        InspectionDto resubmitted = inspectionService.update(
                created.id(), new UpdateInspectionRequest(null, null, InspectionStatus.SUBMITTED, "Wall noted", null), owner);
        assertThat(resubmitted.tenantAck().status()).isEqualTo(AcknowledgementStatus.PENDING);

        // Tenant accepts -> still Submitted
        InspectionDto tenantAccepted = inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "Looks good"), tenant);
        assertThat(tenantAccepted.status()).isEqualTo(InspectionStatus.SUBMITTED);

        // Owner accepts -> Acknowledged & locked
        InspectionDto acknowledged = inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "Confirmed"), owner);
        assertThat(acknowledged.status()).isEqualTo(InspectionStatus.ACKNOWLEDGED);
        assertThat(acknowledged.ownerAck().isDemoRecord()).isTrue();

        assertThatThrownBy(() -> inspectionService.update(
                created.id(), new UpdateInspectionRequest("Tampered", null, null, null, null), owner))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> inspectionService.addChecklistItem(
                created.id(), "room-1", new AddChecklistItemRequest("Late Item", ConditionRating.GOOD, "", false), admin))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "Again"), tenant))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldEnforceLiveManagerReassignmentAndRoleScopedListing() {
        InspectionDto insp = inspectionService.create(
                sampleMoveIn("prop-1", "rent-1", "agr-1", InspectionStatus.DRAFT), assignedManager);
        inspectionService.create(new CreateInspectionRequest(
                "Move-Out 201", InspectionType.MOVE_OUT, "prop-2", "rent-2", null,
                LocalDate.now().plusDays(10), InspectionStatus.SUBMITTED, "", List.of()), owner);

        // Reassign prop-1 from mgr-1 to mgr-2
        propertyRepo.save(propertyWithManager("prop-1", newManager.id()));

        assertThatThrownBy(() -> inspectionService.getById(insp.id(), assignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThat(inspectionService.list(null, null, null, null, null, 0, 10, "updatedAt", "desc", assignedManager).totalElements()).isZero();
        assertThat(inspectionService.getById(insp.id(), newManager).id()).isEqualTo(insp.id());

        // Tenant sees only own inspection
        PagedResponse<InspectionDto> tenantList = inspectionService.list(null, null, null, null, null, 0, 10, "updatedAt", "desc", tenant);
        assertThat(tenantList.totalElements()).isEqualTo(1);

        // Summary counts match visible set for admin
        InspectionSummaryDto summary = inspectionService.summary(admin);
        assertThat(summary.total()).isEqualTo(2);
        assertThat(summary.moveIn()).isEqualTo(1);
        assertThat(summary.moveOut()).isEqualTo(1);

        // Missing ID returns 404
        assertThatThrownBy(() -> inspectionService.getById("missing", admin))
                .isInstanceOf(ResourceNotFoundException.class);

        // Notifications were emitted (never self-notifying creator mgr-1)
        assertThat(notificationRepo.findByTargetUserId(tenant.id())).isNotEmpty();
        assertThat(notificationRepo.findByTargetUserId(assignedManager.id())).isEmpty();
        assertThat(auditRepo.findAll()).hasSize(2);
    }

    @Test
    void shouldResetAcknowledgementsWhenEditingSubmittedInspection() {
        InspectionDto created = inspectionService.create(
                sampleMoveIn("prop-1", "rent-1", "agr-1", InspectionStatus.SUBMITTED), owner);

        InspectionDto tenantAccepted = inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "Clean"), tenant);
        assertThat(tenantAccepted.tenantAck().status()).isEqualTo(AcknowledgementStatus.ACCEPTED);

        // Editing review-relevant content on Submitted inspection must reset both acks to Pending
        InspectionDto edited = inspectionService.update(
                created.id(),
                new UpdateInspectionRequest(null, null, null, "Updated damage notes", null),
                owner
        );
        assertThat(edited.tenantAck().status()).isEqualTo(AcknowledgementStatus.PENDING);
        assertThat(edited.ownerAck().status()).isEqualTo(AcknowledgementStatus.PENDING);

        // Owner accepting alone cannot lock the inspection as Acknowledged
        InspectionDto ownerOnly = inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "Reviewed"), owner);
        assertThat(ownerOnly.status()).isEqualTo(InspectionStatus.SUBMITTED);
        assertThat(ownerOnly.tenantAck().status()).isEqualTo(AcknowledgementStatus.PENDING);
    }

    @Test
    void shouldRejectDuplicateRoomAndChecklistItemIds() {
        CreateInspectionRequest dupRooms = new CreateInspectionRequest(
                "Dup Rooms", InspectionType.MOVE_IN, "prop-1", "rent-1", null, LocalDate.now(),
                InspectionStatus.DRAFT, "",
                List.of(
                        new InspectionRoom("room-dup", RoomCategory.LIVING_ROOM, "Living A", ConditionRating.GOOD, "", List.of()),
                        new InspectionRoom("room-dup", RoomCategory.BEDROOM, "Bedroom B", ConditionRating.GOOD, "", List.of())
                )
        );
        assertThatThrownBy(() -> inspectionService.create(dupRooms, owner))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Duplicate room ID");

        CreateInspectionRequest dupItems = new CreateInspectionRequest(
                "Dup Items", InspectionType.MOVE_IN, "prop-1", "rent-1", null, LocalDate.now(),
                InspectionStatus.DRAFT, "",
                List.of(new InspectionRoom("room-1", RoomCategory.LIVING_ROOM, "Living", ConditionRating.GOOD, "",
                        List.of(
                                new ChecklistItem("item-dup", "Wall 1", ConditionRating.GOOD, "", false),
                                new ChecklistItem("item-dup", "Wall 2", ConditionRating.FAIR, "", false)
                        )))
        );
        assertThatThrownBy(() -> inspectionService.create(dupItems, owner))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Duplicate checklist item ID");
    }

    @Test
    void shouldRejectDowngradingSubmittedInspectionOrResetState() {
        InspectionDto submitted = inspectionService.create(
                sampleMoveIn("prop-1", "rent-1", "agr-1", InspectionStatus.SUBMITTED), owner);

        assertThatThrownBy(() -> inspectionService.update(
                submitted.id(), new UpdateInspectionRequest(null, null, InspectionStatus.DRAFT, null, null), owner))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> inspectionService.update(
                submitted.id(), new UpdateInspectionRequest(null, null, InspectionStatus.IN_PROGRESS, null, null), owner))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldBlockUpdateChecklistItemWhenInspectionIsAcknowledged() {
        InspectionDto created = inspectionService.create(
                sampleMoveIn("prop-1", "rent-1", "agr-1", InspectionStatus.SUBMITTED), owner);
        inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "Ok"), tenant);
        InspectionDto locked = inspectionService.submitAcknowledgement(
                created.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "Ok"), owner);
        assertThat(locked.status()).isEqualTo(InspectionStatus.ACKNOWLEDGED);

        assertThatThrownBy(() -> inspectionService.updateChecklistItem(
                locked.id(), "room-1", "item-1",
                new UpdateChecklistItemRequest("Tampered", ConditionRating.DAMAGED, "Changed", false),
                owner
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldRejectNonOwnerOwnerAcknowledgementAndNonExistentAgreement() {
        assertThatThrownBy(() -> inspectionService.create(
                sampleMoveIn("prop-1", "rent-1", "missing-agr", InspectionStatus.DRAFT), owner))
                .isInstanceOf(ResourceNotFoundException.class);

        InspectionDto submitted = inspectionService.create(
                sampleMoveIn("prop-1", "rent-1", "agr-1", InspectionStatus.SUBMITTED), owner);

        assertThatThrownBy(() -> inspectionService.submitAcknowledgement(
                submitted.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "Impersonate"), otherOwner))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void shouldRejectFailedCreateWithoutEmittingAuditOrNotifications() {
        int auditBefore = auditRepo.findAll().size();
        int tenantNotifBefore = notificationRepo.findByTargetUserId(tenant.id()).size();

        assertThatThrownBy(() -> inspectionService.create(
                sampleMoveIn("prop-1", "rent-2", null, InspectionStatus.SUBMITTED), owner))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> inspectionService.create(
                sampleMoveIn("prop-1", "rent-1", "agr-1", InspectionStatus.SUBMITTED), tenant))
                .isInstanceOf(ForbiddenException.class);

        assertThat(auditRepo.findAll()).hasSize(auditBefore);
        assertThat(notificationRepo.findByTargetUserId(tenant.id())).hasSize(tenantNotifBefore);
    }

    @Test
    void shouldVerifyExactNotificationRecipientsOnSubmitAndAcknowledgement() {
        InspectionDto draft = inspectionService.create(
                sampleMoveIn("prop-1", "rent-1", "agr-1", InspectionStatus.DRAFT), owner);
        notificationRepo.clear();

        // Owner submits -> tenant & assigned manager notified, owner NOT self-notified, unassigned mgr-2 NOT notified
        inspectionService.update(
                draft.id(), new UpdateInspectionRequest(null, null, InspectionStatus.SUBMITTED, null, null), owner);
        assertThat(notificationRepo.findByTargetUserId(tenant.id())).hasSize(1);
        assertThat(notificationRepo.findByTargetUserId(assignedManager.id())).hasSize(1);
        assertThat(notificationRepo.findByTargetUserId(owner.id())).isEmpty();
        assertThat(notificationRepo.findByTargetUserId(newManager.id())).isEmpty();

        notificationRepo.clear();

        // Tenant acknowledges -> owner & assigned manager notified, tenant NOT self-notified, unassigned mgr-2 NOT notified
        inspectionService.submitAcknowledgement(
                draft.id(), new SubmitAcknowledgementRequest(AcknowledgementStatus.ACCEPTED, "Looks great"), tenant);
        assertThat(notificationRepo.findByTargetUserId(owner.id())).hasSize(1);
        assertThat(notificationRepo.findByTargetUserId(assignedManager.id())).hasSize(1);
        assertThat(notificationRepo.findByTargetUserId(tenant.id())).isEmpty();
        assertThat(notificationRepo.findByTargetUserId(newManager.id())).isEmpty();
    }
}
