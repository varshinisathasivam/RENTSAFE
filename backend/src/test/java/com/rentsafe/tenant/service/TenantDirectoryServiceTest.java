package com.rentsafe.tenant.service;

import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.ResourceNotFoundException;
import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalStatus;
import com.rentsafe.rental.repository.InMemoryRentalRepository;
import com.rentsafe.tenant.dto.TenantSummaryDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TenantDirectoryServiceTest {

    private TenantDirectoryService tenantDirectoryService;

    private final AuthenticatedUser ownerA = new AuthenticatedUser("usr-owner-a", "oa@test.local", UserRole.OWNER, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser ownerB = new AuthenticatedUser("usr-owner-b", "ob@test.local", UserRole.OWNER, "t2", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser assignedManager = new AuthenticatedUser("usr-mgr-1", "m1@test.local", UserRole.MANAGER, "t3", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser unassignedManager = new AuthenticatedUser("usr-mgr-2", "m2@test.local", UserRole.MANAGER, "t4", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenantPublicPhone = new AuthenticatedUser("usr-t-1", "t1@test.local", UserRole.TENANT, "t5", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenantPrivatePhone = new AuthenticatedUser("usr-t-2", "t2@test.local", UserRole.TENANT, "t6", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser admin = new AuthenticatedUser("usr-admin-1", "ad@test.local", UserRole.ADMIN, "t7", Instant.now().plusSeconds(3600));

    @BeforeEach
    void setUp() {
        InMemoryUserRepository userRepo = new InMemoryUserRepository();
        InMemoryRentalRepository rentalRepo = new InMemoryRentalRepository();
        tenantDirectoryService = new TenantDirectoryService(userRepo, rentalRepo);

        userRepo.save(new User("usr-t-1", "Alex Morgan", "alex@test.local", "h", UserRole.TENANT,
                "US", "+1", "2025550173", null, "", Instant.now(),
                NotificationPreferences.defaults(), new PrivacySettings(true, true, "team")));

        userRepo.save(new User("usr-t-2", "Priya Nair", "priya@test.local", "h", UserRole.TENANT,
                "IN", "+91", "9876543210", null, "", Instant.now(),
                NotificationPreferences.defaults(), new PrivacySettings(false, true, "team")));

        rentalRepo.save(new Rental("rent-1", "prop-a", "Oakwood", "101", "usr-t-1", "Alex Morgan",
                "usr-owner-a", "usr-mgr-1", LocalDate.now(), LocalDate.now().plusMonths(12),
                new BigDecimal("20000"), new BigDecimal("40000"), RentalStatus.ACTIVE, "", Instant.now(), Instant.now()));

        // Same tenant also rents from Owner B — Owner A must NOT see this rental
        rentalRepo.save(new Rental("rent-1b", "prop-b2", "Lakeview", "305", "usr-t-1", "Alex Morgan",
                "usr-owner-b", null, LocalDate.now(), LocalDate.now().plusMonths(12),
                new BigDecimal("30000"), new BigDecimal("60000"), RentalStatus.ACTIVE, "", Instant.now(), Instant.now()));

        rentalRepo.save(new Rental("rent-2", "prop-b", "Harborview", "204", "usr-t-2", "Priya Nair",
                "usr-owner-b", null, LocalDate.now(), LocalDate.now().plusMonths(12),
                new BigDecimal("25000"), new BigDecimal("50000"), RentalStatus.ACTIVE, "", Instant.now(), Instant.now()));
    }

    @Test
    void shouldScopeCrossOwnerRentalsAndBlockUnassignedManagerWithoutLeakingExistence() {
        TenantSummaryDto alexAsOwnerA = tenantDirectoryService.getById("usr-t-1", ownerA);
        assertThat(alexAsOwnerA.totalRentals()).isEqualTo(1);
        assertThat(alexAsOwnerA.activeRentalCount()).isEqualTo(1);
        assertThat(alexAsOwnerA.rentals().get(0).propertyId()).isEqualTo("prop-a");
        assertThat(alexAsOwnerA.phoneShared()).isTrue();

        PagedResponse<TenantSummaryDto> assignedMgrList = tenantDirectoryService.list(null, 0, 20, assignedManager);
        assertThat(assignedMgrList.totalElements()).isEqualTo(1);
        assertThat(assignedMgrList.items().get(0).id()).isEqualTo("usr-t-1");

        // Unassigned manager and unrelated owner get consistent 404 (no existence leakage)
        assertThat(tenantDirectoryService.list(null, 0, 20, unassignedManager).totalElements()).isZero();
        assertThatThrownBy(() -> tenantDirectoryService.getById("usr-t-1", unassignedManager))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> tenantDirectoryService.getById("usr-t-2", ownerA))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> tenantDirectoryService.getById("missing-tenant", ownerA))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldMaskPhoneNumberForCounterpartyWhenPrivacyDisabled() {
        TenantSummaryDto asOwnerB = tenantDirectoryService.getById("usr-t-2", ownerB);
        assertThat(asOwnerB.phoneShared()).isFalse();
        assertThat(asOwnerB.phone()).isNull();
        assertThat(asOwnerB.phoneCallingCode()).isNull();
        assertThat(asOwnerB.phoneCountryCode()).isNull();

        TenantSummaryDto asSelf = tenantDirectoryService.getById("usr-t-2", tenantPrivatePhone);
        assertThat(asSelf.phoneShared()).isTrue();
        assertThat(asSelf.phone()).isEqualTo("9876543210");

        assertThat(tenantDirectoryService.list(null, 0, 20, admin).totalElements()).isEqualTo(2);
        assertThat(tenantDirectoryService.getById("usr-t-2", admin).phoneShared()).isTrue();
    }

    @Test
    void shouldRestrictTenantToOwnSummaryAndReturnConsistent404ForOtherTenants() {
        assertThat(tenantDirectoryService.list(null, 0, 20, tenantPublicPhone).totalElements()).isEqualTo(1);
        assertThat(tenantDirectoryService.getById("usr-t-1", tenantPublicPhone).totalRentals()).isEqualTo(2);
        assertThatThrownBy(() -> tenantDirectoryService.getById("usr-t-2", tenantPublicPhone))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThatThrownBy(() -> tenantDirectoryService.getById("missing-tenant", admin))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldEnforceLivePropertyManagerReassignmentInTenantDirectory() {
        com.rentsafe.auth.repository.InMemoryUserRepository uRepo = new com.rentsafe.auth.repository.InMemoryUserRepository();
        com.rentsafe.rental.repository.InMemoryRentalRepository rRepo = new com.rentsafe.rental.repository.InMemoryRentalRepository();
        com.rentsafe.property.repository.InMemoryPropertyRepository pRepo = new com.rentsafe.property.repository.InMemoryPropertyRepository();
        TenantDirectoryService liveService = new TenantDirectoryService(uRepo, rRepo, pRepo);

        java.time.Instant now = java.time.Instant.now();
        uRepo.save(new User("usr-t-1", "Tenant One", "t1@test.local", "hash", UserRole.TENANT,
                "IN", "+91", "9876543210", null, "", now,
                NotificationPreferences.defaults(), PrivacySettings.defaults()));
        pRepo.save(new com.rentsafe.property.model.Property(
                "prop-live", "Oak", "Desc", com.rentsafe.property.model.PropertyType.APARTMENT,
                "10 St", "Austin", "TX", "78701", 2, 2, new java.math.BigDecimal("1000"),
                com.rentsafe.property.model.AreaUnit.SQFT, new java.math.BigDecimal("1500"),
                new java.math.BigDecimal("2000"), 1, 1, com.rentsafe.property.model.PropertyStatus.AVAILABLE,
                java.util.List.of(), java.util.List.of(), com.rentsafe.property.model.FurnishingStatus.FURNISHED,
                true, null, "usr-owner-a", "usr-mgr-1", now, now));
        rRepo.save(new Rental("rent-live", "prop-live", "Oak", "101", "usr-t-1", "Tenant One",
                "usr-owner-a", "usr-mgr-1", java.time.LocalDate.now(), java.time.LocalDate.now().plusMonths(6),
                new java.math.BigDecimal("1500"), new java.math.BigDecimal("2000"), RentalStatus.ACTIVE, null, now, now));

        AuthenticatedUser oldMgr = new AuthenticatedUser("usr-mgr-1", "m1@test.local", UserRole.MANAGER, "t1", now.plusSeconds(3600));
        AuthenticatedUser newMgr = new AuthenticatedUser("usr-mgr-2", "m2@test.local", UserRole.MANAGER, "t2", now.plusSeconds(3600));

        assertThat(liveService.getById("usr-t-1", oldMgr).id()).isEqualTo("usr-t-1");
        assertThatThrownBy(() -> liveService.getById("usr-t-1", newMgr))
                .isInstanceOf(ResourceNotFoundException.class);

        // Reassign manager on live property.
        pRepo.save(new com.rentsafe.property.model.Property(
                "prop-live", "Oak", "Desc", com.rentsafe.property.model.PropertyType.APARTMENT,
                "10 St", "Austin", "TX", "78701", 2, 2, new java.math.BigDecimal("1000"),
                com.rentsafe.property.model.AreaUnit.SQFT, new java.math.BigDecimal("1500"),
                new java.math.BigDecimal("2000"), 1, 1, com.rentsafe.property.model.PropertyStatus.AVAILABLE,
                java.util.List.of(), java.util.List.of(), com.rentsafe.property.model.FurnishingStatus.FURNISHED,
                true, null, "usr-owner-a", "usr-mgr-2", now, now));

        assertThatThrownBy(() -> liveService.getById("usr-t-1", oldMgr))
                .isInstanceOf(ResourceNotFoundException.class);
        assertThat(liveService.getById("usr-t-1", newMgr).id()).isEqualTo("usr-t-1");
    }
}
