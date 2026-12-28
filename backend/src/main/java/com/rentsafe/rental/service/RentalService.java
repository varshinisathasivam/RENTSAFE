package com.rentsafe.rental.service;

import com.rentsafe.audit.model.AuditEntityType;
import com.rentsafe.audit.service.AuditLogService;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.UserRepository;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ConflictException;
import com.rentsafe.common.exception.ForbiddenException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import com.rentsafe.common.util.TextSanitizer;
import com.rentsafe.notification.model.NotificationType;
import com.rentsafe.notification.service.NotificationService;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.repository.PropertyRepository;
import com.rentsafe.rental.dto.ActiveDepositSummaryDto;
import com.rentsafe.rental.dto.CreateRentalRequest;
import com.rentsafe.rental.dto.RentalDto;
import com.rentsafe.rental.dto.UpdateRentalRequest;
import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalStatus;
import com.rentsafe.rental.repository.RentalRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Rental / Lease lifecycle service.
 * <p>
 * Note: Property {@code availableUnits} is intentionally NOT auto-decremented/incremented here
 * until frontend and database teammate contract semantics are confirmed.
 */
@Service
public class RentalService {

    public static final int ENDING_SOON_WINDOW_DAYS = 30;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final RentalRepository rentalRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public RentalService(
            RentalRepository rentalRepository,
            PropertyRepository propertyRepository,
            UserRepository userRepository) {
        this(rentalRepository, propertyRepository, userRepository, null, null);
    }

    @Autowired
    public RentalService(
            RentalRepository rentalRepository,
            PropertyRepository propertyRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            AuditLogService auditLogService) {
        this.rentalRepository = rentalRepository;
        this.propertyRepository = propertyRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    public RentalDto create(CreateRentalRequest request, AuthenticatedUser actor) {
        Property property = requireProperty(request.propertyId());
        requireCanManageProperty(property, actor);

        User tenant = requireTenant(request.tenantId());
        String unitNumber = requireSanitizedText(request.unitNumber(), 40, "Unit number is required.");
        validateDates(request.startDate(), request.endDate());
        validateFinancials(request.monthlyRent(), request.securityDeposit());

        RentalStatus requestedStatus = request.status() != null ? request.status() : RentalStatus.ACTIVE;
        RentalStatus effectiveStatus = resolveStatus(requestedStatus, request.endDate(), LocalDate.now());

        if (effectiveStatus != RentalStatus.ENDED
                && rentalRepository.existsActiveForPropertyAndUnit(property.id(), normalizeKey(unitNumber), null)) {
            throw new ConflictException(
                    "An active rental already exists for " + property.name() + " (" + unitNumber + ").");
        }

        // Derive ownership and management strictly from the verified property record and JWT context.
        String ownerId = property.ownerId();
        String managerId = property.managerId();
        Instant now = Instant.now();

        Rental rental = new Rental(
                "rent-" + UUID.randomUUID(),
                property.id(),
                property.name(),
                unitNumber,
                tenant.id(),
                tenant.name(),
                ownerId,
                managerId,
                request.startDate(),
                request.endDate(),
                request.monthlyRent(),
                request.securityDeposit(),
                effectiveStatus,
                TextSanitizer.sanitize(request.notes(), 1000),
                now,
                now
        );

        Rental saved = rentalRepository.save(rental);
        recordAudit(actor, "Created rental for " + saved.propertyName() + " (" + saved.unitNumber() + ")", saved.id());
        if (!actor.id().equals(saved.tenantId())) {
            notifyUser(saved.tenantId(), "New Rental Created",
                    "You were assigned to " + saved.propertyName() + " (" + saved.unitNumber() + ").", saved.id());
        }
        if (!actor.id().equals(saved.ownerId())) {
            notifyUser(saved.ownerId(), "New Rental Created",
                    saved.tenantName() + " assigned to " + saved.propertyName() + " (" + saved.unitNumber() + ").", saved.id());
        }
        if (saved.managerId() != null && !saved.managerId().isBlank() && !actor.id().equals(saved.managerId())) {
            notifyUser(saved.managerId(), "New Rental Created",
                    saved.tenantName() + " assigned to " + saved.propertyName() + " (" + saved.unitNumber() + ").", saved.id());
        }
        return RentalDto.from(saved);
    }

    public RentalDto getById(String id, AuthenticatedUser actor) {
        Rental rental = withDerivedStatus(requireRental(id));
        requireCanView(rental, actor);
        return RentalDto.from(rental);
    }

    public PagedResponse<RentalDto> list(
            RentalStatus statusFilter,
            String propertyId,
            String search,
            int page,
            int size,
            String sortBy,
            String sortDir,
            AuthenticatedUser actor) {

        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        String safeSortBy = normalizeSortBy(sortBy);
        String safeSortDir = "asc".equalsIgnoreCase(sortDir) ? "asc" : "desc";
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        Comparator<Rental> comparator = buildComparator(safeSortBy);
        if ("desc".equals(safeSortDir)) {
            comparator = comparator.reversed();
        }

        List<Rental> filtered = rentalRepository.findAll().stream()
                .map(this::withDerivedStatus)
                .filter(r -> canView(r, actor))
                .filter(r -> statusFilter == null || r.status() == statusFilter)
                .filter(r -> propertyId == null || propertyId.isBlank() || r.propertyId().equals(propertyId.trim()))
                .filter(r -> query.isEmpty() || matchesSearch(r, query))
                .sorted(comparator)
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());

        List<RentalDto> items = filtered.subList(fromIndex, toIndex).stream()
                .map(RentalDto::from)
                .toList();

        return new PagedResponse<>(items, safePage, safeSize, totalElements, totalPages, safeSortBy, safeSortDir);
    }

