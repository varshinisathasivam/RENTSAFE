package com.rentsafe.deposit.service;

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
import com.rentsafe.deposit.dto.CreateDepositClaimRequest;
import com.rentsafe.deposit.dto.DepositClaimDto;
import com.rentsafe.deposit.dto.RentalDepositSummaryDto;
import com.rentsafe.deposit.dto.TenantClaimResponseRequest;
import com.rentsafe.deposit.dto.UpdateClaimStatusRequest;
import com.rentsafe.deposit.dto.UpdateDepositClaimRequest;
import com.rentsafe.deposit.model.DepositClaim;
import com.rentsafe.deposit.model.DepositClaimEvent;
import com.rentsafe.deposit.model.DepositClaimStatus;
import com.rentsafe.deposit.repository.DepositClaimRepository;
import com.rentsafe.evidence.model.EvidenceItem;
import com.rentsafe.evidence.repository.EvidenceRepository;
import com.rentsafe.inspection.model.Inspection;
import com.rentsafe.inspection.repository.InspectionRepository;
import com.rentsafe.notification.model.NotificationType;
import com.rentsafe.notification.service.NotificationService;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.repository.PropertyRepository;
import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.repository.RentalRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/**
 * Security deposit claim management service.
 * <p>
 * NOTE: Deposit claims track pre-settlement protection claims against a rental's security deposit.
 * Reporting layers must never sum {@link DepositClaim} amounts together with {@code SettlementDeduction}
 * amounts for the same rental to avoid double-counting the same liability.
 */
