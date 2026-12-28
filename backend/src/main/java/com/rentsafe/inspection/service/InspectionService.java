package com.rentsafe.inspection.service;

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
import com.rentsafe.inspection.dto.AddChecklistItemRequest;
import com.rentsafe.inspection.dto.CreateInspectionRequest;
import com.rentsafe.inspection.dto.InspectionDto;
import com.rentsafe.inspection.dto.InspectionSummaryDto;
import com.rentsafe.inspection.dto.SubmitAcknowledgementRequest;
import com.rentsafe.inspection.dto.UpdateChecklistItemRequest;
import com.rentsafe.inspection.dto.UpdateInspectionRequest;
import com.rentsafe.inspection.model.AcknowledgementRecord;
import com.rentsafe.inspection.model.AcknowledgementStatus;
import com.rentsafe.inspection.model.ChecklistItem;
import com.rentsafe.inspection.model.Inspection;
import com.rentsafe.inspection.model.InspectionRoom;
import com.rentsafe.inspection.model.InspectionStatus;
import com.rentsafe.inspection.model.InspectionType;
import com.rentsafe.inspection.repository.InspectionRepository;
import com.rentsafe.notification.model.NotificationType;
import com.rentsafe.notification.service.NotificationService;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.repository.PropertyRepository;
import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalAgreement;
import com.rentsafe.rental.repository.RentalAgreementRepository;
import com.rentsafe.rental.repository.RentalRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Move-In / Move-Out Inspection and Demo Acknowledgement service.
 * <p>
 * SECURITY & LEGAL NOTICE: Acknowledgements stored here are demo records
 * ({@code isDemoRecord = true}) and are NOT legally verified electronic signatures.
 */