    public RentalDto update(String id, UpdateRentalRequest request, AuthenticatedUser actor) {
        Rental existing = requireRental(id);
        requireCanManageRental(existing, actor);

        if (existing.status() == RentalStatus.ENDED
                && request.status() != null
                && request.status() != RentalStatus.ENDED) {
            throw new ConflictException("Ended rentals cannot be reopened directly. Create a new rental instead.");
        }

        String nextUnit = request.unitNumber() != null
                ? requireSanitizedText(request.unitNumber(), 40, "Unit number cannot be blank.")
                : existing.unitNumber();
        LocalDate nextStart = request.startDate() != null ? request.startDate() : existing.startDate();
        LocalDate nextEnd = request.endDate() != null ? request.endDate() : existing.endDate();
        BigDecimal nextRent = request.monthlyRent() != null ? request.monthlyRent() : existing.monthlyRent();
        BigDecimal nextDeposit = request.securityDeposit() != null ? request.securityDeposit() : existing.securityDeposit();

        validateDates(nextStart, nextEnd);
        validateFinancials(nextRent, nextDeposit);

        RentalStatus baseStatus = request.status() != null ? request.status() : existing.status();
        RentalStatus effectiveStatus = resolveStatus(baseStatus, nextEnd, LocalDate.now());

        if (effectiveStatus != RentalStatus.ENDED
                && rentalRepository.existsActiveForPropertyAndUnit(
                        existing.propertyId(), normalizeKey(nextUnit), existing.id())) {
            throw new ConflictException(
                    "An active rental already exists for " + existing.propertyName() + " (" + nextUnit + ").");
        }

        Rental updated = new Rental(
                existing.id(),
                existing.propertyId(),
                existing.propertyName(),
                nextUnit,
                existing.tenantId(),
                existing.tenantName(),
                existing.ownerId(),
                existing.managerId(),
                nextStart,
                nextEnd,
                nextRent,
                nextDeposit,
                effectiveStatus,
                request.notes() != null ? TextSanitizer.sanitize(request.notes(), 1000) : existing.notes(),
                existing.createdAt(),
                Instant.now()
        );

        Rental saved = rentalRepository.save(updated);
        recordAudit(actor, "Updated rental " + saved.propertyName() + " (" + saved.unitNumber() + ")", saved.id());
        return RentalDto.from(saved);
    }

