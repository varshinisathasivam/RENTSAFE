package com.rentsafe.evidence.service;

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
import com.rentsafe.evidence.dto.EvidenceDto;
import com.rentsafe.evidence.model.EvidenceItem;
import com.rentsafe.evidence.repository.EvidenceRepository;
import com.rentsafe.evidence.storage.EvidenceStorageService;
import com.rentsafe.evidence.storage.ImageSignatureValidator;
import com.rentsafe.inspection.model.Inspection;
import com.rentsafe.inspection.model.InspectionRoom;
import com.rentsafe.inspection.model.InspectionStatus;
import com.rentsafe.inspection.model.RoomCategory;
import com.rentsafe.inspection.repository.InspectionRepository;
import com.rentsafe.notification.model.NotificationType;
import com.rentsafe.notification.service.NotificationService;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.repository.PropertyRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Inspection evidence upload, streaming, and authorized removal service.
 * <p>
 * Original uploaded bytes are stored separately from preview copies via {@link EvidenceStorageService}.
 * Currently, {@code previewStorageKey} stores a byte-identical separate copy (not a resized thumbnail)
 * until a dedicated image-processing service or CDN is approved.
 * <p>
 * Metadata is currently stored in memory via {@link EvidenceRepository} until Teammate 2 confirms
 * the database schema; restarting the application clears in-memory metadata while local files may remain on disk.
 */
@Service
public class EvidenceService {

