package com.rentsafe.property.service;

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
import com.rentsafe.property.dto.CreatePropertyRequest;
import com.rentsafe.property.dto.PropertyDto;
import com.rentsafe.property.dto.PropertySearchCriteria;
import com.rentsafe.property.dto.UpdatePropertyRequest;
import com.rentsafe.property.model.AreaUnit;
import com.rentsafe.property.model.FurnishingStatus;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.model.PropertyImageMetadata;
import com.rentsafe.property.model.PropertyStatus;
import com.rentsafe.property.repository.PropertyRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

@Service
public class PropertyService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int DEFAULT_PAGE_SIZE = 20;

    private final PropertyRepository propertyRepository;
    private final AuditLogService auditLogService;
    private final UserRepository userRepository;

    public PropertyService(PropertyRepository propertyRepository) {
        this(propertyRepository, null, null);
    }

    public PropertyService(PropertyRepository propertyRepository, AuditLogService auditLogService) {
        this(propertyRepository, auditLogService, null);
    }

    @Autowired
    public PropertyService(
            PropertyRepository propertyRepository,
            AuditLogService auditLogService,
            UserRepository userRepository) {
        this.propertyRepository = propertyRepository;
        this.auditLogService = auditLogService;
        this.userRepository = userRepository;
    }

    public PropertyDto create(CreatePropertyRequest request, AuthenticatedUser actor) {
        requireCanCreate(actor);

        String name = requireSanitizedText(request.name(), 150, "Property title is required.");
        String description = TextSanitizer.sanitize(request.description(), 2000);
        String address = requireSanitizedText(request.address(), 240, "Street address is required.");
        String city = requireSanitizedText(request.city(), 100, "City is required.");
        String state = requireSanitizedText(request.state(), 100, "State is required.");
        String postalCode = requireSanitizedText(request.postalCode(), 20, "Postal code is required.");

        int totalUnits = request.totalUnits() != null ? request.totalUnits() : 1;
        int availableUnits = request.availableUnits() != null ? request.availableUnits() : totalUnits;
        validateUnits(totalUnits, availableUnits);

        BigDecimal deposit = request.securityDeposit() != null ? request.securityDeposit() : BigDecimal.ZERO;
        validateFinancials(request.monthlyRentDefault(), deposit);
        validateArea(request.area());

        if (propertyRepository.existsDuplicate(normalizeKey(name), normalizeKey(address), normalizeKey(city), null)) {
            throw new ConflictException("A property with the same name, address, and city already exists.");
        }

        // Always derive ownership/management from the JWT security context — never trust client-supplied ownerId.
        String ownerId = actor.id();
        String managerId = actor.role() == UserRole.MANAGER
                ? actor.id()
                : sanitizeOptional(request.managerId(), 80);

        Instant now = Instant.now();
        Property property = new Property(
                "prop-" + UUID.randomUUID(),
                name,
                description,
                request.type(),
                address,
                city,
                state,
                postalCode,
                request.bedrooms(),
                request.bathrooms(),
                request.area(),
                request.areaUnit() != null ? request.areaUnit() : AreaUnit.SQFT,
                request.monthlyRentDefault(),
                deposit,
                totalUnits,
                availableUnits,
                request.status() != null ? request.status() : PropertyStatus.AVAILABLE,
                sanitizeAmenities(request.amenities()),
                sanitizeImages(request.images()),
                request.furnishingStatus() != null ? request.furnishingStatus() : FurnishingStatus.UNFURNISHED,
                Boolean.TRUE.equals(request.parkingAvailable()),
                validateOptionalHttpUrl(request.imageUrl(), "Property image URL"),
                ownerId,
                managerId,
                now,
                now
        );

        Property saved = propertyRepository.save(property);
        recordAudit(actor, "Added property \"" + saved.name() + "\"", saved.id());
        return PropertyDto.from(saved);
    }

    public PropertyDto getById(String id, AuthenticatedUser actor) {
        Property property = requireProperty(id);
        if (actor.role() == UserRole.TENANT && property.status() != PropertyStatus.AVAILABLE) {
            throw new ForbiddenException("Tenants can only view available properties.");
        }
        return PropertyDto.from(property);
    }

    public PagedResponse<PropertyDto> list(PropertySearchCriteria criteria, AuthenticatedUser actor) {
        validatePriceRange(criteria.minRent(), criteria.maxRent());

        int page = Math.max(0, criteria.page());
        int size = criteria.size() <= 0 ? DEFAULT_PAGE_SIZE : Math.min(criteria.size(), MAX_PAGE_SIZE);
        String sortBy = normalizeSortBy(criteria.sortBy());
        String sortDir = "asc".equalsIgnoreCase(criteria.sortDir()) ? "asc" : "desc";
        String query = criteria.search() == null ? "" : criteria.search().trim().toLowerCase(Locale.ROOT);

        Comparator<Property> comparator = buildComparator(sortBy);
        if ("desc".equals(sortDir)) {
            comparator = comparator.reversed();
        }

        List<Property> filtered = propertyRepository.findAll().stream()
                .filter(p -> actor.role() != UserRole.TENANT || p.status() == PropertyStatus.AVAILABLE)
                .filter(p -> criteria.status() == null || p.status() == criteria.status())
                .filter(p -> criteria.type() == null || p.type() == criteria.type())
                .filter(p -> criteria.minRent() == null || p.monthlyRentDefault().compareTo(criteria.minRent()) >= 0)
                .filter(p -> criteria.maxRent() == null || p.monthlyRentDefault().compareTo(criteria.maxRent()) <= 0)
                .filter(p -> criteria.bedrooms() == null || p.bedrooms() >= criteria.bedrooms())
                .filter(p -> criteria.furnishingStatus() == null || p.furnishingStatus() == criteria.furnishingStatus())
                .filter(p -> criteria.parkingAvailable() == null || p.parkingAvailable() == criteria.parkingAvailable())
                .filter(p -> query.isEmpty() || matchesSearch(p, query))
                .sorted(comparator)
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / size);
        int fromIndex = Math.min(page * size, filtered.size());
        int toIndex = Math.min(fromIndex + size, filtered.size());

        List<PropertyDto> items = filtered.subList(fromIndex, toIndex).stream()
                .map(PropertyDto::from)
                .toList();

        return new PagedResponse<>(items, page, size, totalElements, totalPages, sortBy, sortDir);
    }

    public PropertyDto update(String id, UpdatePropertyRequest request, AuthenticatedUser actor) {
        Property existing = requireProperty(id);
        requireCanModify(existing, actor);

        String name = request.name() != null
                ? requireSanitizedText(request.name(), 150, "Property title cannot be blank.")
                : existing.name();
        String description = request.description() != null
                ? TextSanitizer.sanitize(request.description(), 2000)
                : existing.description();
        String address = request.address() != null
                ? requireSanitizedText(request.address(), 240, "Street address cannot be blank.")
                : existing.address();
        String city = request.city() != null
                ? requireSanitizedText(request.city(), 100, "City cannot be blank.")
                : existing.city();
        String state = request.state() != null
                ? requireSanitizedText(request.state(), 100, "State cannot be blank.")
                : existing.state();
        String postalCode = request.postalCode() != null
                ? requireSanitizedText(request.postalCode(), 20, "Postal code cannot be blank.")
                : existing.postalCode();

        int bedrooms = request.bedrooms() != null ? request.bedrooms() : existing.bedrooms();
        int bathrooms = request.bathrooms() != null ? request.bathrooms() : existing.bathrooms();
        BigDecimal area = request.area() != null ? request.area() : existing.area();
        validateArea(area);

        BigDecimal rent = request.monthlyRentDefault() != null
                ? request.monthlyRentDefault()
                : existing.monthlyRentDefault();
        BigDecimal deposit = request.securityDeposit() != null
                ? request.securityDeposit()
                : existing.securityDeposit();
        validateFinancials(rent, deposit);

        int totalUnits = request.totalUnits() != null ? request.totalUnits() : existing.totalUnits();
        int availableUnits = request.availableUnits() != null ? request.availableUnits() : existing.availableUnits();
        validateUnits(totalUnits, availableUnits);

        if (propertyRepository.existsDuplicate(normalizeKey(name), normalizeKey(address), normalizeKey(city), existing.id())) {
            throw new ConflictException("Another property with the same name, address, and city already exists.");
        }

        String nextManagerId = existing.managerId();
        if (request.managerId() != null) {
            String requestedManagerId = sanitizeOptional(request.managerId(), 80);
            boolean changing = requestedManagerId == null
                    ? existing.managerId() != null
                    : !requestedManagerId.equals(existing.managerId());
            if (changing && actor.role() == UserRole.MANAGER) {
                throw new ForbiddenException("Only the property Owner or an Admin can reassign the property manager.");
            }
            nextManagerId = requestedManagerId;
        }

        Property updated = new Property(
                existing.id(),
                name,
                description,
                request.type() != null ? request.type() : existing.type(),
                address,
                city,
                state,
                postalCode,
                bedrooms,
                bathrooms,
                area,
                request.areaUnit() != null ? request.areaUnit() : existing.areaUnit(),
                rent,
                deposit,
                totalUnits,
                availableUnits,
                request.status() != null ? request.status() : existing.status(),
                request.amenities() != null ? sanitizeAmenities(request.amenities()) : existing.amenities(),
                request.images() != null ? sanitizeImages(request.images()) : existing.images(),
                request.furnishingStatus() != null ? request.furnishingStatus() : existing.furnishingStatus(),
                request.parkingAvailable() != null ? request.parkingAvailable() : existing.parkingAvailable(),
                request.imageUrl() != null ? validateOptionalHttpUrl(request.imageUrl(), "Property image URL") : existing.imageUrl(),
                existing.ownerId(),
                nextManagerId,
                existing.createdAt(),
                Instant.now()
        );

        Property saved = propertyRepository.save(updated);
        recordAudit(actor, "Updated property \"" + saved.name() + "\"", saved.id());
        return PropertyDto.from(saved);
    }

    public void delete(String id, AuthenticatedUser actor) {
        Property existing = requireProperty(id);
        requireCanModify(existing, actor);
        propertyRepository.deleteById(existing.id());
        recordAudit(actor, "Deleted property \"" + existing.name() + "\"", existing.id());
    }

    private void recordAudit(AuthenticatedUser actor, String action, String entityId) {
        if (auditLogService != null) {
            String actorName = userRepository != null
                    ? userRepository.findById(actor.id())
                            .map(User::name)
                            .filter(name -> name != null && !name.isBlank())
                            .orElse(actor.email())
                    : actor.email();
            auditLogService.record(actor.id(), actorName, actor.role(), action, AuditEntityType.PROPERTY, entityId);
        }
    }

    private Property requireProperty(String id) {
        return propertyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found."));
    }

    private void requireCanCreate(AuthenticatedUser actor) {
        if (actor.role() == UserRole.TENANT) {
            throw new ForbiddenException("You do not have permission to add properties.");
        }
    }

    private void requireCanModify(Property property, AuthenticatedUser actor) {
        if (actor.role() == UserRole.ADMIN) {
            return;
        }
        if (actor.role() == UserRole.OWNER && actor.id().equals(property.ownerId())) {
            return;
        }
        if (actor.role() == UserRole.MANAGER && actor.id().equals(property.managerId())) {
            return;
        }
        throw new ForbiddenException("You do not have permission to modify this property.");
    }

    private void validateUnits(int totalUnits, int availableUnits) {
        if (totalUnits < 1) {
            throw new BadRequestException("Total units must be at least 1.");
        }
        if (availableUnits < 0 || availableUnits > totalUnits) {
            throw new BadRequestException("Available units must be between 0 and total units.");
        }
    }

    private void validateFinancials(BigDecimal monthlyRent, BigDecimal securityDeposit) {
        if (monthlyRent == null || monthlyRent.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Monthly rental price must be greater than zero.");
        }
        if (securityDeposit != null && securityDeposit.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Security deposit cannot be negative.");
        }
    }

    private void validateArea(BigDecimal area) {
        if (area != null && area.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Area must be greater than zero.");
        }
    }

    private void validatePriceRange(BigDecimal minRent, BigDecimal maxRent) {
        if (minRent != null && minRent.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Minimum rent cannot be negative.");
        }
        if (maxRent != null && maxRent.compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Maximum rent cannot be negative.");
        }
        if (minRent != null && maxRent != null && minRent.compareTo(maxRent) > 0) {
            throw new BadRequestException("Minimum rent cannot exceed maximum rent.");
        }
    }

    private boolean matchesSearch(Property property, String query) {
        return containsIgnoreCase(property.name(), query)
                || containsIgnoreCase(property.address(), query)
                || containsIgnoreCase(property.city(), query)
                || containsIgnoreCase(property.state(), query)
                || containsIgnoreCase(property.postalCode(), query);
    }

    private boolean containsIgnoreCase(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String normalizeSortBy(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "createdAt";
        }
        return switch (sortBy.trim()) {
            case "name", "monthlyRentDefault", "securityDeposit", "bedrooms", "area", "city", "createdAt", "updatedAt" ->
                    sortBy.trim();
            default -> throw new BadRequestException("Unsupported sort field: " + sortBy);
        };
    }

    private Comparator<Property> buildComparator(String sortBy) {
        return switch (sortBy) {
            case "name" -> Comparator.comparing(Property::name, String.CASE_INSENSITIVE_ORDER);
            case "monthlyRentDefault" -> Comparator.comparing(Property::monthlyRentDefault);
            case "securityDeposit" -> Comparator.comparing(Property::securityDeposit);
            case "bedrooms" -> Comparator.comparingInt(Property::bedrooms);
            case "area" -> Comparator.comparing(
                    Property::area, Comparator.nullsLast(Comparator.naturalOrder()));
            case "city" -> Comparator.comparing(Property::city, String.CASE_INSENSITIVE_ORDER);
            case "updatedAt" -> Comparator.comparing(Property::updatedAt);
            default -> Comparator.comparing(Property::createdAt);
        };
    }

    private String requireSanitizedText(String value, int maxLength, String errorMessage) {
        String cleaned = TextSanitizer.sanitize(value, maxLength);
        if (cleaned.isBlank()) {
            throw new BadRequestException(errorMessage);
        }
        return cleaned;
    }

    private String sanitizeOptional(String value, int maxLength) {
        if (value == null) {
            return null;
        }
        String cleaned = TextSanitizer.sanitize(value, maxLength);
        return cleaned.isBlank() ? null : cleaned;
    }

    private String normalizeKey(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }

    private List<String> sanitizeAmenities(List<String> amenities) {
        if (amenities == null || amenities.isEmpty()) {
            return List.of();
        }
        Set<String> unique = new LinkedHashSet<>();
        for (String item : amenities) {
            String cleaned = TextSanitizer.sanitize(item, 60);
            if (!cleaned.isBlank()) {
                unique.add(cleaned);
            }
        }
        return List.copyOf(unique);
    }

    private String validateOptionalHttpUrl(String value, String fieldLabel) {
        if (value == null) {
            return null;
        }
        String cleaned = TextSanitizer.sanitize(value, 501);
        if (cleaned.isBlank()) {
            return null;
        }
        if (cleaned.length() > 500) {
            throw new BadRequestException(fieldLabel + " must not exceed 500 characters.");
        }
        try {
            URI uri = new URI(cleaned);
            String scheme = uri.getScheme();
            if (scheme == null
                    || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null
                    || uri.getHost().isBlank()) {
                throw new BadRequestException(fieldLabel + " must be a valid http or https URL.");
            }
            return cleaned;
        } catch (URISyntaxException ex) {
            throw new BadRequestException(fieldLabel + " must be a valid http or https URL.");
        }
    }

    private List<PropertyImageMetadata> sanitizeImages(List<PropertyImageMetadata> images) {
        if (images == null || images.isEmpty()) {
            return List.of();
        }
        return images.stream()
                .map(img -> new PropertyImageMetadata(
                        sanitizeOptional(img.id(), 80) != null
                                ? sanitizeOptional(img.id(), 80)
                                : "img-" + UUID.randomUUID(),
                        TextSanitizer.sanitize(img.fileName(), 200),
                        TextSanitizer.sanitize(img.mimeType(), 100),
                        validateOptionalHttpUrl(img.url(), "Property image metadata URL"),
                        TextSanitizer.sanitize(img.caption(), 200),
                        img.primary()
                ))
                .toList();
    }
}