@Service
public class InspectionService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final InspectionRepository inspectionRepository;
    private final PropertyRepository propertyRepository;
    private final RentalRepository rentalRepository;
    private final RentalAgreementRepository agreementRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public InspectionService(
            InspectionRepository inspectionRepository,
            PropertyRepository propertyRepository,
            RentalRepository rentalRepository,
            RentalAgreementRepository agreementRepository,
            UserRepository userRepository) {
        this(inspectionRepository, propertyRepository, rentalRepository, agreementRepository, userRepository, null, null);
    }

    @Autowired
    public InspectionService(
            InspectionRepository inspectionRepository,
            PropertyRepository propertyRepository,
            RentalRepository rentalRepository,
            RentalAgreementRepository agreementRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            AuditLogService auditLogService) {
        this.inspectionRepository = inspectionRepository;
        this.propertyRepository = propertyRepository;
        this.rentalRepository = rentalRepository;
        this.agreementRepository = agreementRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    public InspectionDto create(CreateInspectionRequest request, AuthenticatedUser actor) {
        if (actor.role() == UserRole.TENANT) {
            throw new ForbiddenException("Tenants cannot create inspections.");
        }

        Property property = requireProperty(request.propertyId());
        requireCanManageProperty(property, actor);

        Rental rental = rentalRepository.findById(request.rentalId())
                .orElseThrow(() -> new ResourceNotFoundException("Rental not found."));
        if (!rental.propertyId().equals(property.id())) {
            throw new BadRequestException("Selected rental does not belong to the specified property.");
        }

        String agreementId = null;
        String agreementTitle = null;
        if (request.agreementId() != null && !request.agreementId().isBlank()) {
            RentalAgreement agreement = agreementRepository.findById(request.agreementId().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Agreement not found."));
            if (!agreement.propertyId().equals(property.id())
                    || !agreement.tenantId().equals(rental.tenantId())) {
                throw new BadRequestException("Selected agreement does not match the rental's property and tenant.");
            }
            agreementId = agreement.id();
            agreementTitle = agreement.title();
        }

        InspectionStatus initialStatus = request.status() != null ? request.status() : InspectionStatus.DRAFT;
        if (initialStatus == InspectionStatus.ACKNOWLEDGED || initialStatus == InspectionStatus.CHANGES_REQUESTED) {
            throw new BadRequestException("New inspections cannot start in Acknowledged or Changes Requested status.");
        }

        User inspector = requireUser(actor.id(), "Authenticated user not found.");
        Instant now = Instant.now();
        Instant submittedDate = initialStatus == InspectionStatus.SUBMITTED ? now : null;

        Inspection inspection = new Inspection(
                "insp-" + UUID.randomUUID(),
                requireSanitizedText(request.title(), 150, "Inspection title is required."),
                request.type(),
                property.id(),
                property.name(),
                rental.id(),
                rental.tenantId(),
                property.ownerId(),
                agreementId,
                agreementTitle,
                rental.unitNumber(),
                inspector.id(),
                inspector.name(),
                request.scheduledDate(),
                submittedDate,
                initialStatus,
                TextSanitizer.sanitize(request.overallNotes(), 2000),
                sanitizeRooms(request.rooms()),
                AcknowledgementRecord.pending(),
                AcknowledgementRecord.pending(),
                now,
                now
        );

        Inspection saved = inspectionRepository.save(inspection);
        recordAudit(inspector.id(), inspector.name(), actor.role(),
                "Created " + saved.type().getValue() + " inspection \"" + saved.title() + "\"", saved.id());

        if (saved.status() == InspectionStatus.SUBMITTED) {
            notifyOtherParticipants(saved, actor, NotificationType.ACKNOWLEDGEMENT,
                    "Inspection Ready for Acknowledgement",
                    saved.title() + " was submitted and awaits review.", "/acknowledgements");
        } else {
            notifyOtherParticipants(saved, actor, NotificationType.INSPECTION,
                    saved.type().getValue() + " Inspection Scheduled",
                    saved.title() + " scheduled for " + saved.scheduledDate() + ".", "/inspections");
        }

        return InspectionDto.from(saved);
    }

    public InspectionDto getById(String id, AuthenticatedUser actor) {
        Inspection inspection = requireInspection(id);
        requireCanView(inspection, actor);
        return InspectionDto.from(inspection);
    }

    public PagedResponse<InspectionDto> list(
            InspectionType typeFilter,
            InspectionStatus statusFilter,
            String propertyId,
            String rentalId,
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

        Comparator<Inspection> comparator = buildComparator(safeSortBy);
        if ("desc".equals(safeSortDir)) {
            comparator = comparator.reversed();
        }

        List<Inspection> filtered = inspectionRepository.findAll().stream()
                .filter(i -> canView(i, actor))
                .filter(i -> typeFilter == null || i.type() == typeFilter)
                .filter(i -> statusFilter == null || i.status() == statusFilter)
                .filter(i -> propertyId == null || propertyId.isBlank() || i.propertyId().equals(propertyId.trim()))
                .filter(i -> rentalId == null || rentalId.isBlank() || i.rentalId().equals(rentalId.trim()))
                .filter(i -> query.isEmpty() || matchesSearch(i, query))
                .sorted(comparator)
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());

        List<InspectionDto> items = filtered.subList(fromIndex, toIndex).stream()
                .map(InspectionDto::from)
                .toList();

        return new PagedResponse<>(items, safePage, safeSize, totalElements, totalPages, safeSortBy, safeSortDir);
    }

    public InspectionSummaryDto summary(AuthenticatedUser actor) {
        List<Inspection> visible = inspectionRepository.findAll().stream()
                .filter(i -> canView(i, actor))
                .toList();

        long total = visible.size();
        long moveIn = visible.stream().filter(i -> i.type() == InspectionType.MOVE_IN).count();
        long moveOut = visible.stream().filter(i -> i.type() == InspectionType.MOVE_OUT).count();
        long confirmed = visible.stream().filter(i -> i.status() == InspectionStatus.ACKNOWLEDGED).count();
        long disputed = visible.stream().filter(i -> i.status() == InspectionStatus.CHANGES_REQUESTED).count();
        long pending = total - confirmed - disputed;

        return new InspectionSummaryDto(total, moveIn, moveOut, confirmed, pending, disputed);
    }

    public InspectionDto update(String id, UpdateInspectionRequest request, AuthenticatedUser actor) {
        Inspection existing = requireInspection(id);
        requireCanManageInspection(existing, actor);
        requireEditable(existing);

        if (request.status() == InspectionStatus.ACKNOWLEDGED || request.status() == InspectionStatus.CHANGES_REQUESTED) {
            throw new BadRequestException("Use the acknowledgement endpoint to accept or request changes.");
        }

        InspectionStatus nextStatus = request.status() != null ? request.status() : existing.status();

        // Disallow reverting Submitted inspections back to Draft or In Progress
        if (existing.status() == InspectionStatus.SUBMITTED
                && (nextStatus == InspectionStatus.DRAFT || nextStatus == InspectionStatus.IN_PROGRESS)) {
            throw new ConflictException("Submitted inspections cannot be reverted to Draft or In Progress.");
        }

        String nextTitle = request.title() != null
                ? requireSanitizedText(request.title(), 150, "Inspection title cannot be blank.")
                : existing.title();
        java.time.LocalDate nextScheduledDate = request.scheduledDate() != null
                ? request.scheduledDate()
                : existing.scheduledDate();
        String nextOverallNotes = request.overallNotes() != null
                ? TextSanitizer.sanitize(request.overallNotes(), 2000)
                : existing.overallNotes();
        List<InspectionRoom> nextRooms = request.rooms() != null
                ? sanitizeRooms(request.rooms())
                : existing.rooms();

        boolean contentChanged = !Objects.equals(nextTitle, existing.title())
                || !Objects.equals(nextScheduledDate, existing.scheduledDate())
                || !Objects.equals(nextOverallNotes, existing.overallNotes())
                || !Objects.equals(nextRooms, existing.rooms());

        Instant now = Instant.now();
        Instant submittedDate = (nextStatus == InspectionStatus.SUBMITTED && existing.submittedDate() == null)
                ? now
                : existing.submittedDate();

        // Reset both acknowledgements when resubmitting or editing review-relevant content on a Submitted/Changes Requested inspection
        boolean shouldResetAcks = (existing.status() == InspectionStatus.CHANGES_REQUESTED && nextStatus == InspectionStatus.SUBMITTED)
                || ((existing.status() == InspectionStatus.SUBMITTED || existing.status() == InspectionStatus.CHANGES_REQUESTED)
                        && contentChanged);

        AcknowledgementRecord nextTenantAck = shouldResetAcks ? AcknowledgementRecord.pending() : existing.tenantAck();
        AcknowledgementRecord nextOwnerAck = shouldResetAcks ? AcknowledgementRecord.pending() : existing.ownerAck();

        Inspection updated = new Inspection(
                existing.id(),
                nextTitle,
                existing.type(),
                existing.propertyId(),
                existing.propertyName(),
                existing.rentalId(),
                existing.tenantId(),
                existing.ownerId(),
                existing.agreementId(),
                existing.agreementTitle(),
                existing.unitNumber(),
                existing.inspectorId(),
                existing.inspectorName(),
                nextScheduledDate,
                submittedDate,
                nextStatus,
                nextOverallNotes,
                nextRooms,
                nextTenantAck,
                nextOwnerAck,
                existing.createdAt(),
                now
        );

        Inspection saved = inspectionRepository.save(updated);
        String actorName = resolveActorName(actor);
        recordAudit(actor.id(), actorName, actor.role(),
                "Updated inspection \"" + saved.title() + "\" (" + saved.status().getValue() + ")", saved.id());

        if ((nextStatus == InspectionStatus.SUBMITTED && existing.status() != InspectionStatus.SUBMITTED)
                || (existing.status() == InspectionStatus.SUBMITTED && contentChanged)) {
            notifyOtherParticipants(saved, actor, NotificationType.ACKNOWLEDGEMENT,
                    "Inspection Submitted for Review",
                    "\"" + saved.title() + "\" is ready for tenant and owner acknowledgement.", "/acknowledgements");
        }

        return InspectionDto.from(saved);
    }

    public InspectionDto addChecklistItem(
            String inspectionId,
            String roomId,
            AddChecklistItemRequest request,
            AuthenticatedUser actor) {

        Inspection existing = requireInspection(inspectionId);
        requireCanManageInspection(existing, actor);
        requireEditable(existing);

        String label = requireSanitizedText(request.label(), 150, "Checklist item label is required.");
        ChecklistItem newItem = new ChecklistItem(
                "item-" + UUID.randomUUID(),
                label,
                request.condition(),
                TextSanitizer.sanitize(request.notes(), 500),
                Boolean.TRUE.equals(request.completed())
        );

        boolean roomFound = false;
        List<InspectionRoom> nextRooms = new ArrayList<>();
        for (InspectionRoom room : existing.rooms()) {
            if (room.id().equals(roomId)) {
                roomFound = true;
                List<ChecklistItem> nextItems = new ArrayList<>(room.items());
                nextItems.add(newItem);
                nextRooms.add(new InspectionRoom(
                        room.id(), room.category(), room.name(), room.condition(), room.notes(), List.copyOf(nextItems)));
            } else {
                nextRooms.add(room);
            }
        }
        if (!roomFound) {
            throw new ResourceNotFoundException("Inspection room not found.");
        }

        Inspection updated = copyWithRooms(existing, List.copyOf(nextRooms));
        Inspection saved = inspectionRepository.save(updated);
        recordAudit(actor.id(), resolveActorName(actor), actor.role(),
                "Added checklist item \"" + label + "\" to inspection \"" + saved.title() + "\"", saved.id());
        return InspectionDto.from(saved);
    }

    public InspectionDto updateChecklistItem(
            String inspectionId,
            String roomId,
            String itemId,
            UpdateChecklistItemRequest request,
            AuthenticatedUser actor) {

        Inspection existing = requireInspection(inspectionId);
        requireCanManageInspection(existing, actor);
        requireEditable(existing);

        boolean roomFound = false;
        boolean itemFound = false;
        List<InspectionRoom> nextRooms = new ArrayList<>();
        for (InspectionRoom room : existing.rooms()) {
            if (room.id().equals(roomId)) {
                roomFound = true;
                List<ChecklistItem> nextItems = new ArrayList<>();
                for (ChecklistItem item : room.items()) {
                    if (item.id().equals(itemId)) {
                        itemFound = true;
                        nextItems.add(new ChecklistItem(
                                item.id(),
                                request.label() != null ? requireSanitizedText(request.label(), 150, "Label cannot be blank.") : item.label(),
                                request.condition() != null ? request.condition() : item.condition(),
                                request.notes() != null ? TextSanitizer.sanitize(request.notes(), 500) : item.notes(),
                                request.completed() != null ? request.completed() : item.completed()
                        ));
                    } else {
                        nextItems.add(item);
                    }
                }
                nextRooms.add(new InspectionRoom(
                        room.id(), room.category(), room.name(), room.condition(), room.notes(), List.copyOf(nextItems)));
            } else {
                nextRooms.add(room);
            }
        }

        if (!roomFound) {
            throw new ResourceNotFoundException("Inspection room not found.");
        }
        if (!itemFound) {
            throw new ResourceNotFoundException("Checklist item not found.");
        }

        Inspection saved = inspectionRepository.save(copyWithRooms(existing, List.copyOf(nextRooms)));
        recordAudit(actor.id(), resolveActorName(actor), actor.role(),
                "Updated checklist item in inspection \"" + saved.title() + "\"", saved.id());
        return InspectionDto.from(saved);
    }

    public InspectionDto submitAcknowledgement(
            String inspectionId,
            SubmitAcknowledgementRequest request,
            AuthenticatedUser actor) {

        // Strictly block managers and admins from impersonating either acknowledging party.
        if (actor.role() != UserRole.TENANT && actor.role() != UserRole.OWNER) {
            throw new ForbiddenException("Only the assigned Tenant or Owner can submit an inspection acknowledgement.");
        }
        if (request.decision() == AcknowledgementStatus.PENDING) {
            throw new BadRequestException("Decision must be Accepted or Changes Requested.");
        }

        Inspection existing = requireInspection(inspectionId);
        if (existing.status() == InspectionStatus.ACKNOWLEDGED) {
            throw new ConflictException("Inspection is already acknowledged and locked.");
        }
        if (existing.status() != InspectionStatus.SUBMITTED
                && existing.status() != InspectionStatus.CHANGES_REQUESTED) {
            throw new ConflictException("Only Submitted or Changes Requested inspections can be acknowledged.");
        }

        if (actor.role() == UserRole.TENANT && !actor.id().equals(existing.tenantId())) {
            throw new ForbiddenException("You can only acknowledge inspections for your own rental.");
        }
        if (actor.role() == UserRole.OWNER && !actor.id().equals(existing.ownerId())) {
            throw new ForbiddenException("You can only acknowledge inspections for your own property.");
        }

        String comment = TextSanitizer.sanitize(request.comment(), 1000);
        if (request.decision() == AcknowledgementStatus.CHANGES_REQUESTED && comment.isBlank()) {
            throw new BadRequestException("A comment is required when requesting changes.");
        }

        User ackUser = requireUser(actor.id(), "Authenticated user not found.");
        Instant now = Instant.now();
        AcknowledgementRecord record = AcknowledgementRecord.demo(
                request.decision(),
                ackUser.id(),
                ackUser.name(),
                actor.role(),
                comment,
                now
        );

        AcknowledgementRecord nextTenantAck = actor.role() == UserRole.TENANT ? record : existing.tenantAck();
        AcknowledgementRecord nextOwnerAck = actor.role() == UserRole.OWNER ? record : existing.ownerAck();

        InspectionStatus nextStatus = existing.status();
        if (nextTenantAck.status() == AcknowledgementStatus.CHANGES_REQUESTED
                || nextOwnerAck.status() == AcknowledgementStatus.CHANGES_REQUESTED) {
            nextStatus = InspectionStatus.CHANGES_REQUESTED;
        } else if (nextTenantAck.status() == AcknowledgementStatus.ACCEPTED
                && nextOwnerAck.status() == AcknowledgementStatus.ACCEPTED) {
            nextStatus = InspectionStatus.ACKNOWLEDGED;
        }

        Inspection updated = new Inspection(
                existing.id(), existing.title(), existing.type(),
                existing.propertyId(), existing.propertyName(), existing.rentalId(),
                existing.tenantId(), existing.ownerId(), existing.agreementId(), existing.agreementTitle(),
                existing.unitNumber(), existing.inspectorId(), existing.inspectorName(),
                existing.scheduledDate(), existing.submittedDate(), nextStatus,
                existing.overallNotes(), existing.rooms(), nextTenantAck, nextOwnerAck,
                existing.createdAt(), now
        );

        Inspection saved = inspectionRepository.save(updated);
        recordAudit(ackUser.id(), ackUser.name(), actor.role(),
                "Submitted demo acknowledgement (" + request.decision().getValue() + ") on \"" + saved.title() + "\"",
                saved.id());
        notifyOtherParticipants(saved, actor, NotificationType.ACKNOWLEDGEMENT,
                "Inspection " + request.decision().getValue(),
                ackUser.name() + " (" + actor.role().getValue() + ") marked \"" + saved.title()
                        + "\" as " + request.decision().getValue() + ".",
                "/acknowledgements");

        return InspectionDto.from(saved);
    }

    private Inspection copyWithRooms(Inspection existing, List<InspectionRoom> rooms) {
        boolean resetAcks = existing.status() == InspectionStatus.SUBMITTED
                || existing.status() == InspectionStatus.CHANGES_REQUESTED;
        return new Inspection(
                existing.id(), existing.title(), existing.type(),
                existing.propertyId(), existing.propertyName(), existing.rentalId(),
                existing.tenantId(), existing.ownerId(), existing.agreementId(), existing.agreementTitle(),
                existing.unitNumber(), existing.inspectorId(), existing.inspectorName(),
                existing.scheduledDate(), existing.submittedDate(), existing.status(),
                existing.overallNotes(), rooms,
                resetAcks ? AcknowledgementRecord.pending() : existing.tenantAck(),
                resetAcks ? AcknowledgementRecord.pending() : existing.ownerAck(),
                existing.createdAt(), Instant.now()
        );
    }

    private void requireEditable(Inspection inspection) {
        if (inspection.status() == InspectionStatus.ACKNOWLEDGED) {
            throw new ConflictException("Acknowledged inspections are locked and cannot be edited.");
        }
    }

    private void requireCanManageProperty(Property property, AuthenticatedUser actor) {
        boolean allowed = switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(property.ownerId());
            case MANAGER -> property.managerId() != null && actor.id().equals(property.managerId());
            case TENANT -> false;
        };
        if (!allowed) {
            throw new ForbiddenException("You do not have permission to manage inspections for this property.");
        }
    }

    private void requireCanManageInspection(Inspection inspection, AuthenticatedUser actor) {
        boolean allowed = switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(inspection.ownerId());
            case MANAGER -> isCurrentPropertyManager(inspection.propertyId(), actor);
            case TENANT -> false;
        };
        if (!allowed) {
            throw new ForbiddenException("You do not have permission to modify this inspection.");
        }
    }

    private void requireCanView(Inspection inspection, AuthenticatedUser actor) {
        if (!canView(inspection, actor)) {
            throw new ForbiddenException("You do not have permission to access this inspection.");
        }
    }

    private boolean canView(Inspection inspection, AuthenticatedUser actor) {
        return switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(inspection.ownerId());
            case MANAGER -> isCurrentPropertyManager(inspection.propertyId(), actor);
            case TENANT -> actor.id().equals(inspection.tenantId());
        };
    }

    private boolean isCurrentPropertyManager(String propertyId, AuthenticatedUser actor) {
        return propertyRepository.findById(propertyId)
                .map(Property::managerId)
                .filter(managerId -> managerId != null && actor.id().equals(managerId))
                .isPresent();
    }

    private void notifyOtherParticipants(
            Inspection inspection,
            AuthenticatedUser actor,
            NotificationType type,
            String title,
            String message,
            String link) {
        if (notificationService == null) {
            return;
        }
        Set<String> recipients = new LinkedHashSet<>();
        addIfPresent(recipients, inspection.tenantId());
        addIfPresent(recipients, inspection.ownerId());
        String currentManagerId = propertyRepository.findById(inspection.propertyId())
                .map(Property::managerId)
                .orElse(null);
        addIfPresent(recipients, currentManagerId);
        recipients.remove(actor.id());
        recipients.forEach(userId -> notificationService.push(userId, type, title, message, link, inspection.id()));
    }

    private void addIfPresent(Set<String> recipients, String userId) {
        if (userId != null && !userId.isBlank()) {
            recipients.add(userId);
        }
    }

    private void recordAudit(String actorId, String actorName, UserRole actorRole, String action, String entityId) {
        if (auditLogService != null) {
            auditLogService.record(actorId, actorName, actorRole, action, AuditEntityType.INSPECTION, entityId);
        }
    }

    private String resolveActorName(AuthenticatedUser actor) {
        return userRepository.findById(actor.id())
                .map(User::name)
                .filter(name -> name != null && !name.isBlank())
                .orElse(actor.email());
    }

    private List<InspectionRoom> sanitizeRooms(List<InspectionRoom> rooms) {
        if (rooms == null || rooms.isEmpty()) {
            return List.of();
        }
        Set<String> seenRoomIds = new HashSet<>();
        List<InspectionRoom> sanitized = new ArrayList<>(rooms.size());
        for (InspectionRoom room : rooms) {
            String roomId = room.id() != null && !room.id().isBlank()
                    ? TextSanitizer.sanitize(room.id(), 80)
                    : "room-" + UUID.randomUUID();
            if (!seenRoomIds.add(roomId)) {
                throw new BadRequestException("Duplicate room ID: " + roomId);
            }
            sanitized.add(new InspectionRoom(
                    roomId,
                    room.category(),
                    requireSanitizedText(room.name(), 100, "Room name is required."),
                    room.condition(),
                    TextSanitizer.sanitize(room.notes(), 500),
                    sanitizeItems(room.items())
            ));
        }
        return List.copyOf(sanitized);
    }

    private List<ChecklistItem> sanitizeItems(List<ChecklistItem> items) {
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        Set<String> seenItemIds = new HashSet<>();
        List<ChecklistItem> sanitized = new ArrayList<>(items.size());
        for (ChecklistItem item : items) {
            String itemId = item.id() != null && !item.id().isBlank()
                    ? TextSanitizer.sanitize(item.id(), 80)
                    : "item-" + UUID.randomUUID();
            if (!seenItemIds.add(itemId)) {
                throw new BadRequestException("Duplicate checklist item ID: " + itemId);
            }
            sanitized.add(new ChecklistItem(
                    itemId,
                    requireSanitizedText(item.label(), 150, "Checklist item label is required."),
                    item.condition(),
                    TextSanitizer.sanitize(item.notes(), 500),
                    item.completed()
            ));
        }
        return List.copyOf(sanitized);
    }

    private Property requireProperty(String propertyId) {
        return propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found."));
    }

    private Inspection requireInspection(String id) {
        return inspectionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Inspection not found."));
    }

    private User requireUser(String userId, String message) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(message));
    }

    private boolean matchesSearch(Inspection inspection, String query) {
        return containsIgnoreCase(inspection.title(), query)
                || containsIgnoreCase(inspection.propertyName(), query)
                || containsIgnoreCase(inspection.unitNumber(), query)
                || containsIgnoreCase(inspection.inspectorName(), query);
    }

    private boolean containsIgnoreCase(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String normalizeSortBy(String sortBy) {
        if (sortBy == null || sortBy.isBlank()) {
            return "updatedAt";
        }
        return switch (sortBy.trim()) {
            case "createdAt", "updatedAt", "scheduledDate", "title", "status", "type", "propertyName" ->
                    sortBy.trim();
            default -> throw new BadRequestException("Unsupported sort field: " + sortBy);
        };
    }

    private Comparator<Inspection> buildComparator(String sortBy) {
        return switch (sortBy) {
            case "createdAt" -> Comparator.comparing(Inspection::createdAt);
            case "scheduledDate" -> Comparator.comparing(Inspection::scheduledDate);
            case "title" -> Comparator.comparing(Inspection::title, String.CASE_INSENSITIVE_ORDER);
            case "status" -> Comparator.comparingInt(i -> i.status().ordinal());
            case "type" -> Comparator.comparingInt(i -> i.type().ordinal());
            case "propertyName" -> Comparator.comparing(Inspection::propertyName, String.CASE_INSENSITIVE_ORDER);
            default -> Comparator.comparing(Inspection::updatedAt);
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
