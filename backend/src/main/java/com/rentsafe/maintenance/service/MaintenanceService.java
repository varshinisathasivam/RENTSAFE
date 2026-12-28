package com.rentsafe.maintenance.service;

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
import com.rentsafe.maintenance.dto.AddMaintenanceCommentRequest;
import com.rentsafe.maintenance.dto.CreateMaintenanceRequest;
import com.rentsafe.maintenance.dto.MaintenanceDto;
import com.rentsafe.maintenance.dto.UpdateMaintenanceStatusRequest;
import com.rentsafe.maintenance.model.MaintenanceComment;
import com.rentsafe.maintenance.model.MaintenancePriority;
import com.rentsafe.maintenance.model.MaintenanceRequest;
import com.rentsafe.maintenance.model.MaintenanceStatus;
import com.rentsafe.maintenance.repository.MaintenanceRepository;
import com.rentsafe.notification.model.NotificationType;
import com.rentsafe.notification.service.NotificationService;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.repository.PropertyRepository;
import com.rentsafe.rental.model.RentalStatus;
import com.rentsafe.rental.repository.RentalRepository;
import com.rentsafe.rental.service.RentalService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
public class MaintenanceService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_IMAGE_URL_LENGTH = 500;

    private final MaintenanceRepository maintenanceRepository;
    private final PropertyRepository propertyRepository;
    private final RentalRepository rentalRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public MaintenanceService(
            MaintenanceRepository maintenanceRepository,
            PropertyRepository propertyRepository,
            RentalRepository rentalRepository,
            UserRepository userRepository) {
        this(maintenanceRepository, propertyRepository, rentalRepository, userRepository, null, null);
    }

    @Autowired
    public MaintenanceService(
            MaintenanceRepository maintenanceRepository,
            PropertyRepository propertyRepository,
            RentalRepository rentalRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            AuditLogService auditLogService) {
        this.maintenanceRepository = maintenanceRepository;
        this.propertyRepository = propertyRepository;
        this.rentalRepository = rentalRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    public MaintenanceDto create(CreateMaintenanceRequest request, AuthenticatedUser actor) {
        Property property = requireProperty(request.propertyId());
        requireCanCreateForProperty(property, actor);

        User requester = requireUser(actor.id(), "Authenticated user not found.");
        String roomName = requireSanitizedText(request.roomName(), 80, "Room name is required.");
        String title = requireSanitizedText(request.title(), 150, "Issue title is required.");
        String description = requireSanitizedText(request.description(), 2000, "Issue description is required.");
        String imageUrl = validateImageUrl(request.imageUrl());

        String assignedManagerId = property.managerId();
        String assignedManagerName = resolveManagerNameIfPresent(assignedManagerId);

        Instant now = Instant.now();
        MaintenanceRequest record = new MaintenanceRequest(
                "maint-" + UUID.randomUUID(),
                property.id(),
                property.name(),
                property.ownerId(),
                roomName,
                title,
                description,
                request.priority(),
                MaintenanceStatus.PENDING,
                imageUrl,
                requester.id(),
                requester.name(),
                assignedManagerId,
                assignedManagerName,
                List.of(),
                now,
                now
        );

        MaintenanceRequest saved = maintenanceRepository.save(record);
        recordAudit(requester.id(), requester.name(), actor.role(),
                "Created maintenance request \"" + saved.title() + "\"", saved.id());
        notifyOtherParticipants(saved, actor, "New Maintenance Request",
                saved.title() + " at " + saved.propertyName() + " (" + saved.roomName() + ")");
        return MaintenanceDto.from(saved);
    }

    public MaintenanceDto getById(String id, AuthenticatedUser actor) {
        MaintenanceRequest request = requireRequest(id);
        requireCanView(request, actor);
        return MaintenanceDto.from(request);
    }

    public PagedResponse<MaintenanceDto> list(
            MaintenanceStatus statusFilter,
            MaintenancePriority priorityFilter,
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

        Comparator<MaintenanceRequest> comparator = buildComparator(safeSortBy);
        if ("desc".equals(safeSortDir)) {
            comparator = comparator.reversed();
        }

        List<MaintenanceRequest> filtered = maintenanceRepository.findAll().stream()
                .filter(r -> canView(r, actor))
                .filter(r -> statusFilter == null || r.status() == statusFilter)
                .filter(r -> priorityFilter == null || r.priority() == priorityFilter)
                .filter(r -> propertyId == null || propertyId.isBlank() || r.propertyId().equals(propertyId.trim()))
                .filter(r -> query.isEmpty() || matchesSearch(r, query))
                .sorted(comparator)
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());

        List<MaintenanceDto> items = filtered.subList(fromIndex, toIndex).stream()
                .map(MaintenanceDto::from)
                .toList();

        return new PagedResponse<>(items, safePage, safeSize, totalElements, totalPages, safeSortBy, safeSortDir);
    }

    public MaintenanceDto updateStatus(String id, UpdateMaintenanceStatusRequest request, AuthenticatedUser actor) {
        if (actor.role() == UserRole.TENANT) {
            throw new ForbiddenException("Tenants cannot update maintenance request status.");
        }

        MaintenanceRequest existing = requireRequest(id);
        requireCanManage(existing, actor);

        if (existing.status().isTerminal()) {
            throw new ConflictException("Completed or rejected maintenance requests cannot be modified.");
        }
        if (!existing.status().canTransitionTo(request.status())) {
            throw new ConflictException(
                    "Invalid status transition from " + existing.status().getValue()
                            + " to " + request.status().getValue() + ".");
        }

        String nextManagerId = existing.assignedManagerId();
        String nextManagerName = existing.assignedManagerName();

        if (request.assignedManagerId() != null && !request.assignedManagerId().isBlank()) {
            String candidateId = TextSanitizer.sanitize(request.assignedManagerId(), 80);
            Property property = requireProperty(existing.propertyId());
            User manager = requireUser(candidateId, "Assigned manager not found.");
            if (manager.role() != UserRole.MANAGER) {
                throw new BadRequestException("Assigned user must have the manager role.");
            }
            if (property.managerId() == null || !candidateId.equals(property.managerId())) {
                throw new BadRequestException("Selected manager is not assigned to this property.");
            }
            nextManagerId = manager.id();
            nextManagerName = manager.name();
        }

        if (request.status() == existing.status()
                && Objects.equals(nextManagerId, existing.assignedManagerId())) {
            return MaintenanceDto.from(existing);
        }

        MaintenanceRequest updated = new MaintenanceRequest(
                existing.id(),
                existing.propertyId(),
                existing.propertyName(),
                existing.ownerId(),
                existing.roomName(),
                existing.title(),
                existing.description(),
                existing.priority(),
                request.status(),
                existing.imageUrl(),
                existing.requestedById(),
                existing.requestedByName(),
                nextManagerId,
                nextManagerName,
                existing.comments(),
                existing.createdAt(),
                Instant.now()
        );

        MaintenanceRequest saved = maintenanceRepository.save(updated);
        String actorName = userRepository.findById(actor.id()).map(User::name).orElse(actor.email());
        recordAudit(actor.id(), actorName, actor.role(),
                "Updated maintenance \"" + saved.title() + "\" to " + saved.status().getValue(), saved.id());
        notifyOtherParticipants(saved, actor, "Maintenance Status Updated",
                "\"" + saved.title() + "\" is now marked " + saved.status().getValue() + ".");
        return MaintenanceDto.from(saved);
    }

    public MaintenanceDto addComment(String id, AddMaintenanceCommentRequest request, AuthenticatedUser actor) {
        MaintenanceRequest existing = requireRequest(id);
        requireCanView(existing, actor);

        User author = requireUser(actor.id(), "Authenticated user not found.");
        String text = requireSanitizedText(request.text(), 1000, "Comment text is required.");
        Instant now = Instant.now();

        MaintenanceComment comment = new MaintenanceComment(
                "mc-" + UUID.randomUUID(),
                author.id(),
                author.name(),
                author.role(),
                text,
                now
        );

        List<MaintenanceComment> nextComments = new ArrayList<>(existing.comments());
        nextComments.add(comment);

        // Adding comments must never reopen or mutate the request status.
        MaintenanceRequest updated = new MaintenanceRequest(
                existing.id(),
                existing.propertyId(),
                existing.propertyName(),
                existing.ownerId(),
                existing.roomName(),
                existing.title(),
                existing.description(),
                existing.priority(),
                existing.status(),
                existing.imageUrl(),
                existing.requestedById(),
                existing.requestedByName(),
                existing.assignedManagerId(),
                existing.assignedManagerName(),
                List.copyOf(nextComments),
                existing.createdAt(),
                now
        );

        MaintenanceRequest saved = maintenanceRepository.save(updated);
        recordAudit(author.id(), author.name(), actor.role(),
                "Commented on maintenance \"" + saved.title() + "\"", saved.id());
        notifyOtherParticipants(saved, actor, "New Maintenance Comment",
                author.name() + " commented on \"" + saved.title() + "\".");
        return MaintenanceDto.from(saved);
    }

    private void notifyOtherParticipants(
            MaintenanceRequest request,
            AuthenticatedUser actor,
            String title,
            String message) {
        if (notificationService == null) {
            return;
        }
        Set<String> recipients = new LinkedHashSet<>();
        addIfPresent(recipients, request.requestedById());
        addIfPresent(recipients, request.ownerId());
        addIfPresent(recipients, resolveCurrentManagerId(request));
        recipients.remove(actor.id());
        recipients.forEach(userId -> notifyUser(userId, title, message, request.id()));
    }

    private void addIfPresent(Set<String> recipients, String userId) {
        if (userId != null && !userId.isBlank()) {
            recipients.add(userId);
        }
    }

    private String resolveCurrentManagerId(MaintenanceRequest request) {
        return propertyRepository.findById(request.propertyId())
                .map(Property::managerId)
                .orElse(null);
    }

    private void notifyUser(String userId, String title, String message, String entityId) {
        if (notificationService != null && userId != null) {
            notificationService.push(userId, NotificationType.MAINTENANCE, title, message, "/maintenance", entityId);
        }
    }

    private void recordAudit(String actorId, String actorName, UserRole actorRole, String action, String entityId) {
        if (auditLogService != null) {
            auditLogService.record(actorId, actorName, actorRole, action, AuditEntityType.MAINTENANCE, entityId);
        }
    }

    private void requireCanCreateForProperty(Property property, AuthenticatedUser actor) {
        switch (actor.role()) {
            case ADMIN -> {
                return;
            }
            case OWNER -> {
                if (actor.id().equals(property.ownerId())) {
                    return;
                }
            }
            case MANAGER -> {
                if (property.managerId() != null && actor.id().equals(property.managerId())) {
                    return;
                }
            }
            case TENANT -> {
                LocalDate today = LocalDate.now();
                boolean hasEligibleRental = rentalRepository.findAll().stream()
                        .filter(r -> r.propertyId().equals(property.id()) && r.tenantId().equals(actor.id()))
                        .anyMatch(r -> {
                            RentalStatus effective = RentalService.resolveStatus(r.status(), r.endDate(), today);
                            return (effective == RentalStatus.ACTIVE || effective == RentalStatus.ENDING_SOON)
                                    && r.endDate() != null
                                    && !r.endDate().isBefore(today);
                        });
                if (hasEligibleRental) {
                    return;
                }
                throw new ForbiddenException("Tenants can only submit maintenance requests for properties with an active rental.");
            }
        }
        throw new ForbiddenException("You do not have permission to submit a maintenance request for this property.");
    }

    private void requireCanManage(MaintenanceRequest request, AuthenticatedUser actor) {
        boolean allowed = switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(request.ownerId());
            case MANAGER -> isCurrentPropertyManager(request, actor);
            case TENANT -> false;
        };
        if (!allowed) {
            throw new ForbiddenException("You do not have permission to update this maintenance request.");
        }
    }

    private void requireCanView(MaintenanceRequest request, AuthenticatedUser actor) {
        if (!canView(request, actor)) {
            throw new ForbiddenException("You do not have permission to access this maintenance request.");
        }
    }

    private boolean canView(MaintenanceRequest request, AuthenticatedUser actor) {
        return switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(request.ownerId());
            // Managers can ONLY access requests for properties currently assigned to them.
            case MANAGER -> isCurrentPropertyManager(request, actor);
            case TENANT -> actor.id().equals(request.requestedById());
        };
    }

    private boolean isCurrentPropertyManager(MaintenanceRequest request, AuthenticatedUser actor) {
        return propertyRepository.findById(request.propertyId())
                .map(Property::managerId)
                .filter(managerId -> managerId != null && actor.id().equals(managerId))
                .isPresent();
    }

    private String validateImageUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.isBlank()) {
            return null;
        }
        String cleaned = rawUrl.replaceAll("[\\u0000-\\u001F\\u007F]", "").trim();
        if (cleaned.isEmpty()) {
            return null;
        }
        if (cleaned.length() > MAX_IMAGE_URL_LENGTH) {
            throw new BadRequestException("Image URL must be 500 characters or fewer.");
        }
        try {
            URI uri = new URI(cleaned);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
                throw new BadRequestException("Image URL must use http or https scheme. Binary/Base64 uploads are not supported here.");
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                throw new BadRequestException("Image URL must include a valid host.");
            }
            return cleaned;
        } catch (URISyntaxException ex) {
            throw new BadRequestException("Image URL is malformed.");
        }
    }

    private String resolveManagerNameIfPresent(String managerId) {
        if (managerId == null || managerId.isBlank()) {
            return null;
        }
        return userRepository.findById(managerId).map(User::name).orElse(null);
    }

    private Property requireProperty(String propertyId) {
        return propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found."));
    }

    private MaintenanceRequest requireRequest(String id) {
        return maintenanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Maintenance request not found."));
    }

    private User requireUser(String userId, String message) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(message));
    }

    private boolean matchesSearch(MaintenanceRequest request, String query) {
        return containsIgnoreCase(request.title(), query)
                || containsIgnoreCase(request.propertyName(), query)
                || containsIgnoreCase(request.roomName(), query);
    }

    private boolean containsIgnoreCase(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String normalizeSortBy(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "updatedAt";
        }
        return switch (sortBy.trim()) {
            case "createdAt", "updatedAt", "title", "priority", "status", "propertyName", "roomName" ->
                    sortBy.trim();
            default -> throw new BadRequestException("Unsupported sort field: " + sortBy);
        };
    }

    private Comparator<MaintenanceRequest> buildComparator(String sortBy) {
        return switch (sortBy) {
            case "createdAt" -> Comparator.comparing(MaintenanceRequest::createdAt);
            case "title" -> Comparator.comparing(MaintenanceRequest::title, String.CASE_INSENSITIVE_ORDER);
            case "priority" -> Comparator.comparingInt(r -> r.priority().ordinal());
            case "status" -> Comparator.comparingInt(r -> r.status().ordinal());
            case "propertyName" -> Comparator.comparing(MaintenanceRequest::propertyName, String.CASE_INSENSITIVE_ORDER);
            case "roomName" -> Comparator.comparing(MaintenanceRequest::roomName, String.CASE_INSENSITIVE_ORDER);
            default -> Comparator.comparing(MaintenanceRequest::updatedAt);
        };
    }

    private String requireSanitizedText(String value, int maxLength, String errorMessage) {
        String cleaned = TextSanitizer.sanitize(value, maxLength);
        if (cleaned.isBlank()) {
            throw new BadRequestException(errorMessage);
        }
        return cleaned;
    }
}
