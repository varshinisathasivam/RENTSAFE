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
import com.rentsafe.deposit.dto.AddDeductionRequest;
import com.rentsafe.deposit.dto.CreateSettlementRequest;
import com.rentsafe.deposit.dto.DepositSettlementDto;
import com.rentsafe.deposit.dto.OwnerDisputeResponseRequest;
import com.rentsafe.deposit.dto.ResolveDeductionRequest;
import com.rentsafe.deposit.dto.SettlementTotalsDto;
import com.rentsafe.deposit.dto.TenantDeductionResponseRequest;
import com.rentsafe.deposit.dto.UpdateDeductionRequest;
import com.rentsafe.deposit.model.DeductionStatus;
import com.rentsafe.deposit.model.DepositSettlement;
import com.rentsafe.deposit.model.ResolvedOutcome;
import com.rentsafe.deposit.model.SettlementDeduction;
import com.rentsafe.deposit.model.SettlementHistoryEvent;
import com.rentsafe.deposit.model.SettlementStatus;
import com.rentsafe.deposit.repository.DepositSettlementRepository;
import com.rentsafe.evidence.model.EvidenceItem;
import com.rentsafe.evidence.repository.EvidenceRepository;
import com.rentsafe.notification.model.NotificationType;
import com.rentsafe.notification.service.NotificationService;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.repository.PropertyRepository;
import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalAgreement;
import com.rentsafe.rental.repository.RentalAgreementRepository;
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
 * Move-out deposit settlement and deduction dispute service.
 * <p>
 * Records are flagged {@code isDemoRecord = true}; actual refund payment execution and PDF generation
 * are out of scope for Phase 9. Reporting layers must never sum {@link SettlementDeduction} amounts
 * together with {@code DepositClaim} amounts for the same rental.
 */
