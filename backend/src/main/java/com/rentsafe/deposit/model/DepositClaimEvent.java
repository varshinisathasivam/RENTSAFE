package com.rentsafe.deposit.model;

import com.rentsafe.auth.model.UserRole;

import java.time.Instant;

/**
 * Immutable history event attached to a {@link DepositClaim}.
 */
public record DepositClaimEvent(
        String id,
        String action,
        String actorName,
        UserRole actorRole,
        String note,
        Instant timestamp
) {
}