    private static final Logger log = LoggerFactory.getLogger(EvidenceService.class);
    public static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024; // 10 MB
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final EvidenceRepository evidenceRepository;
    private final EvidenceStorageService storageService;
    private final InspectionRepository inspectionRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public EvidenceService(
            EvidenceRepository evidenceRepository,
            EvidenceStorageService storageService,
            InspectionRepository inspectionRepository,
            PropertyRepository propertyRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            AuditLogService auditLogService) {
        this.evidenceRepository = evidenceRepository;
        this.storageService = storageService;
        this.inspectionRepository = inspectionRepository;
        this.propertyRepository = propertyRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    public EvidenceDto upload(
            String inspectionId,
            String roomId,
            String description,
            String originalFileName,
            String declaredMimeType,
            byte[] fileBytes,
            AuthenticatedUser actor) {

        Inspection inspection = requireInspection(inspectionId);
        requireCanAccessInspection(inspection, actor);

        if (inspection.status() == InspectionStatus.ACKNOWLEDGED) {
            throw new ConflictException("Cannot upload evidence to an acknowledged and locked inspection.");
        }

        InspectionRoom room = inspection.rooms().stream()
                .filter(r -> roomId != null && r.id().equals(roomId.trim()))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Inspection room not found."));

        String cleanDescription = TextSanitizer.sanitize(description, 500);
        if (cleanDescription.isBlank()) {
            throw new BadRequestException("Evidence description is required.");
        }

        if (fileBytes == null || fileBytes.length == 0) {
            throw new BadRequestException("Uploaded evidence file is empty.");
        }
        if (fileBytes.length > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException("Evidence file exceeds the maximum allowed size of 10 MB.");
        }

        ImageSignatureValidator.DetectedImageFormat format =
                ImageSignatureValidator.validateAndDetect(fileBytes, declaredMimeType, originalFileName);

        String safeDisplayName = sanitizeDisplayFileName(originalFileName, format.extension());
        String sha256 = sha256Hex(fileBytes);
        User uploader = requireUser(actor.id(), "Authenticated user not found.");

        // Store original bytes and preview copy as separate server-generated UUID objects.
        String originalKey = storageService.store(fileBytes, format.extension());
        String previewKey;
        try {
            previewKey = storageService.store(fileBytes, format.extension());
        } catch (RuntimeException ex) {
            safeCleanupStorageKey("pending-upload", originalKey, ex);
            throw ex;
        }

        EvidenceItem item = new EvidenceItem(
                "ev-" + UUID.randomUUID(),
                inspection.propertyId(),
                inspection.propertyName(),
                inspection.ownerId(),
                inspection.id(),
                inspection.title(),
                room.id(),
                room.name(),
                room.category(),
                cleanDescription,
                safeDisplayName,
                fileBytes.length,
                format.mimeType(),
                originalKey,
                previewKey,
                sha256,
                uploader.id(),
                uploader.name(),
                Instant.now(),
                true
        );

        EvidenceItem saved;
        try {
            saved = evidenceRepository.save(item);
        } catch (RuntimeException ex) {
            safeCleanupStorageKey(item.id(), originalKey, ex);
            safeCleanupStorageKey(item.id(), previewKey, ex);
            throw ex;
        }
        recordAudit(uploader.id(), uploader.name(), actor.role(),
                "Uploaded evidence \"" + saved.fileName() + "\" for " + saved.roomName() + " (" + saved.propertyName() + ")",
                saved.id());
        notifyOtherParticipants(inspection, actor,
                "New Evidence Uploaded",
                uploader.name() + " uploaded \"" + saved.fileName() + "\" for " + saved.roomName()
                        + " (" + saved.propertyName() + ").",
                saved.id());

        return EvidenceDto.from(saved);
    }

    public EvidenceDto getById(String id, AuthenticatedUser actor) {
        EvidenceItem item = requireEvidence(id);
        Inspection inspection = requireInspection(item.inspectionId());
        requireCanAccessInspection(inspection, actor);
        return EvidenceDto.from(item);
    }

    public EvidenceContent loadOriginal(String id, AuthenticatedUser actor) {
        EvidenceItem item = requireEvidence(id);
        Inspection inspection = requireInspection(item.inspectionId());
        requireCanAccessInspection(inspection, actor);
        return new EvidenceContent(storageService.load(item.originalStorageKey()), item.mimeType(), item.fileName());
    }

    public EvidenceContent loadPreview(String id, AuthenticatedUser actor) {
        EvidenceItem item = requireEvidence(id);
        Inspection inspection = requireInspection(item.inspectionId());
        requireCanAccessInspection(inspection, actor);
        return new EvidenceContent(storageService.load(item.previewStorageKey()), item.mimeType(), item.fileName());
    }

    public PagedResponse<EvidenceDto> list(
            String propertyId,
            String inspectionId,
            String roomId,
            RoomCategory roomCategory,
            String search,
            int page,
            int size,
            AuthenticatedUser actor) {

        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<EvidenceDto> filtered = evidenceRepository.findAll().stream()
                .filter(item -> canAccessByItem(item, actor))
                .filter(item -> propertyId == null || propertyId.isBlank() || item.propertyId().equals(propertyId.trim()))
                .filter(item -> inspectionId == null || inspectionId.isBlank() || item.inspectionId().equals(inspectionId.trim()))
                .filter(item -> roomId == null || roomId.isBlank() || item.roomId().equals(roomId.trim()))
                .filter(item -> roomCategory == null || item.roomCategory() == roomCategory)
                .filter(item -> query.isEmpty() || matchesSearch(item, query))
                .sorted(Comparator.comparing(EvidenceItem::uploadedAt).reversed())
                .map(EvidenceDto::from)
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
                "uploadedAt",
                "desc"
        );
    }

    public void removeAuthorized(String id, String reason, AuthenticatedUser actor) {
        if (actor.role() != UserRole.MANAGER && actor.role() != UserRole.ADMIN) {
            throw new ForbiddenException("Only assigned Property Managers or Admins can remove evidence.");
        }

        String cleanReason = TextSanitizer.sanitize(reason, 500);
        if (cleanReason.isBlank()) {
            throw new BadRequestException("A reason is required to remove evidence.");
        }

        EvidenceItem item = requireEvidence(id);
        Inspection inspection = requireInspection(item.inspectionId());

        if (actor.role() == UserRole.MANAGER && !isCurrentPropertyManager(inspection.propertyId(), actor)) {
            throw new ForbiddenException("You do not have permission to remove evidence for this property.");
        }
        if (inspection.status() == InspectionStatus.ACKNOWLEDGED) {
            throw new ConflictException("Cannot remove evidence from an acknowledged and locked inspection.");
        }

        // Attempt deletion of both stored files before removing metadata so failures remain visible & retryable.
        RuntimeException deletionFailure = null;
        try {
            storageService.delete(item.originalStorageKey());
        } catch (RuntimeException ex) {
            deletionFailure = ex;
            log.error("Failed to delete original evidence file for item {}", item.id(), ex);
        }
        try {
            storageService.delete(item.previewStorageKey());
        } catch (RuntimeException ex) {
            if (deletionFailure == null) {
                deletionFailure = ex;
            } else {
                deletionFailure.addSuppressed(ex);
            }
            log.error("Failed to delete preview evidence file for item {}", item.id(), ex);
        }
        if (deletionFailure != null) {
            throw deletionFailure;
        }

        evidenceRepository.deleteById(item.id());

        String actorName = resolveActorName(actor);
        recordAudit(actor.id(), actorName, actor.role(),
                "Authorized removal of evidence \"" + item.fileName() + "\" (Reason: " + cleanReason + ")",
                item.id());
        notifyOtherParticipants(inspection, actor,
                "Evidence Removed",
                actorName + " removed evidence \"" + item.fileName() + "\" from " + item.roomName() + ".",
                item.id());
    }