@Service
public class DepositSettlementService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_EVIDENCE_REFS = 50;
    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final DepositSettlementRepository settlementRepository;
    private final RentalRepository rentalRepository;
    private final RentalAgreementRepository agreementRepository;
    private final PropertyRepository propertyRepository;
    private final EvidenceRepository evidenceRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;

    public DepositSettlementService(
            DepositSettlementRepository settlementRepository,
            RentalRepository rentalRepository,
            RentalAgreementRepository agreementRepository,
            PropertyRepository propertyRepository,
            EvidenceRepository evidenceRepository,
            UserRepository userRepository,
            NotificationService notificationService,
            AuditLogService auditLogService) {
        this.settlementRepository = settlementRepository;
        this.rentalRepository = rentalRepository;
        this.agreementRepository = agreementRepository;
        this.propertyRepository = propertyRepository;
        this.evidenceRepository = evidenceRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
    }

    public PagedResponse<DepositSettlementDto> list(
            String rentalId,
            String propertyId,
            SettlementStatus status,
            int page,
            int size,
            AuthenticatedUser actor) {

        int safePage = Math.max(0, page);
        int safeSize = size <= 0 ? DEFAULT_PAGE_SIZE : Math.min(size, MAX_PAGE_SIZE);

        List<DepositSettlementDto> filtered = settlementRepository.findAll().stream()
                .filter(s -> canAccessSettlement(s, actor))
                .filter(s -> rentalId == null || rentalId.isBlank() || s.rentalId().equals(rentalId.trim()))
                .filter(s -> propertyId == null || propertyId.isBlank() || s.propertyId().equals(propertyId.trim()))
                .filter(s -> status == null || s.status() == status)
                .sorted(Comparator.comparing(DepositSettlement::updatedAt).reversed())
                .map(s -> DepositSettlementDto.from(s, calculateTotals(s)))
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

    public DepositSettlementDto getById(String id, AuthenticatedUser actor) {
        DepositSettlement settlement = requireSettlement(id);
        requireCanAccessSettlement(settlement, actor);
        return DepositSettlementDto.from(settlement, calculateTotals(settlement));
    }

    public DepositSettlementDto create(CreateSettlementRequest request, AuthenticatedUser actor) {
        requireManagerialRole(actor, "Only Owners, Managers, or Admins can create deposit settlements.");

        Rental rental = requireRental(request.rentalId());
        requireCanManageProperty(rental.propertyId(), rental.ownerId(), actor);

        BigDecimal securityDeposit = normalizeMoney(rental.securityDeposit());
        if (securityDeposit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Rental security deposit must be greater than zero to create a settlement.");
        }

        boolean hasActiveSettlement = settlementRepository.findByRentalId(rental.id()).stream()
                .anyMatch(s -> s.status() != SettlementStatus.FINALIZED);
        if (hasActiveSettlement) {
            throw new ConflictException("An active (non-finalized) settlement already exists for this rental.");
        }

        String agreementId = null;
        String agreementTitle = null;
        if (request.agreementId() != null && !request.agreementId().isBlank()) {
            RentalAgreement agreement = agreementRepository.findById(request.agreementId().trim())
                    .orElseThrow(() -> new ResourceNotFoundException("Rental agreement not found."));
            if (!rental.propertyId().equals(agreement.propertyId())
                    || !rental.tenantId().equals(agreement.tenantId())) {
                throw new BadRequestException("Selected agreement does not match the rental property and tenant.");
            }
            agreementId = agreement.id();
            agreementTitle = agreement.title();
        }

        String ownerName = userRepository.findById(rental.ownerId())
                .map(User::name)
                .filter(n -> n != null && !n.isBlank())
                .orElse(rental.ownerId());
        String actorName = resolveActorName(actor);
        String cleanNotes = TextSanitizer.sanitize(request.notes(), 600);
        Instant now = Instant.now();

        DepositSettlement settlement = new DepositSettlement(
                "set-" + UUID.randomUUID(),
                rental.id(),
                rental.propertyId(),
                rental.propertyName(),
                rental.unitNumber(),
                agreementId,
                agreementTitle,
                rental.tenantId(),
                rental.tenantName(),
                rental.ownerId(),
                ownerName,
                securityDeposit,
                request.moveOutDate(),
                cleanNotes,
                List.of(),
                SettlementStatus.DRAFT,
                List.of(new SettlementHistoryEvent(
                        "sh-" + UUID.randomUUID(),
                        "Settlement created",
                        actorName,
                        actor.role(),
                        null,
                        now
                )),
                true,
                now,
                now
        );

        DepositSettlement saved = settlementRepository.save(settlement);
        recordAudit(actor.id(), actorName, actor.role(),
                "Created deposit settlement for " + saved.propertyName() + " (" + saved.unitNumber() + ")",
                saved.id());

        return DepositSettlementDto.from(saved, calculateTotals(saved));
    }

    public DepositSettlementDto addDeduction(String settlementId, AddDeductionRequest request, AuthenticatedUser actor) {
        requireManagerialRole(actor, "Only Owners, Managers, or Admins can add deductions.");

        DepositSettlement existing = requireSettlement(settlementId);
        requireCanManageProperty(existing.propertyId(), existing.ownerId(), actor);
        requireNotFinalized(existing);

        String title = TextSanitizer.sanitize(request.title(), 120);
        String description = TextSanitizer.sanitize(request.description(), 500);
        if (title.isBlank() || description.isBlank()) {
            throw new BadRequestException("Deduction title and description are required.");
        }
        BigDecimal amount = requirePositiveMoney(request.amount());
        SettlementTotalsDto totals = calculateTotals(existing);
        if (totals.totalDeductions().add(amount).compareTo(existing.securityDeposit()) > 0) {
            throw new ConflictException(
                    "Deduction exceeds remaining refundable deposit ($" + totals.refundableAmount().toPlainString() + ").");
        }

        List<String> evidenceIds = validateEvidenceIds(request.evidenceIds(), existing.propertyId());
        String actorName = resolveActorName(actor);
        Instant now = Instant.now();

        SettlementDeduction deduction = new SettlementDeduction(
                "ded-" + UUID.randomUUID(),
                title,
                request.category(),
                description,
                amount,
                evidenceIds,
                DeductionStatus.PENDING_REVIEW,
                null,
                List.of(),
                null,
                null,
                List.of(new SettlementHistoryEvent(
                        "sh-" + UUID.randomUUID(),
                        "Deduction added ($" + amount.toPlainString() + ")",
                        actorName,
                        actor.role(),
                        null,
                        now
                ))
        );

        List<SettlementDeduction> nextDeductions = new ArrayList<>(existing.deductions());
        nextDeductions.add(deduction);
        List<SettlementHistoryEvent> nextHistory = new ArrayList<>(existing.history());
        nextHistory.add(new SettlementHistoryEvent(
                "sh-" + UUID.randomUUID(),
                "Added deduction \"" + title + "\" ($" + amount.toPlainString() + ")",
                actorName,
                actor.role(),
                null,
                now
        ));

        DepositSettlement saved = settlementRepository.save(copyWith(existing, nextDeductions, existing.status(), nextHistory, now));
        recordAudit(actor.id(), actorName, actor.role(),
                "Added deduction \"" + title + "\" ($" + amount.toPlainString() + ") to settlement",
                saved.id());

        return DepositSettlementDto.from(saved, calculateTotals(saved));
    }

    public DepositSettlementDto updateDeduction(
            String settlementId,
            String deductionId,
            UpdateDeductionRequest request,
            AuthenticatedUser actor) {
        requireManagerialRole(actor, "Only Owners, Managers, or Admins can edit deductions.");

        DepositSettlement existing = requireSettlement(settlementId);
        requireCanManageProperty(existing.propertyId(), existing.ownerId(), actor);
        requireNotFinalized(existing);

        int idx = findDeductionIndex(existing, deductionId);
        SettlementDeduction target = existing.deductions().get(idx);

        String nextTitle = target.title();
        if (request.title() != null) {
            String cleaned = TextSanitizer.sanitize(request.title(), 120);
            if (cleaned.isBlank()) {
                throw new BadRequestException("Deduction title cannot be blank.");
            }
            nextTitle = cleaned;
        }
        String nextDescription = target.description();
        if (request.description() != null) {
            String cleaned = TextSanitizer.sanitize(request.description(), 500);
            if (cleaned.isBlank()) {
                throw new BadRequestException("Deduction description cannot be blank.");
            }
            nextDescription = cleaned;
        }

        BigDecimal nextAmount = request.amount() != null
                ? requirePositiveMoney(request.amount())
                : target.amount();

        BigDecimal otherSum = ZERO;
        for (int i = 0; i < existing.deductions().size(); i++) {
            if (i != idx) {
                otherSum = otherSum.add(normalizeMoney(existing.deductions().get(i).amount()));
            }
        }
        if (otherSum.add(nextAmount).compareTo(existing.securityDeposit()) > 0) {
            throw new ConflictException("Total deductions cannot exceed the security deposit.");
        }

        List<String> nextEvidenceIds = request.evidenceIds() != null
                ? validateEvidenceIds(request.evidenceIds(), existing.propertyId())
                : target.evidenceIds();

        String actorName = resolveActorName(actor);
        Instant now = Instant.now();
        List<SettlementHistoryEvent> dedHistory = new ArrayList<>(target.history());
        dedHistory.add(new SettlementHistoryEvent(
                "sh-" + UUID.randomUUID(),
                "Deduction updated ($" + nextAmount.toPlainString() + ")",
                actorName,
                actor.role(),
                null,
                now
        ));

        SettlementDeduction updatedDed = new SettlementDeduction(
                target.id(),
                nextTitle,
                request.category() != null ? request.category() : target.category(),
                nextDescription,
                nextAmount,
                nextEvidenceIds,
                target.status(),
                target.disputeReason(),
                target.tenantEvidenceIds(),
                target.ownerResponse(),
                target.resolvedOutcome(),
                List.copyOf(dedHistory)
        );

        List<SettlementDeduction> nextDeductions = new ArrayList<>(existing.deductions());
        nextDeductions.set(idx, updatedDed);
        DepositSettlement saved = settlementRepository.save(copyWith(existing, nextDeductions, existing.status(), existing.history(), now));
        recordAudit(actor.id(), actorName, actor.role(),
                "Updated deduction \"" + updatedDed.title() + "\" in settlement",
                saved.id());

        return DepositSettlementDto.from(saved, calculateTotals(saved));
    }

    public DepositSettlementDto removeDeduction(String settlementId, String deductionId, AuthenticatedUser actor) {
        requireManagerialRole(actor, "Only Owners, Managers, or Admins can remove deductions.");

        DepositSettlement existing = requireSettlement(settlementId);
        requireCanManageProperty(existing.propertyId(), existing.ownerId(), actor);
        requireNotFinalized(existing);

        int idx = findDeductionIndex(existing, deductionId);
        SettlementDeduction target = existing.deductions().get(idx);

        List<SettlementDeduction> nextDeductions = new ArrayList<>(existing.deductions());
        nextDeductions.remove(idx);

        String actorName = resolveActorName(actor);
        Instant now = Instant.now();
        List<SettlementHistoryEvent> nextHistory = new ArrayList<>(existing.history());
        nextHistory.add(new SettlementHistoryEvent(
                "sh-" + UUID.randomUUID(),
                "Removed deduction \"" + target.title() + "\"",
                actorName,
                actor.role(),
                null,
                now
        ));

        SettlementStatus nextStatus = deriveStatus(existing.status(), nextDeductions);
        DepositSettlement saved = settlementRepository.save(copyWith(existing, nextDeductions, nextStatus, nextHistory, now));
        recordAudit(actor.id(), actorName, actor.role(),
                "Removed deduction \"" + target.title() + "\" from settlement",
                saved.id());

        return DepositSettlementDto.from(saved, calculateTotals(saved));
    }

    public DepositSettlementDto submitForReview(String settlementId, AuthenticatedUser actor) {
        requireManagerialRole(actor, "Only Owners, Managers, or Admins can submit settlements for review.");

        DepositSettlement existing = requireSettlement(settlementId);
        requireCanManageProperty(existing.propertyId(), existing.ownerId(), actor);
        if (existing.status() != SettlementStatus.DRAFT) {
            throw new ConflictException("Only Draft settlements can be submitted for tenant review.");
        }

        String actorName = resolveActorName(actor);
        Instant now = Instant.now();
        List<SettlementHistoryEvent> nextHistory = new ArrayList<>(existing.history());
        nextHistory.add(new SettlementHistoryEvent(
                "sh-" + UUID.randomUUID(),
                "Submitted for tenant review",
                actorName,
                actor.role(),
                null,
                now
        ));

        DepositSettlement saved = settlementRepository.save(
                copyWith(existing, existing.deductions(), SettlementStatus.PENDING_TENANT_REVIEW, nextHistory, now));
        recordAudit(actor.id(), actorName, actor.role(),
                "Submitted deposit settlement for tenant review (" + saved.propertyName() + ")",
                saved.id());
        notifyParticipants(saved.propertyId(), saved.ownerId(), saved.tenantId(), actor,
                "Deposit Settlement Ready for Review",
                saved.propertyName() + " (" + saved.unitNumber() + ") settlement awaits your review.",
                saved.id());

        return DepositSettlementDto.from(saved, calculateTotals(saved));
    }

    public DepositSettlementDto tenantRespondDeduction(
            String settlementId,
            String deductionId,
            TenantDeductionResponseRequest request,
            AuthenticatedUser actor) {
        if (actor.role() != UserRole.TENANT) {
            throw new ForbiddenException("Only the assigned Tenant can accept or dispute deductions.");
        }

        DepositSettlement existing = requireSettlement(settlementId);
        if (!actor.id().equals(existing.tenantId())) {
            throw new ForbiddenException("Access denied for this settlement.");
        }
        requireNotFinalized(existing);
        if (existing.status() == SettlementStatus.DRAFT) {
            throw new ConflictException("Cannot respond to deductions while settlement is still in Draft.");
        }

        int idx = findDeductionIndex(existing, deductionId);
        SettlementDeduction target = existing.deductions().get(idx);
        if (target.status() == DeductionStatus.RESOLVED) {
            throw new ConflictException("Resolved deductions cannot be modified by tenant response.");
        }

        DeductionStatus decision = request.decision();
        if (decision != DeductionStatus.ACCEPTED && decision != DeductionStatus.DISPUTED) {
            throw new BadRequestException("Tenant decision must be Accepted or Disputed.");
        }

        String cleanReason = TextSanitizer.sanitize(request.reason(), 500);
        if (decision == DeductionStatus.DISPUTED && cleanReason.isBlank()) {
            throw new BadRequestException("A reason is required when disputing a deduction.");
        }
        List<String> tenantEvidenceIds = request.tenantEvidenceIds() != null
                ? validateEvidenceIds(request.tenantEvidenceIds(), existing.propertyId())
                : target.tenantEvidenceIds();

        String actorName = resolveActorName(actor);
        Instant now = Instant.now();
        List<SettlementHistoryEvent> dedHistory = new ArrayList<>(target.history());
        dedHistory.add(new SettlementHistoryEvent(
                "sh-" + UUID.randomUUID(),
                decision == DeductionStatus.ACCEPTED ? "Tenant accepted deduction" : "Tenant disputed deduction",
                actorName,
                actor.role(),
                cleanReason.isBlank() ? null : cleanReason,
                now
        ));

        SettlementDeduction updatedDed = new SettlementDeduction(
                target.id(),
                target.title(),
                target.category(),
                target.description(),
                target.amount(),
                target.evidenceIds(),
                decision,
                decision == DeductionStatus.DISPUTED ? cleanReason : target.disputeReason(),
                tenantEvidenceIds,
                target.ownerResponse(),
                target.resolvedOutcome(),
                List.copyOf(dedHistory)
        );

        List<SettlementDeduction> nextDeductions = new ArrayList<>(existing.deductions());
        nextDeductions.set(idx, updatedDed);
        SettlementStatus nextStatus = deriveStatus(existing.status(), nextDeductions);

        DepositSettlement saved = settlementRepository.save(copyWith(existing, nextDeductions, nextStatus, existing.history(), now));
        recordAudit(actor.id(), actorName, actor.role(),
                "Tenant " + decision.getValue().toLowerCase(Locale.ROOT) + " deduction \"" + target.title() + "\"",
                saved.id());
        notifyParticipants(saved.propertyId(), saved.ownerId(), saved.tenantId(), actor,
                "Deduction " + decision.getValue(),
                actorName + " " + decision.getValue().toLowerCase(Locale.ROOT) + " \"" + target.title()
                        + "\" (" + saved.propertyName() + ").",
                saved.id());

        return DepositSettlementDto.from(saved, calculateTotals(saved));
    }

    public DepositSettlementDto ownerRespondDispute(
            String settlementId,
            String deductionId,
            OwnerDisputeResponseRequest request,
            AuthenticatedUser actor) {
        requireManagerialRole(actor, "Only Owners, Managers, or Admins can respond to disputes.");

        DepositSettlement existing = requireSettlement(settlementId);
        requireCanManageProperty(existing.propertyId(), existing.ownerId(), actor);
        requireNotFinalized(existing);

        int idx = findDeductionIndex(existing, deductionId);
        SettlementDeduction target = existing.deductions().get(idx);
        if (target.status() != DeductionStatus.DISPUTED && target.status() != DeductionStatus.OWNER_RESPONDED) {
            throw new ConflictException("Owner response is only allowed for disputed deductions.");
        }

        ResolvedOutcome outcome = request.outcome();
        String cleanResponse = TextSanitizer.sanitize(request.responseText(), 500);
        if (outcome == ResolvedOutcome.REJECTED_DISPUTE && cleanResponse.isBlank()) {
            throw new BadRequestException("Please provide an explanation when rejecting a dispute.");
        }

        BigDecimal nextAmount = outcome == ResolvedOutcome.ACCEPTED_DISPUTE ? ZERO : target.amount();
        DeductionStatus nextDedStatus = outcome == ResolvedOutcome.ACCEPTED_DISPUTE
                ? DeductionStatus.RESOLVED
                : DeductionStatus.OWNER_RESPONDED;
        String responseText = cleanResponse.isBlank() ? "Dispute accepted; deduction waived." : cleanResponse;
        String action = outcome == ResolvedOutcome.ACCEPTED_DISPUTE
                ? "Owner accepted dispute (deduction waived)"
                : "Owner rejected dispute";

        String actorName = resolveActorName(actor);
        Instant now = Instant.now();
        List<SettlementHistoryEvent> dedHistory = new ArrayList<>(target.history());
        dedHistory.add(new SettlementHistoryEvent(
                "sh-" + UUID.randomUUID(),
                action,
                actorName,
                actor.role(),
                cleanResponse.isBlank() ? null : cleanResponse,
                now
        ));

        SettlementDeduction updatedDed = new SettlementDeduction(
                target.id(),
                target.title(),
                target.category(),
                target.description(),
                nextAmount,
                target.evidenceIds(),
                nextDedStatus,
                target.disputeReason(),
                target.tenantEvidenceIds(),
                responseText,
                outcome,
                List.copyOf(dedHistory)
        );

        List<SettlementDeduction> nextDeductions = new ArrayList<>(existing.deductions());
        nextDeductions.set(idx, updatedDed);
        SettlementStatus nextStatus = deriveStatus(existing.status(), nextDeductions);

        DepositSettlement saved = settlementRepository.save(copyWith(existing, nextDeductions, nextStatus, existing.history(), now));
        recordAudit(actor.id(), actorName, actor.role(),
                action + " for \"" + target.title() + "\"",
                saved.id());
        notifyParticipants(saved.propertyId(), saved.ownerId(), saved.tenantId(), actor,
                outcome == ResolvedOutcome.ACCEPTED_DISPUTE ? "Dispute Accepted" : "Owner Responded to Dispute",
                actorName + " responded to \"" + target.title() + "\".",
                saved.id());

        return DepositSettlementDto.from(saved, calculateTotals(saved));
    }

    public DepositSettlementDto resolveDeduction(
            String settlementId,
            String deductionId,
            ResolveDeductionRequest request,
            AuthenticatedUser actor) {
        requireManagerialRole(actor, "Only Owners, Managers, or Admins can resolve disputes.");

        DepositSettlement existing = requireSettlement(settlementId);
        requireCanManageProperty(existing.propertyId(), existing.ownerId(), actor);
        requireNotFinalized(existing);

        int idx = findDeductionIndex(existing, deductionId);
        SettlementDeduction target = existing.deductions().get(idx);

        String cleanNote = request != null ? TextSanitizer.sanitize(request.note(), 400) : "";
        String actorName = resolveActorName(actor);
        Instant now = Instant.now();

        List<SettlementHistoryEvent> dedHistory = new ArrayList<>(target.history());
        dedHistory.add(new SettlementHistoryEvent(
                "sh-" + UUID.randomUUID(),
                "Dispute marked resolved",
                actorName,
                actor.role(),
                cleanNote.isBlank() ? null : cleanNote,
                now
        ));

        SettlementDeduction updatedDed = new SettlementDeduction(
                target.id(),
                target.title(),
                target.category(),
                target.description(),
                target.amount(),
                target.evidenceIds(),
                DeductionStatus.RESOLVED,
                target.disputeReason(),
                target.tenantEvidenceIds(),
                target.ownerResponse(),
                target.resolvedOutcome(),
                List.copyOf(dedHistory)
        );

        List<SettlementDeduction> nextDeductions = new ArrayList<>(existing.deductions());
        nextDeductions.set(idx, updatedDed);
        SettlementStatus nextStatus = deriveStatus(existing.status(), nextDeductions);

        DepositSettlement saved = settlementRepository.save(copyWith(existing, nextDeductions, nextStatus, existing.history(), now));
        recordAudit(actor.id(), actorName, actor.role(),
                "Marked deduction \"" + target.title() + "\" as Resolved",
                saved.id());

        return DepositSettlementDto.from(saved, calculateTotals(saved));
    }

    public DepositSettlementDto finalizeSettlement(String settlementId, AuthenticatedUser actor) {
        requireManagerialRole(actor, "Only Owners, Managers, or Admins can finalize settlements.");

        DepositSettlement existing = requireSettlement(settlementId);
        requireCanManageProperty(existing.propertyId(), existing.ownerId(), actor);
        requireNotFinalized(existing);

        SettlementTotalsDto totals = calculateTotals(existing);
        if (totals.activeDisputes() > 0) {
            throw new ConflictException("Resolve all active disputes before finalizing the settlement.");
        }

        String actorName = resolveActorName(actor);
        Instant now = Instant.now();
        List<SettlementHistoryEvent> nextHistory = new ArrayList<>(existing.history());
        nextHistory.add(new SettlementHistoryEvent(
                "sh-" + UUID.randomUUID(),
                "Settlement finalized (Refundable: $" + totals.refundableAmount().toPlainString() + ")",
                actorName,
                actor.role(),
                null,
                now
        ));

        DepositSettlement saved = settlementRepository.save(
                copyWith(existing, existing.deductions(), SettlementStatus.FINALIZED, nextHistory, now));
        recordAudit(actor.id(), actorName, actor.role(),
                "Finalized deposit settlement for " + saved.propertyName() + " (Refundable: $"
                        + totals.refundableAmount().toPlainString() + ")",
                saved.id());
        notifyParticipants(saved.propertyId(), saved.ownerId(), saved.tenantId(), actor,
                "Deposit Settlement Finalized",
                "Settlement for " + saved.propertyName() + " (" + saved.unitNumber()
                        + ") is finalized. Refundable amount: $" + totals.refundableAmount().toPlainString() + ".",
                saved.id());

        return DepositSettlementDto.from(saved, calculateTotals(saved));
    }

    public SettlementTotalsDto calculateTotals(DepositSettlement settlement) {
        BigDecimal totalDeductions = ZERO;
        int pendingReviews = 0;
        int activeDisputes = 0;
        int resolvedDisputes = 0;

        for (SettlementDeduction d : settlement.deductions()) {
            BigDecimal amt = normalizeMoney(d.amount());
            if (amt.compareTo(BigDecimal.ZERO) > 0) {
                totalDeductions = totalDeductions.add(amt);
            }
            if (d.status() == DeductionStatus.PENDING_REVIEW) {
                pendingReviews++;
            } else if (d.status() == DeductionStatus.DISPUTED || d.status() == DeductionStatus.OWNER_RESPONDED) {
                activeDisputes++;
            } else if (d.status() == DeductionStatus.RESOLVED) {
                resolvedDisputes++;
            }
        }

        BigDecimal securityDeposit = normalizeMoney(settlement.securityDeposit()).max(ZERO);
        BigDecimal refundableAmount = securityDeposit.subtract(totalDeductions).max(ZERO);

        return new SettlementTotalsDto(
                securityDeposit,
                totalDeductions,
                refundableAmount,
                pendingReviews,
                activeDisputes,
                resolvedDisputes
        );
    }

    private SettlementStatus deriveStatus(SettlementStatus current, List<SettlementDeduction> deductions) {
        if (current == SettlementStatus.FINALIZED) {
            return SettlementStatus.FINALIZED;
        }
        if (current == SettlementStatus.DRAFT) {
            return SettlementStatus.DRAFT;
        }
        boolean hasOpenDispute = deductions.stream()
                .anyMatch(d -> d.status() == DeductionStatus.DISPUTED || d.status() == DeductionStatus.OWNER_RESPONDED);
        return hasOpenDispute ? SettlementStatus.IN_DISPUTE : SettlementStatus.PENDING_TENANT_REVIEW;
    }

    private DepositSettlement copyWith(
            DepositSettlement base,
            List<SettlementDeduction> deductions,
            SettlementStatus status,
            List<SettlementHistoryEvent> history,
            Instant updatedAt) {
        return new DepositSettlement(
                base.id(),
                base.rentalId(),
                base.propertyId(),
                base.propertyName(),
                base.unitNumber(),
                base.agreementId(),
                base.agreementTitle(),
                base.tenantId(),
                base.tenantName(),
                base.ownerId(),
                base.ownerName(),
                base.securityDeposit(),
                base.moveOutDate(),
                base.notes(),
                List.copyOf(deductions),
                status,
                List.copyOf(history),
                true,
                base.createdAt(),
                updatedAt
        );
    }

    private List<String> validateEvidenceIds(List<String> rawIds, String propertyId) {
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
            cleaned.add(item.id());
        }
        return List.copyOf(cleaned);
    }

    private int findDeductionIndex(DepositSettlement settlement, String deductionId) {
        for (int i = 0; i < settlement.deductions().size(); i++) {
            if (settlement.deductions().get(i).id().equals(deductionId)) {
                return i;
            }
        }
        throw new ResourceNotFoundException("Deduction not found.");
    }

    private void requireNotFinalized(DepositSettlement settlement) {
        if (settlement.status() == SettlementStatus.FINALIZED) {
            throw new ConflictException("Finalized settlements cannot be modified.");
        }
    }

    private void requireManagerialRole(AuthenticatedUser actor, String message) {
        if (actor.role() != UserRole.OWNER && actor.role() != UserRole.MANAGER && actor.role() != UserRole.ADMIN) {
            throw new ForbiddenException(message);
        }
    }

    private void requireCanAccessSettlement(DepositSettlement settlement, AuthenticatedUser actor) {
        if (!canAccessSettlement(settlement, actor)) {
            throw new ForbiddenException("You do not have permission to access this settlement.");
        }
    }

    private boolean canAccessSettlement(DepositSettlement settlement, AuthenticatedUser actor) {
        return switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(settlement.ownerId());
            case MANAGER -> isCurrentPropertyManager(settlement.propertyId(), actor);
            case TENANT -> actor.id().equals(settlement.tenantId());
        };
    }

    private void requireCanManageProperty(String propertyId, String ownerId, AuthenticatedUser actor) {
        boolean allowed = switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(ownerId);
            case MANAGER -> isCurrentPropertyManager(propertyId, actor);
            case TENANT -> false;
        };
        if (!allowed) {
            throw new ForbiddenException("You do not have permission to manage settlements for this property.");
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
                notificationService.push(userId, NotificationType.SETTLEMENT, title, message, "/settlements", entityId));
    }

    private void addIfPresent(Set<String> recipients, String userId) {
        if (userId != null && !userId.isBlank()) {
            recipients.add(userId);
        }
    }

    private void recordAudit(String actorId, String actorName, UserRole actorRole, String action, String entityId) {
        if (auditLogService != null) {
            auditLogService.record(actorId, actorName, actorRole, action, AuditEntityType.SETTLEMENT, entityId);
        }
    }

    private DepositSettlement requireSettlement(String id) {
        return settlementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Settlement not found."));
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