    public RentalDto endRental(String id, AuthenticatedUser actor) {
        Rental existing = requireRental(id);
        requireCanManageRental(existing, actor);

        if (existing.status() == RentalStatus.ENDED) {
            throw new ConflictException("Rental is already ended.");
        }

        LocalDate today = LocalDate.now();
        LocalDate safeEndDate = today.isAfter(existing.startDate()) ? today : existing.endDate();

        Rental ended = new Rental(
                existing.id(),
                existing.propertyId(),
                existing.propertyName(),
                existing.unitNumber(),
                existing.tenantId(),
                existing.tenantName(),
                existing.ownerId(),
                existing.managerId(),
                existing.startDate(),
                safeEndDate,
                existing.monthlyRent(),
                existing.securityDeposit(),
                RentalStatus.ENDED,
                existing.notes(),
                existing.createdAt(),
                Instant.now()
        );

        Rental saved = rentalRepository.save(ended);
        recordAudit(actor, "Ended rental " + saved.propertyName() + " (" + saved.unitNumber() + ")", saved.id());
        notifyUser(saved.tenantId(), "Rental Marked as Ended",
                saved.propertyName() + " (" + saved.unitNumber() + ") lease has been ended.", saved.id());
        notifyUser(saved.ownerId(), "Rental Marked as Ended",
                saved.propertyName() + " (" + saved.unitNumber() + ") lease has been ended.", saved.id());
        return RentalDto.from(saved);
    }

    private void notifyUser(String userId, String title, String message, String entityId) {
        if (notificationService != null && userId != null) {
            notificationService.push(userId, NotificationType.RENTAL, title, message, "/rentals", entityId);
        }
    }

    private void recordAudit(AuthenticatedUser actor, String action, String entityId) {
        if (auditLogService != null) {
            String actorName = userRepository.findById(actor.id()).map(User::name).orElse(actor.email());
            auditLogService.record(actor.id(), actorName, actor.role(), action, AuditEntityType.RENTAL, entityId);
        }
    }

    public ActiveDepositSummaryDto calculateTotalActiveDeposits(AuthenticatedUser actor) {
        List<Rental> active = rentalRepository.findAll().stream()
                .map(this::withDerivedStatus)
                .filter(r -> canView(r, actor))
                .filter(r -> r.status() == RentalStatus.ACTIVE || r.status() == RentalStatus.ENDING_SOON)
                .toList();

        BigDecimal total = active.stream()
                .map(Rental::securityDeposit)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new ActiveDepositSummaryDto(total, active.size());
    }

    public static RentalStatus resolveStatus(RentalStatus storedStatus, LocalDate endDate, LocalDate today) {
        if (storedStatus == RentalStatus.ENDED || storedStatus == RentalStatus.PENDING) {
            return storedStatus;
        }
        if (endDate != null && !endDate.isAfter(today.plusDays(ENDING_SOON_WINDOW_DAYS))) {
            return RentalStatus.ENDING_SOON;
        }
        return RentalStatus.ACTIVE;
    }

    private Rental withDerivedStatus(Rental rental) {
        return rental.withStatus(resolveStatus(rental.status(), rental.endDate(), LocalDate.now()));
    }

    private Property requireProperty(String propertyId) {
        return propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found."));
    }

    private User requireTenant(String tenantId) {
        User user = userRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Tenant user not found."));
        if (user.role() != UserRole.TENANT) {
            throw new BadRequestException("Selected user must have the tenant role.");
        }
        return user;
    }

    private Rental requireRental(String id) {
        return rentalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Rental not found."));
    }

