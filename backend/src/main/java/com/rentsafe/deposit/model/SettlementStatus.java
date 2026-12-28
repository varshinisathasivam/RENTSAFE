package com.rentsafe.deposit.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches the approved 4-state {@code SettlementStatus} in {@code web/src/types/index.ts}.
 */
public enum SettlementStatus {
    DRAFT("Draft"),
    PENDING_TENANT_REVIEW("Pending Tenant Review"),
    IN_DISPUTE("In Dispute"),
    FINALIZED("Finalized");

    private final String value;

    SettlementStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static SettlementStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (SettlementStatus status : values()) {
            if (status.value.equalsIgnoreCase(trimmed) || status.name().equalsIgnoreCase(trimmed)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported settlement status: " + raw);
    }
}
