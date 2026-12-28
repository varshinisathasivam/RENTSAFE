package com.rentsafe.rental.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code AgreementStatus} in {@code web/src/types/index.ts}.
 */
public enum AgreementStatus {
    DRAFT("Draft"),
    PENDING_SIGNATURE("Pending Signature"),
    SIGNED("Signed"),
    EXPIRED("Expired");

    private final String value;

    AgreementStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static AgreementStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (AgreementStatus status : values()) {
            if (status.value.equalsIgnoreCase(trimmed) || status.name().equalsIgnoreCase(trimmed)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported agreement status: " + raw);
    }
}