    private void requireCanManageProperty(Property property, AuthenticatedUser actor) {
        if (actor.role() == UserRole.ADMIN) {
            return;
        }
        if (actor.role() == UserRole.OWNER && actor.id().equals(property.ownerId())) {
            return;
        }
        if (actor.role() == UserRole.MANAGER && actor.id().equals(property.managerId())) {
            return;
        }
        throw new ForbiddenException("You do not have permission to create a rental for this property.");
    }

    private void requireCanManageRental(Rental rental, AuthenticatedUser actor) {
        if (actor.role() == UserRole.ADMIN) {
            return;
        }
        if (actor.role() == UserRole.OWNER && actor.id().equals(rental.ownerId())) {
            return;
        }
        if (actor.role() == UserRole.MANAGER && isCurrentPropertyManager(rental.propertyId(), actor)) {
            return;
        }
        throw new ForbiddenException("You do not have permission to modify this rental.");
    }

    private void requireCanView(Rental rental, AuthenticatedUser actor) {
        if (!canView(rental, actor)) {
            throw new ForbiddenException("You do not have permission to view this rental.");
        }
    }

    private boolean canView(Rental rental, AuthenticatedUser actor) {
        return switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(rental.ownerId());
            // Managers can ONLY access rentals on properties currently assigned to them.
            case MANAGER -> isCurrentPropertyManager(rental.propertyId(), actor);
            case TENANT -> actor.id().equals(rental.tenantId());
        };
    }

    private boolean isCurrentPropertyManager(String propertyId, AuthenticatedUser actor) {
        return propertyRepository.findById(propertyId)
                .map(Property::managerId)
                .filter(managerId -> managerId != null && actor.id().equals(managerId))
                .isPresent();
    }

    private void validateDates(LocalDate startDate, LocalDate endDate) {
        if (startDate == null || endDate == null) {
            throw new BadRequestException("Start and end dates are required.");
        }
        if (!endDate.isAfter(startDate)) {
            throw new BadRequestException("End date must be after start date.");
        }
    }

    private void validateFinancials(BigDecimal monthlyRent, BigDecimal securityDeposit) {
        if (monthlyRent == null || monthlyRent.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Monthly rent must be greater than zero.");
        }
        if (securityDeposit == null || securityDeposit.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Security deposit cannot be negative.");
        }
    }

    private boolean matchesSearch(Rental rental, String query) {
        return containsIgnoreCase(rental.propertyName(), query)
                || containsIgnoreCase(rental.unitNumber(), query)
                || containsIgnoreCase(rental.tenantName(), query);
    }

    private boolean containsIgnoreCase(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String normalizeSortBy(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "createdAt";
        }
        return switch (sortBy.trim()) {
            case "createdAt", "updatedAt", "startDate", "endDate", "monthlyRent", "securityDeposit", "propertyName", "unitNumber" ->
                    sortBy.trim();
            default -> throw new BadRequestException("Unsupported sort field: " + sortBy);
        };
    }

    private Comparator<Rental> buildComparator(String sortBy) {
        return switch (sortBy) {
            case "updatedAt" -> Comparator.comparing(Rental::updatedAt);
            case "startDate" -> Comparator.comparing(Rental::startDate);
            case "endDate" -> Comparator.comparing(Rental::endDate);
            case "monthlyRent" -> Comparator.comparing(Rental::monthlyRent);
            case "securityDeposit" -> Comparator.comparing(Rental::securityDeposit);
            case "propertyName" -> Comparator.comparing(Rental::propertyName, String.CASE_INSENSITIVE_ORDER);
            case "unitNumber" -> Comparator.comparing(Rental::unitNumber, String.CASE_INSENSITIVE_ORDER);
            default -> Comparator.comparing(Rental::createdAt);
        };
    }

    private String requireSanitizedText(String value, int maxLength, String message) {
        String cleaned = TextSanitizer.sanitize(value, maxLength);
        if (cleaned.isBlank()) {
            throw new BadRequestException(message);
        }
        return cleaned;
    }

    private String normalizeKey(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
