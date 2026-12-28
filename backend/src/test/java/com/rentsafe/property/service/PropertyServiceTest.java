package com.rentsafe.property.service;

import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ConflictException;
import com.rentsafe.common.exception.ForbiddenException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import com.rentsafe.property.dto.CreatePropertyRequest;
import com.rentsafe.property.dto.PropertyDto;
import com.rentsafe.property.dto.PropertySearchCriteria;
import com.rentsafe.property.dto.UpdatePropertyRequest;
import com.rentsafe.property.model.AreaUnit;
import com.rentsafe.property.model.FurnishingStatus;
import com.rentsafe.property.model.PropertyImageMetadata;
import com.rentsafe.property.model.PropertyStatus;
import com.rentsafe.property.model.PropertyType;
import com.rentsafe.property.repository.InMemoryPropertyRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PropertyServiceTest {

    private PropertyService propertyService;

    private final AuthenticatedUser ownerA = new AuthenticatedUser("usr-owner-a", "a@test.local", UserRole.OWNER, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser ownerB = new AuthenticatedUser("usr-owner-b", "b@test.local", UserRole.OWNER, "t2", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser manager = new AuthenticatedUser("usr-mgr-1", "m@test.local", UserRole.MANAGER, "t3", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenant = new AuthenticatedUser("usr-tenant-1", "t@test.local", UserRole.TENANT, "t4", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser admin = new AuthenticatedUser("usr-admin-1", "ad@test.local", UserRole.ADMIN, "t5", Instant.now().plusSeconds(3600));

    @BeforeEach
    void setUp() {
        propertyService = new PropertyService(new InMemoryPropertyRepository());
    }

    private CreatePropertyRequest sampleRequest(String name, String city, BigDecimal rent, PropertyType type, PropertyStatus status) {
        return new CreatePropertyRequest(
                name,
                "Bright modern unit with balcony",
                type,
                "123 Main Street",
                city,
                "CA",
                "94105",
                2,
                2,
                new BigDecimal("1150.50"),
                AreaUnit.SQFT,
                rent,
                new BigDecimal("3000.00"),
                4,
                2,
                status,
                List.of("WiFi", " Gym ", "WiFi"),
                List.of(new PropertyImageMetadata(null, "living.jpg", "image/jpeg", "https://example.local/living.jpg", "Living Room", true)),
                FurnishingStatus.FURNISHED,
                true,
                "https://example.local/cover.jpg",
                manager.id()
        );
    }

    @Test
    void shouldCreatePropertyWithSanitizedFieldsAndDerivedOwnerId() {
        PropertyDto created = propertyService.create(
                sampleRequest("  Oakwood\u0007 Residences  ", "San Francisco", new BigDecimal("2400"), PropertyType.APARTMENT, PropertyStatus.AVAILABLE),
                ownerA
        );

        assertThat(created.id()).startsWith("prop-");
        assertThat(created.name()).isEqualTo("Oakwood Residences");
        assertThat(created.ownerId()).isEqualTo(ownerA.id());
        assertThat(created.rooms()).isEqualTo(2);
        assertThat(created.bedrooms()).isEqualTo(2);
        assertThat(created.amenities()).containsExactly("WiFi", "Gym");
        assertThat(created.images()).hasSize(1);
        assertThat(created.images().get(0).id()).startsWith("img-");
    }

    @Test
    void shouldPreventDuplicatePropertyByNameAddressAndCity() {
        propertyService.create(
                sampleRequest("Harborview Lofts", "Seattle", new BigDecimal("2100"), PropertyType.CONDO, PropertyStatus.AVAILABLE),
                ownerA
        );

        assertThatThrownBy(() -> propertyService.create(
                sampleRequest("  harborview   lofts ", "seattle", new BigDecimal("2200"), PropertyType.CONDO, PropertyStatus.AVAILABLE),
                ownerA
        )).isInstanceOf(ConflictException.class);
    }

    @Test
    void shouldRejectInvalidFinancialsAreaAndUnits() {
        assertThatThrownBy(() -> propertyService.create(
                sampleRequest("Bad Rent", "Austin", BigDecimal.ZERO, PropertyType.HOUSE, PropertyStatus.AVAILABLE),
                ownerA
        )).isInstanceOf(BadRequestException.class);

        CreatePropertyRequest badUnits = new CreatePropertyRequest(
                "Bad Units", "Desc", PropertyType.STUDIO, "10 Elm", "Austin", "TX", "73301",
                1, 1, new BigDecimal("500"), AreaUnit.SQFT, new BigDecimal("1200"), BigDecimal.ZERO,
                2, 5, PropertyStatus.AVAILABLE, List.of(), List.of(), FurnishingStatus.UNFURNISHED, false, null, null
        );
        assertThatThrownBy(() -> propertyService.create(badUnits, ownerA))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Available units");
    }

    @Test
    void shouldEnforceOwnershipAndRoleAuthorization() {
        PropertyDto occupied = propertyService.create(
                sampleRequest("Private Villa", "Boston", new BigDecimal("4500"), PropertyType.HOUSE, PropertyStatus.OCCUPIED),
                ownerA
        );

        assertThatThrownBy(() -> propertyService.create(
                sampleRequest("Tenant Attempt", "Boston", new BigDecimal("1000"), PropertyType.STUDIO, PropertyStatus.AVAILABLE),
                tenant
        )).isInstanceOf(ForbiddenException.class);

        // Tenant cannot view non-available property
        assertThatThrownBy(() -> propertyService.getById(occupied.id(), tenant))
                .isInstanceOf(ForbiddenException.class);

        // Owner B cannot update or delete Owner A's property
        assertThatThrownBy(() -> propertyService.update(
                occupied.id(),
                new UpdatePropertyRequest("Hijacked", null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null),
                ownerB
        )).isInstanceOf(ForbiddenException.class);

        assertThatThrownBy(() -> propertyService.delete(occupied.id(), ownerB))
                .isInstanceOf(ForbiddenException.class);

        // Assigned manager can update
        PropertyDto updatedByManager = propertyService.update(
                occupied.id(),
                new UpdatePropertyRequest(null, "Updated by manager", null, null, null, null, null, null, null, null, null, null, null, null, null, PropertyStatus.AVAILABLE, null, null, null, null, null, null),
                manager
        );
        assertThat(updatedByManager.description()).isEqualTo("Updated by manager");
        assertThat(propertyService.getById(occupied.id(), tenant).status()).isEqualTo(PropertyStatus.AVAILABLE);

        // Admin can delete
        propertyService.delete(occupied.id(), admin);
        assertThatThrownBy(() -> propertyService.getById(occupied.id(), admin))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void shouldSearchFilterPaginateAndSortProperties() {
        propertyService.create(sampleRequest("Alpha Suites", "Chennai", new BigDecimal("1500"), PropertyType.APARTMENT, PropertyStatus.AVAILABLE), ownerA);
        propertyService.create(sampleRequest("Beta Villas", "Bengaluru", new BigDecimal("3200"), PropertyType.HOUSE, PropertyStatus.AVAILABLE), ownerA);
        propertyService.create(sampleRequest("Gamma Studio", "Chennai", new BigDecimal("900"), PropertyType.STUDIO, PropertyStatus.OCCUPIED), ownerA);

        // Tenant sees only Available
        PagedResponse<PropertyDto> tenantAll = propertyService.list(
                new PropertySearchCriteria(null, null, null, null, null, null, null, null, 0, 10, "monthlyRentDefault", "asc"),
                tenant
        );
        assertThat(tenantAll.totalElements()).isEqualTo(2);
        assertThat(tenantAll.items().get(0).name()).isEqualTo("Alpha Suites");

        // Search by location + rent range
        PagedResponse<PropertyDto> ownerFiltered = propertyService.list(
                new PropertySearchCriteria("chennai", null, new BigDecimal("1000"), new BigDecimal("2000"), null, null, null, null, 0, 1, "name", "asc"),
                ownerA
        );
        assertThat(ownerFiltered.totalElements()).isEqualTo(1);
        assertThat(ownerFiltered.totalPages()).isEqualTo(1);
        assertThat(ownerFiltered.items().get(0).name()).isEqualTo("Alpha Suites");

        // Invalid price range
        assertThatThrownBy(() -> propertyService.list(
                new PropertySearchCriteria(null, null, new BigDecimal("3000"), new BigDecimal("1000"), null, null, null, null, 0, 10, "createdAt", "desc"),
                ownerA
        )).isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldRejectUnsafeOrMalformedPropertyImageUrls() {
        CreatePropertyRequest jsUrl = new CreatePropertyRequest(
                "Unsafe Prop", "Desc", PropertyType.APARTMENT, "10 Main St", "Austin", "TX", "78701",
                2, 2, new BigDecimal("1000"), AreaUnit.SQFT, new BigDecimal("1500"), new BigDecimal("2000"),
                1, 1, PropertyStatus.AVAILABLE, List.of(), List.of(), FurnishingStatus.UNFURNISHED,
                false, "javascript:alert(1)", null
        );
        assertThatThrownBy(() -> propertyService.create(jsUrl, ownerA))
                .isInstanceOf(BadRequestException.class);

        CreatePropertyRequest dataMetadataUrl = new CreatePropertyRequest(
                "Unsafe Meta", "Desc", PropertyType.APARTMENT, "11 Main St", "Austin", "TX", "78701",
                2, 2, new BigDecimal("1000"), AreaUnit.SQFT, new BigDecimal("1500"), new BigDecimal("2000"),
                1, 1, PropertyStatus.AVAILABLE, List.of(),
                List.of(new com.rentsafe.property.model.PropertyImageMetadata(
                        "i1", "pic.png", "image/png", "data:image/png;base64,AAAA", "cap", true)),
                FurnishingStatus.UNFURNISHED, false, "https://example.com/ok.png", null
        );
        assertThatThrownBy(() -> propertyService.create(dataMetadataUrl, ownerA))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldPreventManagerFromReassigningPropertyManager() {
        CreatePropertyRequest req = new CreatePropertyRequest(
                "Managed Towers", "Desc", PropertyType.APARTMENT, "22 Pine Rd", "Austin", "TX", "78702",
                2, 2, new BigDecimal("1100"), AreaUnit.SQFT, new BigDecimal("1800"), new BigDecimal("2500"),
                1, 1, PropertyStatus.AVAILABLE, List.of(), List.of(), FurnishingStatus.FURNISHED,
                true, null, manager.id()
        );
        PropertyDto created = propertyService.create(req, ownerA);

        UpdatePropertyRequest hijackAttempt = new UpdatePropertyRequest(
                null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null, "usr-other-mgr"
        );
        assertThatThrownBy(() -> propertyService.update(created.id(), hijackAttempt, manager))
                .isInstanceOf(ForbiddenException.class);

        // Owner CAN reassign manager.
        PropertyDto reassigned = propertyService.update(created.id(), hijackAttempt, ownerA);
        assertThat(reassigned.managerId()).isEqualTo("usr-other-mgr");
    }
}
