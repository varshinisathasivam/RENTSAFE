package com.rentsafe.rental.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code RentalStatus} in {@code web/src/types/index.ts}.
 */
public enum RentalStatus {
    ACTIVE("Active"),
    PENDING("Pending"),
    ENDING_SOON("Ending Soon"),
    ENDED("Ended");

    private final String value;

    RentalStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static RentalStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (RentalStatus status : values()) {
            if (status.value.equalsIgnoreCase(trimmed) || status.name().equalsIgnoreCase(trimmed)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported rental status: " + raw);
    }
}
