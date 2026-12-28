package com.rentsafe.deposit.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code resolvedOutcome} in {@code web/src/types/index.ts}.
 */
public enum ResolvedOutcome {
    ACCEPTED_DISPUTE("accepted_dispute"),
    REJECTED_DISPUTE("rejected_dispute");

    private final String value;

    ResolvedOutcome(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static ResolvedOutcome fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (ResolvedOutcome outcome : values()) {
            if (outcome.value.equalsIgnoreCase(trimmed) || outcome.name().equalsIgnoreCase(trimmed)) {
                return outcome;
            }
        }
        throw new IllegalArgumentException("Unsupported resolved outcome: " + raw);
    }
}