@Service
public class DepositClaimService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_EVIDENCE_REFS = 50;
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final DepositClaimRepository claimRepository;
    private final RentalRepository rentalRepository;
    private final PropertyRepository propertyRepository;
    private final InspectionRepository inspectionRepository;
    private final EvidenceRepository evidenceRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public DepositClaimService(
            DepositClaimRepository claimRepository,
            RentalRepository rentalRepository,
            PropertyRepository propertyRepository,
            InspectionRepository inspectionRepository,
            EvidenceRepository evidenceRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            AuditLogService auditLogService) {
        this.claimRepository = claimRepository;
        this.rentalRepository = rentalRepository;
        this.propertyRepository = propertyRepository;
        this.inspectionRepository = inspectionRepository;
        this.evidenceRepository = evidenceRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    public PagedResponse<DepositClaimDto> list(
            String rentalId,
            String propertyId,
            DepositClaimStatus status,
            int page,
            int size,
            AuthenticatedUser actor) {

        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);

        List<DepositClaimDto> filtered = claimRepository.findAll().stream()
                .filter(c -> canAccessClaim(c, actor))
                .filter(c -> rentalId == null || rentalId.isBlank() || c.rentalId().equals(rentalId.trim()))
                .filter(c -> propertyId == null || propertyId.isBlank() || c.propertyId().equals(propertyId.trim()))
                .filter(c -> status == null || c.status() == status)
                .sorted(Comparator.comparing(DepositClaim::updatedAt).reversed())
                .map(DepositClaimDto::from)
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
                "updatedAt",
                "desc"
        );
    }

    public DepositClaimDto getById(String id, AuthenticatedUser actor) {
        DepositClaim claim = requireClaim(id);
        requireCanAccessClaim(claim, actor);
        return DepositClaimDto.from(claim);
    }

    public RentalDepositSummaryDto getRentalSummary(String rentalId, AuthenticatedUser actor) {
        Rental rental = requireRental(rentalId);
        requireCanAccessRental(rental, actor);

        List<DepositClaim> claims = claimRepository.findByRentalId(rental.id());
        BigDecimal activeClaimed = ZERO;
        BigDecimal approvedOrSettled = ZERO;
        BigDecimal disputedAmount = ZERO;

        for (DepositClaim c : claims) {
            BigDecimal amt = normalizeMoney(c.amount());
            if (c.status() != DepositClaimStatus.REJECTED) {
                activeClaimed = activeClaimed.add(amt);
            }
            if (c.status() == DepositClaimStatus.APPROVED || c.status() == DepositClaimStatus.SETTLED) {
                approvedOrSettled = approvedOrSettled.add(amt);
            }
            if (c.status() == DepositClaimStatus.DISPUTED) {
                disputedAmount = disputedAmount.add(amt);
            }
        }

        BigDecimal securityDeposit = normalizeNonNegative(rental.securityDeposit());
        BigDecimal refundableBalance = securityDeposit.subtract(activeClaimed).max(ZERO);
        int deductionPct = 0;
        if (securityDeposit.compareTo(BigDecimal.ZERO) > 0) {
            deductionPct = activeClaimed.multiply(HUNDRED)
                    .divide(securityDeposit, 0, RoundingMode.HALF_UP)
                    .min(HUNDRED)
                    .intValue();
        }

        return new RentalDepositSummaryDto(
                rental.id(),
                securityDeposit,
                activeClaimed,
                approvedOrSettled,
                disputedAmount,
                refundableBalance,
                deductionPct
        );
    }

    public DepositClaimDto create(CreateDepositClaimRequest request, AuthenticatedUser actor) {
        requireManagerialRole(actor, "Only Owners, Managers, or Admins can create deposit claims.");

        Rental rental = requireRental(request.rentalId());
        requireCanManageProperty(rental.propertyId(), rental.ownerId(), actor);

        String title = TextSanitizer.sanitize(request.title(), 120);
        String description = TextSanitizer.sanitize(request.description(), 600);
        if (title.isBlank()) {
            throw new BadRequestException("Claim title is required.");
        }
        if (description.isBlank()) {
            throw new BadRequestException("Claim description is required.");
        }
        BigDecimal amount = requirePositiveMoney(request.amount());

        String inspectionId = null;
        if (request.inspectionId() != null && !request.inspectionId().isBlank()) {
            Inspection inspection = inspectionRepository.findById(request.inspectionId().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Inspection not found."));
            if (!rental.propertyId().equals(inspection.propertyId())
                    || !rental.id().equals(inspection.rentalId())) {
                throw new BadRequestException("Selected inspection does not belong to this rental and property.");
            }
            inspectionId = inspection.id();
        }

        List<String> evidenceIds = validateEvidenceIds(request.evidenceIds(), rental.propertyId(), inspectionId);

        BigDecimal alreadyClaimed = getClaimedTotalForRental(rental.id(), null);
        BigDecimal depositLimit = normalizeNonNegative(rental.securityDeposit());
        if (alreadyClaimed.add(amount).compareTo(depositLimit) > 0) {
            BigDecimal remaining = depositLimit.subtract(alreadyClaimed).max(ZERO);
            throw new ConflictException(
                    "Claim exceeds remaining deposit balance ($" + remaining.toPlainString() + " available).");
        }

        String actorName = resolveActorName(actor);
        Instant now = Instant.now();
        String note = evidenceIds.isEmpty() ? null : "Attached " + evidenceIds.size() + " evidence item(s).";

        DepositClaim claim = new DepositClaim(
                "dc-" + UUID.randomUUID(),
                rental.id(),
                rental.propertyId(),
                rental.propertyName(),
                rental.unitNumber(),
                rental.tenantId(),
                rental.tenantName(),
                rental.ownerId(),
                request.roomCategory(),
                title,
                description,
                amount,
                DepositClaimStatus.PROPOSED,
                evidenceIds,
                inspectionId,
                null,
                actor.id(),
                actorName,
                List.of(new DepositClaimEvent(
                        "dce-" + UUID.randomUUID(),
                        "Claim created ($" + amount.toPlainString() + ")",
                        actorName,
                        actor.role(),
                        note,
                        now
                )),
                now,
                now
        );

        DepositClaim saved = claimRepository.save(claim);
        recordAudit(actor.id(), actorName, actor.role(),
                "Created deposit claim \"" + saved.title() + "\" ($" + saved.amount().toPlainString() + ")",
                saved.id());
        notifyParticipants(saved.propertyId(), saved.ownerId(), saved.tenantId(), actor,
                "New Deposit Claim Proposed",
                saved.title() + " ($" + saved.amount().toPlainString() + ") for "
                        + saved.propertyName() + " (" + saved.unitNumber() + ").",
                saved.id());

        return DepositClaimDto.from(saved);
    }

    public DepositClaimDto update(String id, UpdateDepositClaimRequest request, AuthenticatedUser actor) {
        requireManagerialRole(actor, "You do not have permission to edit deposit claims.");

        DepositClaim existing = requireClaim(id);
        requireCanManageProperty(existing.propertyId(), existing.ownerId(), actor);
        if (existing.status() == DepositClaimStatus.SETTLED) {
            throw new ConflictException("Settled deposit claims cannot be edited.");
        }

        String nextTitle = existing.title();
        if (request.title() != null) {
            String cleaned = TextSanitizer.sanitize(request.title(), 120);
            if (cleaned.isBlank()) {
                throw new BadRequestException("Claim title cannot be blank.");
            }
            nextTitle = cleaned;
        }

        String nextDescription = existing.description();
        if (request.description() != null) {
            String cleaned = TextSanitizer.sanitize(request.description(), 600);
            if (cleaned.isBlank()) {
                throw new BadRequestException("Claim description cannot be blank.");
            }
            nextDescription = cleaned;
        }

        BigDecimal nextAmount = request.amount() != null
                ? requirePositiveMoney(request.amount())
                : existing.amount();

        Rental rental = requireRental(existing.rentalId());
        if (existing.status() != DepositClaimStatus.REJECTED) {
            BigDecimal otherClaimed = getClaimedTotalForRental(existing.rentalId(), existing.id());
            BigDecimal depositLimit = normalizeNonNegative(rental.securityDeposit());
            if (otherClaimed.add(nextAmount).compareTo(depositLimit) > 0) {
                BigDecimal remaining = depositLimit.subtract(otherClaimed).max(ZERO);
                throw new ConflictException(
                        "Updated amount exceeds remaining deposit balance ($" + remaining.toPlainString() + " available).");
            }
        }

        List<String> nextEvidenceIds = request.evidenceIds() != null
                ? validateEvidenceIds(request.evidenceIds(), existing.propertyId(), existing.inspectionId())
                : existing.evidenceIds();

        String actorName = resolveActorName(actor);
        Instant now = Instant.now();
        List<DepositClaimEvent> history = new ArrayList<>(existing.history());
        history.add(new DepositClaimEvent(
                "dce-" + UUID.randomUUID(),
                "Claim updated ($" + nextAmount.toPlainString() + ")",
                actorName,
                actor.role(),
                null,
                now
        ));

        DepositClaim updated = new DepositClaim(
                existing.id(),
                existing.rentalId(),
                existing.propertyId(),
                existing.propertyName(),
                existing.unitNumber(),
                existing.tenantId(),
                existing.tenantName(),
                existing.ownerId(),
                request.roomCategory() != null ? request.roomCategory() : existing.roomCategory(),
                nextTitle,
                nextDescription,
                nextAmount,
                existing.status(),
                nextEvidenceIds,
                existing.inspectionId(),
                existing.tenantResponse(),
                existing.createdById(),
                existing.createdByName(),
                List.copyOf(history),
                existing.createdAt(),
                now
        );

        DepositClaim saved = claimRepository.save(updated);
        recordAudit(actor.id(), actorName, actor.role(),
                "Updated deposit claim \"" + saved.title() + "\"",
                saved.id());

        return DepositClaimDto.from(saved);
    }

    public DepositClaimDto respondAsTenant(String id, TenantClaimResponseRequest request, AuthenticatedUser actor) {
        if (actor.role() != UserRole.TENANT) {
            throw new ForbiddenException("Only Tenants can submit a tenant response on a deposit claim.");
        }

        DepositClaim existing = requireClaim(id);
        if (!actor.id().equals(existing.tenantId())) {
            throw new ForbiddenException("You can only respond to claims linked to your own rental.");
        }
        if (existing.status() == DepositClaimStatus.SETTLED || existing.status() == DepositClaimStatus.REJECTED) {
            throw new ConflictException("This claim is already closed.");
        }

        DepositClaimStatus decision = request.decision();
        if (decision != DepositClaimStatus.APPROVED && decision != DepositClaimStatus.DISPUTED) {
            throw new BadRequestException("Tenant decision must be Approved or Disputed.");
        }

        String cleanNote = TextSanitizer.sanitize(request.note(), 500);
        if (decision == DepositClaimStatus.DISPUTED && cleanNote.isBlank()) {
            throw new BadRequestException("Please provide a reason when disputing a deposit claim.");
        }

        String actorName = resolveActorName(actor);
        Instant now = Instant.now();
        String responseText = cleanNote.isBlank() ? "Accepted by tenant." : cleanNote;
        String action = decision == DepositClaimStatus.DISPUTED
                ? "Tenant disputed claim"
                : "Tenant accepted claim";

        List<DepositClaimEvent> history = new ArrayList<>(existing.history());
        history.add(new DepositClaimEvent(
                "dce-" + UUID.randomUUID(),
                action,
                actorName,
                actor.role(),
                cleanNote.isBlank() ? null : cleanNote,
                now
        ));

        DepositClaim updated = new DepositClaim(
                existing.id(),
                existing.rentalId(),
                existing.propertyId(),
                existing.propertyName(),
                existing.unitNumber(),
                existing.tenantId(),
                existing.tenantName(),
                existing.ownerId(),
                existing.roomCategory(),
                existing.title(),
                existing.description(),
                existing.amount(),
                decision,
                existing.evidenceIds(),
                existing.inspectionId(),
                responseText,
                existing.createdById(),
                existing.createdByName(),
                List.copyOf(history),
                existing.createdAt(),
                now
        );

        DepositClaim saved = claimRepository.save(updated);
        recordAudit(actor.id(), actorName, actor.role(),
                "Tenant " + decision.getValue().toLowerCase(Locale.ROOT) + " deposit claim \"" + saved.title() + "\"",
                saved.id());
        notifyParticipants(saved.propertyId(), saved.ownerId(), saved.tenantId(), actor,
                "Deposit Claim " + decision.getValue(),
                actorName + " marked \"" + saved.title() + "\" as " + decision.getValue() + ".",
                saved.id());

        return DepositClaimDto.from(saved);
    }

    public DepositClaimDto updateStatus(String id, UpdateClaimStatusRequest request, AuthenticatedUser actor) {
        requireManagerialRole(actor, "Only Owners, Managers, or Admins can update claim status.");

        DepositClaim existing = requireClaim(id);
        requireCanManageProperty(existing.propertyId(), existing.ownerId(), actor);
        if (existing.status() == DepositClaimStatus.SETTLED) {
            throw new ConflictException("Settled claims cannot be modified.");
        }

        DepositClaimStatus nextStatus = request.status();
        if (nextStatus == DepositClaimStatus.PROPOSED) {
            throw new BadRequestException("Cannot transition a deposit claim back to Proposed.");
        }

        // Guard against re-activating a REJECTED claim if it would exceed the deposit ceiling.
        if (existing.status() == DepositClaimStatus.REJECTED && nextStatus != DepositClaimStatus.REJECTED) {
            Rental rental = requireRental(existing.rentalId());
            BigDecimal otherClaimed = getClaimedTotalForRental(existing.rentalId(), existing.id());
            BigDecimal depositLimit = normalizeNonNegative(rental.securityDeposit());
            if (otherClaimed.add(existing.amount()).compareTo(depositLimit) > 0) {
                throw new ConflictException("Re-activating this claim exceeds the rental's security deposit.");
            }
        }

        String cleanNote = TextSanitizer.sanitize(request.note(), 500);
        String actorName = resolveActorName(actor);
        Instant now = Instant.now();
        List<DepositClaimEvent> history = new ArrayList<>(existing.history());
        history.add(new DepositClaimEvent(
                "dce-" + UUID.randomUUID(),
                "Status changed to " + nextStatus.getValue(),
                actorName,
                actor.role(),
                cleanNote.isBlank() ? null : cleanNote,
                now
        ));

        DepositClaim updated = new DepositClaim(
                existing.id(),
                existing.rentalId(),
                existing.propertyId(),
                existing.propertyName(),
                existing.unitNumber(),
                existing.tenantId(),
                existing.tenantName(),
                existing.ownerId(),
                existing.roomCategory(),
                existing.title(),
                existing.description(),
                existing.amount(),
                nextStatus,
                existing.evidenceIds(),
                existing.inspectionId(),
                existing.tenantResponse(),
                existing.createdById(),
                existing.createdByName(),
                List.copyOf(history),
                existing.createdAt(),
                now
        );

        DepositClaim saved = claimRepository.save(updated);
        recordAudit(actor.id(), actorName, actor.role(),
                "Updated deposit claim \"" + saved.title() + "\" to " + nextStatus.getValue(),
                saved.id());
        notifyParticipants(saved.propertyId(), saved.ownerId(), saved.tenantId(), actor,
                "Deposit Claim " + nextStatus.getValue(),
                "\"" + saved.title() + "\" (" + saved.propertyName() + ") is now " + nextStatus.getValue() + ".",
                saved.id());

        return DepositClaimDto.from(saved);
    }

    public void delete(String id, AuthenticatedUser actor) {
        requireManagerialRole(actor, "Only Owners, Managers, or Admins can delete deposit claims.");

        DepositClaim existing = requireClaim(id);
        requireCanManageProperty(existing.propertyId(), existing.ownerId(), actor);
        if (existing.status() == DepositClaimStatus.SETTLED) {
            throw new ConflictException("Settled deposit claims cannot be deleted.");
        }

        claimRepository.deleteById(existing.id());
        String actorName = resolveActorName(actor);
        recordAudit(actor.id(), actorName, actor.role(),
                "Deleted deposit claim \"" + existing.title() + "\"",
                existing.id());
    }

    private BigDecimal getClaimedTotalForRental(String rentalId, String excludeClaimId) {
        return claimRepository.findByRentalId(rentalId).stream()
                .filter(c -> c.status() != DepositClaimStatus.REJECTED)
                .filter(c -> excludeClaimId == null || !excludeClaimId.equals(c.id()))
                .map(DepositClaim::amount)
                .map(this::normalizeMoney)
                .reduce(ZERO, BigDecimal::add);
    }

    private List<String> validateEvidenceIds(List<String> rawIds, String propertyId, String inspectionId) {
        if (rawIds == null || rawIds.isEmpty()) {
            return List.of();
        }
        if (rawIds.size() > MAX_EVIDENCE_REFS) {
            throw new BadRequestException("Too many evidence references (maximum " + MAX_EVIDENCE_REFS + ").");
        }
        Set<String> cleaned = new LinkedHashSet<>();
        for (String raw : rawIds) {
            if (raw == null || raw.isBlank()) {
                throw new BadRequestException("Evidence ID cannot be blank.");
            }
            String trimmed = raw.trim();
            if (trimmed.toLowerCase(Locale.ROOT).startsWith("data:") || trimmed.length() > 120) {
                throw new BadRequestException("Invalid evidence reference; Base64 data URLs are not permitted.");
            }
            EvidenceItem item = evidenceRepository.findById(trimmed)
                    .orElseThrow(() -> new ResourceNotFoundException("Evidence item not found: " + trimmed));
            if (!propertyId.equals(item.propertyId())) {
                throw new BadRequestException("Evidence item does not belong to this property.");
            }
            if (inspectionId != null && !inspectionId.equals(item.inspectionId())) {
                throw new BadRequestException("Evidence item does not belong to the linked inspection.");
            }
            cleaned.add(item.id());
        }
        return List.copyOf(cleaned);
    }

    private void requireManagerialRole(AuthenticatedUser actor, String message) {
        if (actor.role() != UserRole.OWNER && actor.role() != UserRole.MANAGER && actor.role() != UserRole.ADMIN) {
            throw new ForbiddenException(message);
        }
    }

    private void requireCanAccessClaim(DepositClaim claim, AuthenticatedUser actor) {
        if (!canAccessClaim(claim, actor)) {
            throw new ForbiddenException("You do not have permission to access this deposit claim.");
        }
    }

    private boolean canAccessClaim(DepositClaim claim, AuthenticatedUser actor) {
        return switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(claim.ownerId());
            case MANAGER -> isCurrentPropertyManager(claim.propertyId(), actor);
            case TENANT -> actor.id().equals(claim.tenantId());
        };
    }

    private void requireCanAccessRental(Rental rental, AuthenticatedUser actor) {
        boolean allowed = switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(rental.ownerId());
            case MANAGER -> isCurrentPropertyManager(rental.propertyId(), actor);
            case TENANT -> actor.id().equals(rental.tenantId());
        };
        if (!allowed) {
            throw new ForbiddenException("You do not have permission to access this rental's deposit summary.");
        }
    }

    private void requireCanManageProperty(String propertyId, String ownerId, AuthenticatedUser actor) {
        boolean allowed = switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(ownerId);
            case MANAGER -> isCurrentPropertyManager(propertyId, actor);
            case TENANT -> false;
        };
        if (!allowed) {
            throw new ForbiddenException("You do not have permission to manage deposit claims for this property.");
        }
    }

    private boolean isCurrentPropertyManager(String propertyId, AuthenticatedUser actor) {
        return propertyRepository.findById(propertyId)
                .map(Property::managerId)
                .filter(managerId -> managerId != null && actor.id().equals(managerId))
                .isPresent();
    }

    private void notifyParticipants(
            String propertyId,
            String ownerId,
            String tenantId,
            AuthenticatedUser actor,
            String title,
            String message,
            String entityId) {
        if (notificationService == null) {
            return;
        }
        Set<String> recipients = new LinkedHashSet<>();
        addIfPresent(recipients, tenantId);
        addIfPresent(recipients, ownerId);
        String currentManagerId = propertyRepository.findById(propertyId)
                .map(Property::managerId)
                .orElse(null);
        addIfPresent(recipients, currentManagerId);
        recipients.remove(actor.id());
        recipients.forEach(userId ->
                notificationService.push(userId, NotificationType.DEPOSIT, title, message, "/deposit-protection", entityId));
    }

    private void addIfPresent(Set<String> recipients, String userId) {
        if (userId != null && !userId.isBlank()) {
            recipients.add(userId);
        }
    }

    private void recordAudit(String actorId, String actorName, UserRole actorRole, String action, String entityId) {
        if (auditLogService != null) {
            auditLogService.record(actorId, actorName, actorRole, action, AuditEntityType.DEPOSIT, entityId);
        }
    }

    private DepositClaim requireClaim(String id) {
        return claimRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Deposit claim not found."));
    }

    private Rental requireRental(String rentalId) {
        return rentalRepository.findById(rentalId)
                .orElseThrow(() -> new ResourceNotFoundException("Rental not found."));
    }

    private BigDecimal requirePositiveMoney(BigDecimal raw) {
        if (raw == null) {
            throw new BadRequestException("Deduction amount is required.");
        }
        BigDecimal scaled = normalizeMoney(raw);
        if (scaled.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Deduction amount must be greater than zero.");
        }
        return scaled;
    }

    private BigDecimal normalizeNonNegative(BigDecimal raw) {
        BigDecimal scaled = normalizeMoney(raw);
        return scaled.compareTo(BigDecimal.ZERO) < 0 ? ZERO : scaled;
    }

    private BigDecimal normalizeMoney(BigDecimal raw) {
        return raw == null ? ZERO : raw.setScale(2, RoundingMode.HALF_UP);
    }

    private String resolveActorName(AuthenticatedUser actor) {
        return userRepository.findById(actor.id())
                .map(User::name)
                .filter(name -> name != null && !name.isBlank())
                .orElse(actor.email());
    }
}
