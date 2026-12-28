package com.rentsafe.inspection.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code AcknowledgementStatus} in {@code web/src/types/index.ts}.
 */
public enum AcknowledgementStatus {
    PENDING("Pending"),
    ACCEPTED("Accepted"),
    CHANGES_REQUESTED("Changes Requested");

    private final String value;

    AcknowledgementStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static AcknowledgementStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (AcknowledgementStatus status : values()) {
            if (status.value.equalsIgnoreCase(trimmed) || status.name().equalsIgnoreCase(trimmed)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported acknowledgement status: " + raw);
    }
}
