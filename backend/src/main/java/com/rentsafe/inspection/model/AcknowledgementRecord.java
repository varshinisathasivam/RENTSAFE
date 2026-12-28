package com.rentsafe.inspection.model;

import com.rentsafe.auth.model.UserRole;

import java.time.Instant;

/**
 * Demo acknowledgement record matching {@code AcknowledgementRecord} in {@code web/src/types/index.ts}.
 * NOTE: {@code isDemoRecord} is always {@code true}; these are NOT legally verified e-signatures.
 */
public record AcknowledgementRecord(
        AcknowledgementStatus status,
        String byUserId,
        String byUserName,
        UserRole byRole,
        String comment,
        Instant date,
        boolean isDemoRecord
) {
    public static AcknowledgementRecord pending() {
        return new AcknowledgementRecord(AcknowledgementStatus.PENDING, null, null, null, "", null, true);
    }

    public static AcknowledgementRecord demo(
            AcknowledgementStatus status,
            String byUserId,
            String byUserName,
            UserRole byRole,
            String comment,
            Instant date) {
        return new AcknowledgementRecord(status, byUserId, byUserName, byRole, comment, date, true);
    }
}
