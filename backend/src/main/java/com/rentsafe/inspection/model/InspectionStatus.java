package com.rentsafe.inspection.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code InspectionStatus} in {@code web/src/types/index.ts}.
 */
public enum InspectionStatus {
    DRAFT("Draft"),
    IN_PROGRESS("In Progress"),
    SUBMITTED("Submitted"),
    ACKNOWLEDGED("Acknowledged"),
    CHANGES_REQUESTED("Changes Requested");

    private final String value;

    InspectionStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static InspectionStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (InspectionStatus status : values()) {
            if (status.value.equalsIgnoreCase(trimmed) || status.name().equalsIgnoreCase(trimmed)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported inspection status: " + raw);
    }
}
