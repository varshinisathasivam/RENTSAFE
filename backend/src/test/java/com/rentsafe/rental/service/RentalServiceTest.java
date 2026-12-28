package com.rentsafe.rental.service;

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
import com.rentsafe.property.model.AreaUnit;
import com.rentsafe.property.model.FurnishingStatus;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.model.PropertyStatus;
import com.rentsafe.property.model.PropertyType;
import com.rentsafe.property.repository.InMemoryPropertyRepository;
import com.rentsafe.rental.dto.ActiveDepositSummaryDto;
import com.rentsafe.rental.dto.CreateRentalRequest;
import com.rentsafe.rental.dto.RentalDto;
import com.rentsafe.rental.dto.UpdateRentalRequest;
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

class RentalServiceTest {

    private InMemoryPropertyRepository propertyRepository;
    private InMemoryUserRepository userRepository;
    private RentalService rentalService;

    private final AuthenticatedUser owner = new AuthenticatedUser("usr-owner-1", "o@test.local", UserRole.OWNER, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser assignedManager = new AuthenticatedUser("usr-mgr-1", "m1@test.local", UserRole.MANAGER, "t2", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser unassignedManager = new AuthenticatedUser("usr-mgr-2", "m2@test.local", UserRole.MANAGER, "t3", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenant = new AuthenticatedUser("usr-tenant-1", "t@test.local", UserRole.TENANT, "t4", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherTenant = new AuthenticatedUser("usr-tenant-2", "t2@test.local", UserRole.TENANT, "t5", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser admin = new AuthenticatedUser("usr-admin-1", "a@test.local", UserRole.ADMIN, "t6", Instant.now().plusSeconds(3600));

    private Property property;

    @BeforeEach
    void setUp() {
        propertyRepository = new InMemoryPropertyRepository();
        userRepository = new InMemoryUserRepository();
        rentalService = new RentalService(new InMemoryRentalRepository(), propertyRepository, userRepository);

        userRepository.save(user("usr-owner-1", "Owner One", "o@test.local", UserRole.OWNER));
        userRepository.save(user("usr-tenant-1", "Tenant One", "t@test.local", UserRole.TENANT));
        userRepository.save(user("usr-tenant-2", "Tenant Two", "t2@test.local", UserRole.TENANT));

        property = propertyRepository.save(new Property(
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

    @Test
    void shouldCreateRentalDerivingOwnershipFromPropertyAndNotModifyAvailableUnits() {
        LocalDate start = LocalDate.now().minusDays(10);
        LocalDate end = LocalDate.now().plusMonths(11);

        RentalDto created = rentalService.create(
                new CreateRentalRequest(property.id(), "A-101", tenant.id(), start, end,
                        new BigDecimal("20000"), new BigDecimal("40000"), RentalStatus.ACTIVE, "  Welcome note "),
                assignedManager
        );

        assertThat(created.ownerId()).isEqualTo(owner.id());
        assertThat(created.managerId()).isEqualTo(assignedManager.id());
        assertThat(created.status()).isEqualTo(RentalStatus.ACTIVE);
        assertThat(created.notes()).isEqualTo("Welcome note");
        assertThat(propertyRepository.findById(property.id()).orElseThrow().availableUnits()).isEqualTo(2);
    }

    @Test
    void shouldDeriveEndingSoonStatusWithin30DaysAndPreservePending() {
        RentalDto endingSoon = rentalService.create(
                new CreateRentalRequest(property.id(), "A-102", tenant.id(),
                        LocalDate.now().minusMonths(11), LocalDate.now().plusDays(15),
                        new BigDecimal("20000"), new BigDecimal("40000"), RentalStatus.ACTIVE, null),
                owner
        );
        assertThat(endingSoon.status()).isEqualTo(RentalStatus.ENDING_SOON);

        RentalDto pending = rentalService.create(
                new CreateRentalRequest(property.id(), "A-109", tenant.id(),
                        LocalDate.now().plusDays(1), LocalDate.now().plusDays(20),
                        new BigDecimal("18000"), new BigDecimal("36000"), RentalStatus.PENDING, null),
                owner
        );
        assertThat(pending.status()).isEqualTo(RentalStatus.PENDING);
    }

    @Test
    void shouldRestrictUnassignedManagerFromAccessingRentals() {
        RentalDto created = rentalService.create(
                new CreateRentalRequest(property.id(), "A-103", tenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("18000"), new BigDecimal("36000"), RentalStatus.ACTIVE, null),
                owner
        );

        assertThat(rentalService.getById(created.id(), assignedManager).id()).isEqualTo(created.id());
        assertThatThrownBy(() -> rentalService.getById(created.id(), unassignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThat(rentalService.list(null, null, null, 0, 20, "createdAt", "desc", unassignedManager).totalElements()).isZero();
        assertThat(rentalService.calculateTotalActiveDeposits(unassignedManager).totalActiveDeposits()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThatThrownBy(() -> rentalService.getById(created.id(), otherTenant))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void shouldPreventDuplicateActiveRentalOnCreateAndUpdateAndPreventReopeningEnded() {
        RentalDto first = rentalService.create(
                new CreateRentalRequest(property.id(), "Unit 101", tenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("18000"), new BigDecimal("36000"), RentalStatus.ACTIVE, null),
                owner
        );
        RentalDto second = rentalService.create(
                new CreateRentalRequest(property.id(), "Unit 102", otherTenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("18000"), new BigDecimal("36000"), RentalStatus.ACTIVE, null),
                owner
        );

        assertThatThrownBy(() -> rentalService.create(
                new CreateRentalRequest(property.id(), "  unit   101 ", otherTenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("19000"), new BigDecimal("38000"), RentalStatus.ACTIVE, null),
                owner
        )).isInstanceOf(ConflictException.class);

        assertThatThrownBy(() -> rentalService.update(
                second.id(),
                new UpdateRentalRequest("UNIT 101", null, null, null, null, null, null),
                owner
        )).isInstanceOf(ConflictException.class);

        RentalDto updatedSameUnit = rentalService.update(
                first.id(),
                new UpdateRentalRequest("Unit 101", null, null, new BigDecimal("19500"), null, null, "Updated rent"),
                owner
        );
        assertThat(updatedSameUnit.monthlyRent()).isEqualByComparingTo(new BigDecimal("19500"));

        RentalDto ended = rentalService.endRental(first.id(), owner);
        assertThat(ended.status()).isEqualTo(RentalStatus.ENDED);

        assertThatThrownBy(() -> rentalService.endRental(first.id(), owner))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> rentalService.update(
                first.id(),
                new UpdateRentalRequest(null, null, null, null, null, RentalStatus.ACTIVE, null),
                admin
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldClampEndDateWhenEndingFutureRental() {
        LocalDate futureStart = LocalDate.now().plusDays(15);
        LocalDate futureEnd = LocalDate.now().plusMonths(6);
        RentalDto futureRental = rentalService.create(
                new CreateRentalRequest(property.id(), "F-1", tenant.id(), futureStart, futureEnd,
                        new BigDecimal("15000"), new BigDecimal("30000"), RentalStatus.PENDING, null),
                owner
        );

        RentalDto ended = rentalService.endRental(futureRental.id(), owner);
        assertThat(ended.status()).isEqualTo(RentalStatus.ENDED);
        assertThat(ended.endDate()).isEqualTo(futureEnd);
    }

    @Test
    void shouldValidateReferencesDatesFinancialsAndSortFields() {
        assertThatThrownBy(() -> rentalService.create(
                new CreateRentalRequest("missing-prop", "B-1", tenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("10000"), new BigDecimal("20000"), RentalStatus.ACTIVE, null),
                owner
        )).isInstanceOf(ResourceNotFoundException.class);

        assertThatThrownBy(() -> rentalService.create(
                new CreateRentalRequest(property.id(), "B-1", "missing-tenant",
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("10000"), new BigDecimal("20000"), RentalStatus.ACTIVE, null),
                owner
        )).isInstanceOf(ResourceNotFoundException.class);

        assertThatThrownBy(() -> rentalService.create(
                new CreateRentalRequest(property.id(), "B-1", tenant.id(),
                        LocalDate.now().plusDays(10), LocalDate.now().plusDays(5),
                        new BigDecimal("10000"), new BigDecimal("20000"), RentalStatus.ACTIVE, null),
                owner
        )).isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> rentalService.create(
                new CreateRentalRequest(property.id(), "B-2", owner.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("10000"), new BigDecimal("20000"), RentalStatus.ACTIVE, null),
                owner
        )).isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> rentalService.create(
                new CreateRentalRequest(property.id(), "B-3", tenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        BigDecimal.ZERO, new BigDecimal("20000"), RentalStatus.ACTIVE, null),
                owner
        )).isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> rentalService.create(
                new CreateRentalRequest(property.id(), "B-4", tenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("10000"), new BigDecimal("-1"), RentalStatus.ACTIVE, null),
                owner
        )).isInstanceOf(BadRequestException.class);

        assertThatThrownBy(() -> rentalService.list(null, null, null, 0, 10, "invalidField", "asc", owner))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldFilterPaginateAndCalculateActiveDepositSummaryExcludingEndedAndPending() {
        RentalDto active = rentalService.create(
                new CreateRentalRequest(property.id(), "B-3", tenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("15000"), new BigDecimal("30000"), RentalStatus.ACTIVE, null),
                owner
        );
        rentalService.create(
                new CreateRentalRequest(property.id(), "B-4", tenant.id(),
                        LocalDate.now().minusMonths(10), LocalDate.now().plusDays(10),
                        new BigDecimal("12000"), new BigDecimal("25000"), RentalStatus.ACTIVE, null),
                owner
        );
        rentalService.create(
                new CreateRentalRequest(property.id(), "B-5", tenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("10000"), new BigDecimal("99999"), RentalStatus.PENDING, null),
                owner
        );
        RentalDto toEnd = rentalService.create(
                new CreateRentalRequest(property.id(), "B-6", tenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("10000"), new BigDecimal("88888"), RentalStatus.ACTIVE, null),
                owner
        );
        rentalService.endRental(toEnd.id(), owner);

        ActiveDepositSummaryDto summary = rentalService.calculateTotalActiveDeposits(tenant);
        assertThat(summary.activeRentalCount()).isEqualTo(2);
        assertThat(summary.totalActiveDeposits()).isEqualByComparingTo(new BigDecimal("55000"));

        PagedResponse<RentalDto> filtered = rentalService.list(
                RentalStatus.ACTIVE, property.id(), "B-3", 0, 5, "monthlyRent", "asc", owner
        );
        assertThat(filtered.totalElements()).isEqualTo(1);
        assertThat(filtered.items().get(0).id()).isEqualTo(active.id());
    }

    @Test
    void shouldEnforceLivePropertyManagerReassignment() {
        RentalDto created = rentalService.create(
                new CreateRentalRequest(property.id(), "M-1", tenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("15000"), new BigDecimal("30000"), RentalStatus.ACTIVE, null),
                owner
        );

        assertThat(rentalService.getById(created.id(), assignedManager).id()).isEqualTo(created.id());
        assertThatThrownBy(() -> rentalService.getById(created.id(), unassignedManager))
                .isInstanceOf(ForbiddenException.class);

        // Reassign manager on live property record.
        propertyRepository.save(new Property(
                property.id(), property.name(), property.description(), property.type(),
                property.address(), property.city(), property.state(), property.postalCode(),
                property.bedrooms(), property.bathrooms(), property.area(), property.areaUnit(),
                property.monthlyRentDefault(), property.securityDeposit(), property.totalUnits(),
                property.availableUnits(), property.status(), property.amenities(), property.images(),
                property.furnishingStatus(), property.parkingAvailable(), property.imageUrl(),
                property.ownerId(), unassignedManager.id(), property.createdAt(), Instant.now()
        ));

        assertThatThrownBy(() -> rentalService.getById(created.id(), assignedManager))
                .isInstanceOf(ForbiddenException.class);
        assertThat(rentalService.getById(created.id(), unassignedManager).id()).isEqualTo(created.id());
    }

    @Test
    void shouldNotifyAssignedManagerAndExcludeActorOnRentalCreate() {
        com.rentsafe.notification.repository.InMemoryNotificationRepository notifRepo =
                new com.rentsafe.notification.repository.InMemoryNotificationRepository();
        com.rentsafe.notification.service.NotificationService notifService =
                new com.rentsafe.notification.service.NotificationService(notifRepo, userRepository);
        RentalService serviceWithNotif = new RentalService(
                new InMemoryRentalRepository(), propertyRepository, userRepository, notifService, null);

        serviceWithNotif.create(
                new CreateRentalRequest(property.id(), "N-1", tenant.id(),
                        LocalDate.now(), LocalDate.now().plusMonths(6),
                        new BigDecimal("15000"), new BigDecimal("30000"), RentalStatus.ACTIVE, null),
                owner
        );

        assertThat(notifRepo.findByTargetUserId(owner.id())).isEmpty();
        assertThat(notifRepo.findByTargetUserId(tenant.id())).hasSize(1);
        assertThat(notifRepo.findByTargetUserId(assignedManager.id())).hasSize(1);
    }
}
