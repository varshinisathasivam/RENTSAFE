package com.rentsafe.deposit.model;

import com.rentsafe.auth.model.UserRole;

import java.time.Instant;

/**
 * Immutable history event attached to a {@link DepositSettlement} or {@link SettlementDeduction}.
 */
public record SettlementHistoryEvent(
        String id,
        String action,
        String actorName,
        UserRole actorRole,
        String note,
        Instant timestamp
) {
}
