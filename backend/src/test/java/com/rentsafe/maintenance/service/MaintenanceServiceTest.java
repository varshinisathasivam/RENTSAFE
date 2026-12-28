package com.rentsafe.maintenance.service;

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
import com.rentsafe.maintenance.dto.AddMaintenanceCommentRequest;
import com.rentsafe.maintenance.dto.CreateMaintenanceRequest;
import com.rentsafe.maintenance.dto.MaintenanceDto;
import com.rentsafe.maintenance.dto.UpdateMaintenanceStatusRequest;
import com.rentsafe.maintenance.model.MaintenancePriority;
import com.rentsafe.maintenance.model.MaintenanceStatus;
import com.rentsafe.maintenance.repository.InMemoryMaintenanceRepository;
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

class MaintenanceServiceTest {

    private MaintenanceService maintenanceService;
    private InMemoryPropertyRepository propertyRepo;
    private InMemoryRentalRepository rentalRepo;
    private InMemoryUserRepository userRepo;

    private final AuthenticatedUser owner = new AuthenticatedUser("usr-owner-1", "o@test.local", UserRole.OWNER, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherOwner = new AuthenticatedUser("usr-owner-2", "o2@test.local", UserRole.OWNER, "t2", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser assignedManager = new AuthenticatedUser("usr-mgr-1", "m1@test.local", UserRole.MANAGER, "t3", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser unassignedManager = new AuthenticatedUser("usr-mgr-2", "m2@test.local", UserRole.MANAGER, "t4", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenant = new AuthenticatedUser("usr-tenant-1", "t@test.local", UserRole.TENANT, "t5", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser unrelatedTenant = new AuthenticatedUser("usr-tenant-2", "t2@test.local", UserRole.TENANT, "t6", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser admin = new AuthenticatedUser("usr-admin-1", "a@test.local", UserRole.ADMIN, "t7", Instant.now().plusSeconds(3600));

    @BeforeEach
    void setUp() {
        propertyRepo = new InMemoryPropertyRepository();
        rentalRepo = new InMemoryRentalRepository();
        userRepo = new InMemoryUserRepository();
        maintenanceService = new MaintenanceService(new InMemoryMaintenanceRepository(), propertyRepo, rentalRepo, userRepo);

        userRepo.save(user("usr-owner-1", "Owner One", "o@test.local", UserRole.OWNER));
        userRepo.save(user("usr-mgr-1", "Manager One", "m1@test.local", UserRole.MANAGER));
        userRepo.save(user("usr-mgr-2", "Manager Two", "m2@test.local", UserRole.MANAGER));
        userRepo.save(user("usr-tenant-1", "Tenant One", "t@test.local", UserRole.TENANT));
        userRepo.save(user("usr-tenant-2", "Tenant Two", "t2@test.local", UserRole.TENANT));
        userRepo.save(user("usr-admin-1", "Admin One", "a@test.local", UserRole.ADMIN));

        propertyRepo.save(propertyWithManager(assignedManager.id()));

        rentalRepo.save(new Rental(
                "rent-1", "prop-1", "Oakwood", "101", tenant.id(), "Tenant One",
                owner.id(), assignedManager.id(), LocalDate.now(), LocalDate.now().plusMonths(12),
                new BigDecimal("20000"), new BigDecimal("40000"), RentalStatus.ACTIVE, "", Instant.now(), Instant.now()
        ));
    }

    private Property propertyWithManager(String managerId) {
        return new Property(
                "prop-1", "Oakwood", "Desc", PropertyType.APARTMENT, "10 Main St", "Chennai", "TN", "600001",
                2, 2, new BigDecimal("1000"), AreaUnit.SQFT, new BigDecimal("20000"), new BigDecimal("40000"),
                3, 2, PropertyStatus.AVAILABLE, List.of(), List.of(), FurnishingStatus.FURNISHED, true, null,
                owner.id(), managerId, Instant.now(), Instant.now()
        );
    }

    private User user(String id, String name, String email, UserRole role) {
        return new User(id, name, email, "hash", role, "IN", "+91", "9876543210", null, "", Instant.now(),
                NotificationPreferences.defaults(), PrivacySettings.defaults());
    }

    @Test
    void shouldCreateRequestForActiveTenantAndRejectUnrelatedTenant() {
        MaintenanceDto created = maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "  Kitchen\u0007 ", "Leaking Sink", "Pipe dripping continuously",
                        MaintenancePriority.HIGH, "https://example.local/leak.jpg"),
                tenant
        );

        assertThat(created.id()).startsWith("maint-");
        assertThat(created.status()).isEqualTo(MaintenanceStatus.PENDING);
        assertThat(created.roomName()).isEqualTo("Kitchen");
        assertThat(created.requestedById()).isEqualTo(tenant.id());
        assertThat(created.requestedByName()).isEqualTo("Tenant One");
        assertThat(created.assignedManagerId()).isEqualTo(assignedManager.id());
        assertThat(created.assignedManagerName()).isEqualTo("Manager One");

        assertThatThrownBy(() -> maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Hall", "Fake Issue", "No rental here", MaintenancePriority.LOW, null),
                unrelatedTenant
        )).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void shouldRejectEndedPendingAndExpiredRentalsForTenantCreation() {
        // ENDED rental
        rentalRepo.clear();
        rentalRepo.save(new Rental("rent-ended", "prop-1", "Oakwood", "101", tenant.id(), "Tenant One",
                owner.id(), assignedManager.id(), LocalDate.now().minusMonths(6), LocalDate.now().plusMonths(6),
                new BigDecimal("20000"), new BigDecimal("40000"), RentalStatus.ENDED, "", Instant.now(), Instant.now()));
        assertThatThrownBy(() -> maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Kitchen", "Issue", "Desc", MaintenancePriority.LOW, null), tenant))
                .isInstanceOf(ForbiddenException.class);

        // PENDING rental
        rentalRepo.clear();
        rentalRepo.save(new Rental("rent-pending", "prop-1", "Oakwood", "101", tenant.id(), "Tenant One",
                owner.id(), assignedManager.id(), LocalDate.now().plusDays(10), LocalDate.now().plusMonths(6),
                new BigDecimal("20000"), new BigDecimal("40000"), RentalStatus.PENDING, "", Instant.now(), Instant.now()));
        assertThatThrownBy(() -> maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Kitchen", "Issue", "Desc", MaintenancePriority.LOW, null), tenant))
                .isInstanceOf(ForbiddenException.class);

        // Past endDate rental (un-closed)
        rentalRepo.clear();
        rentalRepo.save(new Rental("rent-expired", "prop-1", "Oakwood", "101", tenant.id(), "Tenant One",
                owner.id(), assignedManager.id(), LocalDate.now().minusMonths(6), LocalDate.now().minusDays(1),
                new BigDecimal("20000"), new BigDecimal("40000"), RentalStatus.ACTIVE, "", Instant.now(), Instant.now()));
        assertThatThrownBy(() -> maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Kitchen", "Issue", "Desc", MaintenancePriority.LOW, null), tenant))
                .isInstanceOf(ForbiddenException.class);

        // ENDING_SOON boundary (endDate == today) is allowed
        rentalRepo.clear();
        rentalRepo.save(new Rental("rent-today", "prop-1", "Oakwood", "101", tenant.id(), "Tenant One",
                owner.id(), assignedManager.id(), LocalDate.now().minusMonths(6), LocalDate.now(),
                new BigDecimal("20000"), new BigDecimal("40000"), RentalStatus.ACTIVE, "", Instant.now(), Instant.now()));
        assertThat(maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Kitchen", "Final Day Leak", "Desc", MaintenancePriority.HIGH, null), tenant)
                .status()).isEqualTo(MaintenanceStatus.PENDING);
    }

    @Test
    void shouldRejectBase64OversizedHostlessAndInvalidImageUrls() {
        assertThatThrownBy(() -> maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Bath", "Leak", "Desc", MaintenancePriority.MEDIUM,
                        "data:image/png;base64,iVBORw0KGgo="), tenant))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Bath", "Leak", "Desc", MaintenancePriority.MEDIUM,
                        "javascript:alert(1)"), tenant))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Bath", "Leak", "Desc", MaintenancePriority.MEDIUM,
                        "https://"), tenant))
                .isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Bath", "Leak", "Desc", MaintenancePriority.MEDIUM,
                        "http://example.local/not valid url"), tenant))
                .isInstanceOf(BadRequestException.class);

        String over500 = "https://example.local/" + "a".repeat(490);
        assertThatThrownBy(() -> maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Bath", "Leak", "Desc", MaintenancePriority.MEDIUM,
                        over500), tenant))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("500");
    }

    @Test
    void shouldEnforceLiveManagerAuthorizationAfterPropertyReassignment() {
        MaintenanceDto created = maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Kitchen", "Broken Faucet", "Needs repair", MaintenancePriority.URGENT, null),
                tenant
        );

        // Reassign property from mgr-1 to mgr-2
        propertyRepo.save(propertyWithManager(unassignedManager.id()));

        // Former manager immediately loses view, comment, and status update access
        assertThatThrownBy(() -> maintenanceService.getById(created.id(), assignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> maintenanceService.addComment(created.id(), new AddMaintenanceCommentRequest("Old mgr comment"), assignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> maintenanceService.updateStatus(created.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.IN_PROGRESS, null), assignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThat(maintenanceService.list(null, null, null, null, 0, 10, "updatedAt", "desc", assignedManager).totalElements()).isZero();

        // Newly assigned manager immediately gains view, comment, and status update access
        assertThat(maintenanceService.getById(created.id(), unassignedManager).id()).isEqualTo(created.id());
        MaintenanceDto updated = maintenanceService.updateStatus(
                created.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.IN_PROGRESS, unassignedManager.id()), unassignedManager);
        assertThat(updated.status()).isEqualTo(MaintenanceStatus.IN_PROGRESS);
        assertThat(updated.assignedManagerId()).isEqualTo(unassignedManager.id());
        assertThat(maintenanceService.addComment(created.id(), new AddMaintenanceCommentRequest("New mgr on it"), unassignedManager).comments()).hasSize(1);
    }

    @Test
    void shouldEnforceStatusTransitionsNoOpTimestampAndTerminalRejectedState() {
        MaintenanceDto created = maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Kitchen", "Broken Faucet", "Needs repair", MaintenancePriority.URGENT, null),
                tenant
        );

        // No-op status update does not change updatedAt
        MaintenanceDto noOp = maintenanceService.updateStatus(
                created.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.PENDING, null), owner);
        assertThat(noOp.updatedAt()).isEqualTo(created.updatedAt());

        // Cross-tenant comment isolation
        assertThatThrownBy(() -> maintenanceService.addComment(
                created.id(), new AddMaintenanceCommentRequest("Sneaky comment"), unrelatedTenant))
                .isInstanceOf(ForbiddenException.class);

        // Tenant cannot update status
        assertThatThrownBy(() -> maintenanceService.updateStatus(
                created.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.IN_PROGRESS, null), tenant))
                .isInstanceOf(ForbiddenException.class);

        // Other owner cannot view
        assertThatThrownBy(() -> maintenanceService.getById(created.id(), otherOwner))
                .isInstanceOf(ForbiddenException.class);

        // Assigning non-manager or wrong manager rejected
        assertThatThrownBy(() -> maintenanceService.updateStatus(
                created.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.IN_PROGRESS, tenant.id()), owner))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> maintenanceService.updateStatus(
                created.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.IN_PROGRESS, unassignedManager.id()), owner))
                .isInstanceOf(BadRequestException.class);

        // Pending -> In Progress; reverse In Progress -> Pending rejected
        MaintenanceDto inProgress = maintenanceService.updateStatus(
                created.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.IN_PROGRESS, assignedManager.id()), assignedManager);
        assertThat(inProgress.status()).isEqualTo(MaintenanceStatus.IN_PROGRESS);
        assertThatThrownBy(() -> maintenanceService.updateStatus(
                created.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.PENDING, null), assignedManager))
                .isInstanceOf(ConflictException.class);

        // In Progress -> Completed (terminal)
        MaintenanceDto completed = maintenanceService.updateStatus(
                created.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.COMPLETED, null), admin);
        assertThat(completed.status()).isEqualTo(MaintenanceStatus.COMPLETED);
        assertThatThrownBy(() -> maintenanceService.updateStatus(
                created.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.IN_PROGRESS, null), admin))
                .isInstanceOf(ConflictException.class);

        // Comments on Completed do not reopen
        MaintenanceDto commentedCompleted = maintenanceService.addComment(
                created.id(), new AddMaintenanceCommentRequest("  Thanks for fixing!\u0007 "), tenant);
        assertThat(commentedCompleted.status()).isEqualTo(MaintenanceStatus.COMPLETED);
        assertThat(commentedCompleted.comments().get(0).text()).isEqualTo("Thanks for fixing!");

        // REJECTED is also terminal and comments do not reopen it
        MaintenanceDto second = maintenanceService.create(
                new CreateMaintenanceRequest("prop-1", "Balcony", "Paint Peeling", "Cosmetic", MaintenancePriority.LOW, null),
                tenant
        );
        MaintenanceDto rejected = maintenanceService.updateStatus(
                second.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.REJECTED, null), owner);
        assertThat(rejected.status()).isEqualTo(MaintenanceStatus.REJECTED);
        assertThatThrownBy(() -> maintenanceService.updateStatus(
                second.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.PENDING, null), owner))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> maintenanceService.updateStatus(
                second.id(), new UpdateMaintenanceStatusRequest(MaintenanceStatus.COMPLETED, null), owner))
                .isInstanceOf(ConflictException.class);
        assertThat(maintenanceService.addComment(
                second.id(), new AddMaintenanceCommentRequest("Understood"), tenant).status())
                .isEqualTo(MaintenanceStatus.REJECTED);
    }

    @Test
    void shouldSearchFilterPaginateOutOfRangeAndHandleMissingResources() {
        maintenanceService.create(new CreateMaintenanceRequest("prop-1", "Kitchen", "Sink Leak", "Water", MaintenancePriority.HIGH, null), tenant);
        maintenanceService.create(new CreateMaintenanceRequest("prop-1", "Bedroom", "AC Issue", "No cooling", MaintenancePriority.LOW, null), tenant);

        PagedResponse<MaintenanceDto> filtered = maintenanceService.list(
                MaintenanceStatus.PENDING, MaintenancePriority.HIGH, "prop-1", "sink", 0, 10, "title", "asc", owner);
        assertThat(filtered.totalElements()).isEqualTo(1);
        assertThat(filtered.items().get(0).title()).isEqualTo("Sink Leak");

        // Out-of-range page metadata
        PagedResponse<MaintenanceDto> outOfRange = maintenanceService.list(
                null, null, null, null, 5, 1, "title", "asc", owner);
        assertThat(outOfRange.items()).isEmpty();
        assertThat(outOfRange.totalElements()).isEqualTo(2);
        assertThat(outOfRange.totalPages()).isEqualTo(2);

        assertThat(maintenanceService.list(null, null, null, null, 0, 10, "updatedAt", "desc", unassignedManager).totalElements()).isZero();
        assertThatThrownBy(() -> maintenanceService.getById("missing-id", admin))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> maintenanceService.list(null, null, null, null, 0, 10, "badSort", "asc", admin))
                .isInstanceOf(BadRequestException.class);
    }
}
