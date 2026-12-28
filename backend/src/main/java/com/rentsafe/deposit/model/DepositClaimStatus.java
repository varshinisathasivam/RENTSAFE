package com.rentsafe.deposit.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code DepositClaimStatus} in {@code web/src/types/index.ts} and {@code mobile/src/types/index.ts}.
 */
public enum DepositClaimStatus {
    PROPOSED("Proposed"),
    DISPUTED("Disputed"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    SETTLED("Settled");

    private final String value;

    DepositClaimStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static DepositClaimStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (DepositClaimStatus status : values()) {
            if (status.value.equalsIgnoreCase(trimmed) || status.name().equalsIgnoreCase(trimmed)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported deposit claim status: " + raw);
    }
}
