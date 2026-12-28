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
import com.rentsafe.rental.dto.AgreementDto;
import com.rentsafe.rental.dto.AgreementRequest;
import com.rentsafe.rental.dto.SignAgreementRequest;
import com.rentsafe.rental.model.AgreementClause;
import com.rentsafe.rental.model.AgreementSignature;
import com.rentsafe.rental.model.AgreementStatus;
import com.rentsafe.rental.model.RentalAgreement;
import com.rentsafe.rental.repository.RentalAgreementRepository;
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
 * Rental agreement draft and demo electronic signature workflow service.
 * <p>
 * SECURITY & LEGAL NOTICE: Signatures stored by this service are non-legally-certified
 * demo records ({@code isDemoRecord = true}). Only the actual assigned tenant and owner
 * may sign their respective sections; managers and admins cannot impersonate either party.
 */
@Service
public class RentalAgreementService {

    public static final int MAX_SIGNATURE_DATA_URL_LENGTH = 512_000;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final RentalAgreementRepository agreementRepository;
    private final PropertyRepository propertyRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public RentalAgreementService(
            RentalAgreementRepository agreementRepository,
            PropertyRepository propertyRepository,
            UserRepository userRepository) {
        this(agreementRepository, propertyRepository, userRepository, null, null);
    }

    @Autowired
    public RentalAgreementService(
            RentalAgreementRepository agreementRepository,
            PropertyRepository propertyRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            AuditLogService auditLogService) {
        this.agreementRepository = agreementRepository;
        this.propertyRepository = propertyRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    public AgreementDto createDraft(AgreementRequest request, AuthenticatedUser actor) {
        Property property = requireProperty(request.propertyId());
        requireCanManageProperty(property, actor);

        User tenant = requireTenant(request.tenantId());
        User owner = requireUser(property.ownerId(), "Property owner not found.");
        User creator = requireUser(actor.id(), "Authenticated user not found.");

        validateAgreementTerms(request);

        Instant now = Instant.now();
        String address = request.propertyAddress() != null && !request.propertyAddress().isBlank()
                ? TextSanitizer.sanitize(request.propertyAddress(), 240)
                : property.address() + ", " + property.city();

        RentalAgreement agreement = new RentalAgreement(
                "agr-" + UUID.randomUUID(),
                requireSanitizedText(request.title(), 150, "Agreement title is required."),
                defaultIfBlank(TextSanitizer.sanitize(request.templateName(), 100), "Standard Residential Lease"),
                property.id(),
                property.name(),
                address,
                requireSanitizedText(request.unitNumber(), 40, "Unit number is required."),
                tenant.id(),
                tenant.name(),
                owner.id(),
                owner.name(),
                property.managerId(),
                request.monthlyRent(),
                request.securityDeposit(),
                request.startDate(),
                request.endDate(),
                request.paymentDueDay(),
                TextSanitizer.sanitize(request.additionalTerms(), 1000),
                sanitizeClauses(request.clauses()),
                AgreementStatus.DRAFT,
                null,
                null,
                creator.id(),
                creator.name(),
                now,
                now
        );

        RentalAgreement saved = agreementRepository.save(agreement);
        recordAudit(creator.id(), creator.name(), actor.role(), "Created draft agreement \"" + saved.title() + "\"", saved.id());
        return AgreementDto.from(saved);
    }

    public AgreementDto getById(String id, AuthenticatedUser actor) {
        RentalAgreement agreement = withDerivedStatus(requireAgreement(id));
        requireCanView(agreement, actor);
        return AgreementDto.from(agreement);
    }

    public PagedResponse<AgreementDto> list(
            AgreementStatus statusFilter,
            String propertyId,
            String search,
            int page,
            int size,
            AuthenticatedUser actor) {

        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);
        String query = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);

        List<RentalAgreement> filtered = agreementRepository.findAll().stream()
                .map(this::withDerivedStatus)
                .filter(a -> canView(a, actor))
                .filter(a -> statusFilter == null || a.status() == statusFilter)
                .filter(a -> propertyId == null || propertyId.isBlank() || a.propertyId().equals(propertyId.trim()))
                .filter(a -> query.isEmpty() || matchesSearch(a, query))
                .sorted(Comparator.comparing(RentalAgreement::updatedAt).reversed())
                .toList();

        long totalElements = filtered.size();
        int totalPages = totalElements == 0 ? 0 : (int) Math.ceil((double) totalElements / safeSize);
        int fromIndex = Math.min(safePage * safeSize, filtered.size());
        int toIndex = Math.min(fromIndex + safeSize, filtered.size());

        List<AgreementDto> items = filtered.subList(fromIndex, toIndex).stream()
                .map(AgreementDto::from)
                .toList();

