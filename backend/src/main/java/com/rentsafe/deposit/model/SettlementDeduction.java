package com.rentsafe.deposit.model;

import java.math.BigDecimal;
import java.util.List;

/**
 * Line-item deduction within a {@link DepositSettlement}.
 * Links evidence via verified Phase 8 {@code evidenceIds} rather than Base64 data URLs.
 */
public record SettlementDeduction(
        String id,
        String title,
        DeductionCategory category,
        String description,
        BigDecimal amount,
        List<String> evidenceIds,
        DeductionStatus status,
        String disputeReason,
        List<String> tenantEvidenceIds,
        String ownerResponse,
        ResolvedOutcome resolvedOutcome,
        List<SettlementHistoryEvent> history
) {
}
