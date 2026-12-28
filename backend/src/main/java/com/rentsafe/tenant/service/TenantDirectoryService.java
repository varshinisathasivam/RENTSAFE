package com.rentsafe.tenant.service;

import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.UserRepository;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.ResourceNotFoundException;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.repository.PropertyRepository;
import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalStatus;
import com.rentsafe.rental.repository.RentalRepository;
import com.rentsafe.rental.service.RentalService;
import com.rentsafe.tenant.dto.TenantRentalSummaryDto;
import com.rentsafe.tenant.dto.TenantSummaryDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Read-only Tenant Directory service aggregating existing {@link UserRepository}
 * and {@link RentalRepository} without creating duplicate entities or writable CRUD.
 */
@Service
public class TenantDirectoryService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final UserRepository userRepository;
    private final RentalRepository rentalRepository;
    private final PropertyRepository propertyRepository;

    public TenantDirectoryService(UserRepository userRepository, RentalRepository rentalRepository) {
        this(userRepository, rentalRepository, null);
    }

    @Autowired
    public TenantDirectoryService(
            UserRepository userRepository,
            RentalRepository rentalRepository,
            PropertyRepository propertyRepository) {
        this.userRepository = userRepository;
        this.rentalRepository = rentalRepository;
        this.propertyRepository = propertyRepository;
    }

    public PagedResponse<TenantSummaryDto> list(String search, int page, int size, AuthenticatedUser actor) {
        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<Rental> visibleRentals = rentalRepository.findAll().stream()
                .filter(r -> canViewRental(r, actor))
                .toList();

        Map<String, List<Rental>> rentalsByTenant = visibleRentals.stream()
                .collect(Collectors.groupingBy(Rental::tenantId));

        List<User> visibleTenants = switch (actor.role()) {
            case ADMIN -> userRepository.findByRole(UserRole.TENANT);
            case TENANT -> userRepository.findById(actor.id())
                    .filter(u -> u.role() == UserRole.TENANT)
                    .stream().toList();
            case OWNER, MANAGER -> userRepository.findByRole(UserRole.TENANT).stream()
                    .filter(u -> rentalsByTenant.containsKey(u.id()))
                    .toList();
        };

        List<TenantSummaryDto> filtered = visibleTenants.stream()
                .filter(u -> query.isEmpty() || matchesSearch(u, query))
                .sorted(Comparator.comparing(User::name, String.CASE_INSENSITIVE_ORDER))
                .map(u -> toSummary(u, rentalsByTenant.getOrDefault(u.id(), List.of()), actor))
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());

        return new PagedResponse<>(
                filtered.subList(fromIndex, toIndex),
                safePage,
                safeSize,
                totalElements,
                totalPages,
                "name",
                "asc"
        );
    }

    public TenantSummaryDto getById(String tenantId, AuthenticatedUser actor) {
        User tenant = userRepository.findById(tenantId)
                .filter(u -> u.role() == UserRole.TENANT)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant not found."));

        List<Rental> scopedRentals = rentalRepository.findAll().stream()
                .filter(r -> r.tenantId().equals(tenant.id()))
                .filter(r -> canViewRental(r, actor))
                .toList();

        boolean allowed = switch (actor.role()) {
            case ADMIN -> true;
            case TENANT -> actor.id().equals(tenant.id());
            case OWNER, MANAGER -> !scopedRentals.isEmpty();
        };

        if (!allowed) {
            // Return 404 consistently so non-admin callers cannot enumerate tenant account existence.
            throw new ResourceNotFoundException("Tenant not found.");
        }

        return toSummary(tenant, scopedRentals, actor);
    }

    private TenantSummaryDto toSummary(User tenant, List<Rental> rentals, AuthenticatedUser actor) {
        boolean canSeePhone = actor.role() == UserRole.ADMIN
                || actor.id().equals(tenant.id())
                || (tenant.privacySettings() != null && tenant.privacySettings().sharePhoneWithCounterparty());

        LocalDate today = LocalDate.now();
        long activeCount = rentals.stream()
                .map(r -> RentalService.resolveStatus(r.status(), r.endDate(), today))
                .filter(s -> s == RentalStatus.ACTIVE || s == RentalStatus.ENDING_SOON)
                .count();

        List<TenantRentalSummaryDto> rentalSummaries = rentals.stream()
                .sorted(Comparator.comparing(Rental::startDate).reversed())
                .map(TenantRentalSummaryDto::from)
                .toList();

        return new TenantSummaryDto(
                tenant.id(),
                tenant.name(),
                tenant.email(),
                canSeePhone ? tenant.phoneCountryCode() : null,
                canSeePhone ? tenant.phoneCallingCode() : null,
                canSeePhone ? tenant.phone() : null,
                canSeePhone,
                activeCount,
                rentalSummaries.size(),
                rentalSummaries
        );
    }

    private boolean canViewRental(Rental rental, AuthenticatedUser actor) {
        return switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(rental.ownerId());
            case MANAGER -> isCurrentPropertyManager(rental, actor);
            case TENANT -> actor.id().equals(rental.tenantId());
        };
    }

    private boolean isCurrentPropertyManager(Rental rental, AuthenticatedUser actor) {
        if (propertyRepository == null) {
            return rental.managerId() != null && actor.id().equals(rental.managerId());
        }
        return propertyRepository.findById(rental.propertyId())
                .map(Property::managerId)
                .filter(managerId -> managerId != null && actor.id().equals(managerId))
                .isPresent();
    }

    private boolean matchesSearch(User tenant, String query) {
        return (tenant.name() != null && tenant.name().toLowerCase(Locale.ROOT).contains(query))
                || (tenant.email() != null && tenant.email().toLowerCase(Locale.ROOT).contains(query));
    }
}
