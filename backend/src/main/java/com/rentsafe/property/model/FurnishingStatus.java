package com.rentsafe.property.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum FurnishingStatus {
    UNFURNISHED("Unfurnished"),
    SEMI_FURNISHED("Semi-Furnished"),
    FURNISHED("Furnished");

    private final String value;

    FurnishingStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static FurnishingStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (FurnishingStatus status : values()) {
            if (status.value.equalsIgnoreCase(trimmed) || status.name().equalsIgnoreCase(trimmed)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported furnishing status: " + raw);
    }
}
