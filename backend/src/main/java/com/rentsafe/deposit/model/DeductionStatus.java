package com.rentsafe.deposit.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code DeductionStatus} in {@code web/src/types/index.ts} and {@code mobile/src/types/index.ts}.
 */
public enum DeductionStatus {
    PENDING_REVIEW("Pending Review"),
    ACCEPTED("Accepted"),
    DISPUTED("Disputed"),
    OWNER_RESPONDED("Owner Responded"),
    RESOLVED("Resolved");

    private final String value;

    DeductionStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static DeductionStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (DeductionStatus status : values()) {
            if (status.value.equalsIgnoreCase(trimmed) || status.name().equalsIgnoreCase(trimmed)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported deduction status: " + raw);
    }
}