    private void safeCleanupStorageKey(String evidenceId, String storageKey, RuntimeException primaryFailure) {
        try {
            storageService.delete(storageKey);
        } catch (RuntimeException cleanupEx) {
            primaryFailure.addSuppressed(cleanupEx);
            log.error("Failed to clean up evidence storage object for item {}", evidenceId, cleanupEx);
        }
    }

    private boolean canAccessByItem(EvidenceItem item, AuthenticatedUser actor) {
        return inspectionRepository.findById(item.inspectionId())
                .map(insp -> canAccessInspection(insp, actor))
                .orElse(false);
    }

    private void requireCanAccessInspection(Inspection inspection, AuthenticatedUser actor) {
        if (!canAccessInspection(inspection, actor)) {
            throw new ForbiddenException("You do not have permission to access evidence for this inspection.");
        }
    }

    private boolean canAccessInspection(Inspection inspection, AuthenticatedUser actor) {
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
            String title,
            String message,
            String entityId) {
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
        recipients.forEach(userId ->
                notificationService.push(userId, NotificationType.EVIDENCE, title, message, "/evidence", entityId));
    }

    private void addIfPresent(Set<String> recipients, String userId) {
        if (userId != null && !userId.isBlank()) {
            recipients.add(userId);
        }
    }

    private void recordAudit(String actorId, String actorName, UserRole actorRole, String action, String entityId) {
        if (auditLogService != null) {
            auditLogService.record(actorId, actorName, actorRole, action, AuditEntityType.EVIDENCE, entityId);
        }
    }

    private String sanitizeDisplayFileName(String rawName, String extension) {
        if (rawName == null || rawName.isBlank()) {
            return "evidence." + extension;
        }
        // Strip any directory traversal or path separators — display name is NEVER used as a storage path.
        String cleaned = rawName.replace('\\', '/');
        int lastSlash = cleaned.lastIndexOf('/');
        String baseName = lastSlash >= 0 ? cleaned.substring(lastSlash + 1) : cleaned;
        baseName = TextSanitizer.sanitize(baseName, 180)
                .replaceAll("[^A-Za-z0-9._\\- ]", "_")
                .trim();
        return baseName.isBlank() ? "evidence." + extension : baseName;
    }

    private String sha256Hex(byte[] content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(content));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable.", ex);
        }
    }

    private boolean matchesSearch(EvidenceItem item, String query) {
        return containsIgnoreCase(item.description(), query)
                || containsIgnoreCase(item.fileName(), query)
                || containsIgnoreCase(item.roomName(), query)
                || containsIgnoreCase(item.propertyName(), query)
                || containsIgnoreCase(item.inspectionTitle(), query);
    }

    private boolean containsIgnoreCase(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private Inspection requireInspection(String inspectionId) {
        return inspectionRepository.findById(inspectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Inspection not found."));
    }

    private EvidenceItem requireEvidence(String id) {
        return evidenceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Evidence item not found."));
    }

    private User requireUser(String userId, String message) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(message));
    }

    private String resolveActorName(AuthenticatedUser actor) {
        return userRepository.findById(actor.id())
                .map(User::name)
                .filter(name -> name != null && !name.isBlank())
                .orElse(actor.email());
    }

    public record EvidenceContent(byte[] bytes, String mimeType, String fileName) {
    }
}