        return new PagedResponse<>(items, safePage, safeSize, totalElements, totalPages, "updatedAt", "desc");
    }

    public AgreementDto updateDraft(String id, AgreementRequest request, AuthenticatedUser actor) {
        RentalAgreement existing = withDerivedStatus(requireAgreement(id));
        requireCanManageAgreement(existing, actor);

        if (existing.status() != AgreementStatus.DRAFT) {
            throw new ConflictException("Only Draft agreements can be edited.");
        }

        Property property = requireProperty(request.propertyId());
        requireCanManageProperty(property, actor);
        User tenant = requireTenant(request.tenantId());
        User owner = requireUser(property.ownerId(), "Property owner not found.");
        validateAgreementTerms(request);

        String address = request.propertyAddress() != null && !request.propertyAddress().isBlank()
                ? TextSanitizer.sanitize(request.propertyAddress(), 240)
                : property.address() + ", " + property.city();

        RentalAgreement updated = new RentalAgreement(
                existing.id(),
                requireSanitizedText(request.title(), 150, "Agreement title is required."),
                defaultIfBlank(TextSanitizer.sanitize(request.templateName(), 100), existing.templateName()),
                property.id(),
                property.name(),
                address,
                requireSanitizedText(request.unitNumber(), 40, "Unit number is required."),
                tenant.id(),
                tenant.name(),
                owner.id(),
                owner.name(),
                property.managerId(),
                request.monthlyRent(),
                request.securityDeposit(),
                request.startDate(),
                request.endDate(),
                request.paymentDueDay(),
                TextSanitizer.sanitize(request.additionalTerms(), 1000),
                sanitizeClauses(request.clauses()),
                AgreementStatus.DRAFT,
                existing.tenantSignature(),
                existing.ownerSignature(),
                existing.createdById(),
                existing.createdByName(),
                existing.createdAt(),
                Instant.now()
        );

        RentalAgreement saved = agreementRepository.save(updated);
        recordAudit(actor.id(), resolveActorName(actor), actor.role(), "Updated draft agreement \"" + saved.title() + "\"", saved.id());
        return AgreementDto.from(saved);
    }

    public void deleteDraft(String id, AuthenticatedUser actor) {
        RentalAgreement existing = withDerivedStatus(requireAgreement(id));
        requireCanManageAgreement(existing, actor);

        if (existing.status() != AgreementStatus.DRAFT) {
            throw new ConflictException("Only Draft agreements can be deleted.");
        }
        agreementRepository.deleteById(existing.id());
        recordAudit(actor.id(), resolveActorName(actor), actor.role(), "Deleted draft agreement \"" + existing.title() + "\"", existing.id());
    }

    public AgreementDto submitForSignature(String id, AuthenticatedUser actor) {
        RentalAgreement existing = withDerivedStatus(requireAgreement(id));
        requireCanManageAgreement(existing, actor);

        if (existing.status() == AgreementStatus.EXPIRED) {
            throw new ConflictException("Expired agreements cannot be submitted for signature.");
        }
        if (existing.status() != AgreementStatus.DRAFT) {
            throw new ConflictException("Only Draft agreements can be submitted for signature.");
        }

        RentalAgreement submitted = new RentalAgreement(
                existing.id(), existing.title(), existing.templateName(),
                existing.propertyId(), existing.propertyName(), existing.propertyAddress(), existing.unitNumber(),
                existing.tenantId(), existing.tenantName(), existing.ownerId(), existing.ownerName(),
                existing.managerId(), existing.monthlyRent(), existing.securityDeposit(),
                existing.startDate(), existing.endDate(), existing.paymentDueDay(),
                existing.additionalTerms(), existing.clauses(),
                AgreementStatus.PENDING_SIGNATURE,
                existing.tenantSignature(), existing.ownerSignature(),
                existing.createdById(), existing.createdByName(),
                existing.createdAt(), Instant.now()
        );

        RentalAgreement saved = agreementRepository.save(submitted);
        recordAudit(actor.id(), resolveActorName(actor), actor.role(), "Submitted agreement \"" + saved.title() + "\" for signature", saved.id());
        notifyUser(saved.tenantId(), "Rental Agreement Awaiting Signature",
                "\"" + saved.title() + "\" is ready for demo electronic signature.", saved.id());
        notifyUser(saved.ownerId(), "Rental Agreement Awaiting Signature",
                "\"" + saved.title() + "\" is ready for demo electronic signature.", saved.id());
        return AgreementDto.from(saved);
    }

    public AgreementDto sign(String id, SignAgreementRequest request, AuthenticatedUser actor) {
        // Strictly reject managers and admins from impersonating either signing party.
        if (actor.role() != UserRole.TENANT && actor.role() != UserRole.OWNER) {
            throw new ForbiddenException("Only the assigned Tenant or Owner can sign an agreement.");
        }

        validateSignaturePayload(request.signatureDataUrl());

        RentalAgreement existing = withDerivedStatus(requireAgreement(id));
        if (existing.status() == AgreementStatus.EXPIRED) {
            throw new ConflictException("Expired agreements cannot be signed.");
        }
        if (existing.status() != AgreementStatus.PENDING_SIGNATURE) {
            throw new ConflictException("Only Pending Signature agreements can be signed.");
        }

        User signer = requireUser(actor.id(), "Authenticated user not found.");
        Instant now = Instant.now();

        AgreementSignature tenantSig = existing.tenantSignature();
        AgreementSignature ownerSig = existing.ownerSignature();

        if (actor.role() == UserRole.TENANT) {
            if (!actor.id().equals(existing.tenantId())) {
                throw new ForbiddenException("You can only sign your own rental agreement.");
            }
            if (tenantSig != null) {
                throw new ConflictException("Tenant has already signed this agreement.");
            }
            tenantSig = AgreementSignature.demo(signer.id(), signer.name(), UserRole.TENANT, request.signatureDataUrl().trim(), now);
        } else {
            if (!actor.id().equals(existing.ownerId())) {
                throw new ForbiddenException("You can only sign agreements for your own property.");
            }
            if (ownerSig != null) {
                throw new ConflictException("Owner has already signed this agreement.");
            }
            ownerSig = AgreementSignature.demo(signer.id(), signer.name(), UserRole.OWNER, request.signatureDataUrl().trim(), now);
        }

        AgreementStatus nextStatus = (tenantSig != null && ownerSig != null)
                ? AgreementStatus.SIGNED
                : AgreementStatus.PENDING_SIGNATURE;

        RentalAgreement updated = new RentalAgreement(
                existing.id(), existing.title(), existing.templateName(),
                existing.propertyId(), existing.propertyName(), existing.propertyAddress(), existing.unitNumber(),
                existing.tenantId(), existing.tenantName(), existing.ownerId(), existing.ownerName(),
                existing.managerId(), existing.monthlyRent(), existing.securityDeposit(),
                existing.startDate(), existing.endDate(), existing.paymentDueDay(),
                existing.additionalTerms(), existing.clauses(),
                nextStatus, tenantSig, ownerSig,
                existing.createdById(), existing.createdByName(),
                existing.createdAt(), now
        );

        RentalAgreement saved = agreementRepository.save(updated);
        recordAudit(signer.id(), signer.name(), actor.role(),
                "Signed agreement \"" + saved.title() + "\" as " + actor.role().getValue(), saved.id());
        String notifTitle = nextStatus == AgreementStatus.SIGNED
                ? "Rental Agreement Fully Signed"
                : "Agreement Signed by " + (actor.role() == UserRole.TENANT ? "Tenant" : "Owner");
        String notifMessage = nextStatus == AgreementStatus.SIGNED
                ? "Both parties have signed \"" + saved.title() + "\" (demo record)."
                : signer.name() + " signed \"" + saved.title() + "\". Waiting for counterparty signature.";
        notifyUser(saved.tenantId(), notifTitle, notifMessage, saved.id());
        notifyUser(saved.ownerId(), notifTitle, notifMessage, saved.id());
        return AgreementDto.from(saved);
    }

    private void notifyUser(String userId, String title, String message, String entityId) {
        if (notificationService != null && userId != null) {
            notificationService.push(userId, NotificationType.AGREEMENT, title, message, "/agreements", entityId);
        }
    }

    private void recordAudit(String actorId, String actorName, UserRole actorRole, String action, String entityId) {
        if (auditLogService != null) {
            auditLogService.record(actorId, actorName, actorRole, action, AuditEntityType.AGREEMENT, entityId);
        }
    }

    private String resolveActorName(AuthenticatedUser actor) {
        return userRepository.findById(actor.id()).map(User::name).orElse(actor.email());
    }

    public static AgreementStatus resolveStatus(AgreementStatus storedStatus, LocalDate endDate, LocalDate today) {
        if (storedStatus == AgreementStatus.SIGNED) {
            return AgreementStatus.SIGNED;
        }
        if (endDate != null && endDate.isBefore(today)) {
            return AgreementStatus.EXPIRED;
        }
        return storedStatus;
    }

    private RentalAgreement withDerivedStatus(RentalAgreement agreement) {
        return agreement.withStatus(resolveStatus(agreement.status(), agreement.endDate(), LocalDate.now()));
    }

    private void validateAgreementTerms(AgreementRequest request) {
        if (request.monthlyRent() == null || request.monthlyRent().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Monthly rent must be greater than zero.");
        }
        if (request.securityDeposit() == null || request.securityDeposit().compareTo(BigDecimal.ZERO) < 0) {
            throw new BadRequestException("Security deposit cannot be negative.");
        }
        if (request.startDate() == null || request.endDate() == null || !request.endDate().isAfter(request.startDate())) {
            throw new BadRequestException("End date must be after start date.");
        }
        if (request.paymentDueDay() == null || request.paymentDueDay() < 1 || request.paymentDueDay() > 28) {
            throw new BadRequestException("Payment due day must be between 1 and 28.");
        }
        if (request.clauses() == null || request.clauses().isEmpty()) {
            throw new BadRequestException("Include at least one agreement clause.");
        }
    }

    private void validateSignaturePayload(String signatureDataUrl) {
        if (signatureDataUrl == null || signatureDataUrl.isBlank()) {
            throw new BadRequestException("Please draw your signature before submitting.");
        }
        String trimmed = signatureDataUrl.trim();
        if (trimmed.length() > MAX_SIGNATURE_DATA_URL_LENGTH) {
            throw new BadRequestException("Signature payload exceeds the maximum allowed size.");
        }
        boolean allowedImageHeader = trimmed.startsWith("data:image/png;base64,")
                || trimmed.startsWith("data:image/jpeg;base64,")
                || trimmed.startsWith("data:image/webp;base64,");
        if (!allowedImageHeader) {
            throw new BadRequestException("Signature must be a base64-encoded PNG, JPEG, or WebP image data URL.");
        }
    }

    private List<AgreementClause> sanitizeClauses(List<AgreementClause> clauses) {
        return clauses.stream()
                .map(c -> new AgreementClause(
                        c.id() != null && !c.id().isBlank() ? TextSanitizer.sanitize(c.id(), 80) : "cl-" + UUID.randomUUID(),
                        defaultIfBlank(TextSanitizer.sanitize(c.title(), 120), "Clause"),
                        requireSanitizedText(c.content(), 1000, "Clause content is required.")
                ))
                .toList();
    }

    private Property requireProperty(String propertyId) {
        return propertyRepository.findById(propertyId)
                .orElseThrow(() -> new ResourceNotFoundException("Property not found."));
    }

    private User requireUser(String userId, String errorMessage) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException(errorMessage));
    }

    private User requireTenant(String tenantId) {
        User tenant = requireUser(tenantId, "Tenant user not found.");
        if (tenant.role() != UserRole.TENANT) {
            throw new BadRequestException("Selected user must have the tenant role.");
        }
        return tenant;
    }

    private RentalAgreement requireAgreement(String id) {
        return agreementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Agreement not found."));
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
        throw new ForbiddenException("You do not have permission to manage agreements for this property.");
    }

    private void requireCanManageAgreement(RentalAgreement agreement, AuthenticatedUser actor) {
        if (actor.role() == UserRole.ADMIN) {
            return;
        }
        if (actor.role() == UserRole.OWNER && actor.id().equals(agreement.ownerId())) {
            return;
        }
        if (actor.role() == UserRole.MANAGER && isCurrentPropertyManager(agreement.propertyId(), actor)) {
            return;
        }
        throw new ForbiddenException("You do not have permission to modify this agreement.");
    }

    private void requireCanView(RentalAgreement agreement, AuthenticatedUser actor) {
        if (!canView(agreement, actor)) {
            throw new ForbiddenException("You do not have permission to view this agreement.");
        }
    }

    private boolean canView(RentalAgreement agreement, AuthenticatedUser actor) {
        return switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(agreement.ownerId());
            case MANAGER -> isCurrentPropertyManager(agreement.propertyId(), actor);
            case TENANT -> actor.id().equals(agreement.tenantId());
        };
    }

    private boolean isCurrentPropertyManager(String propertyId, AuthenticatedUser actor) {
        return propertyRepository.findById(propertyId)
                .map(Property::managerId)
                .filter(managerId -> managerId != null && actor.id().equals(managerId))
                .isPresent();
    }

    private boolean matchesSearch(RentalAgreement agreement, String query) {
        return containsIgnoreCase(agreement.title(), query)
                || containsIgnoreCase(agreement.propertyName(), query)
                || containsIgnoreCase(agreement.unitNumber(), query)
                || containsIgnoreCase(agreement.tenantName(), query);
    }

    private boolean containsIgnoreCase(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private String requireSanitizedText(String value, int maxLength, String errorMessage) {
        String cleaned = TextSanitizer.sanitize(value, maxLength);
        if (cleaned.isBlank()) {
            throw new BadRequestException(errorMessage);
        }
        return cleaned;
    }

    private String defaultIfBlank(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
