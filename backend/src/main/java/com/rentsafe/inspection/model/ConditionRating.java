package com.rentsafe.inspection.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code ConditionRating} in {@code web/src/types/index.ts}.
 */
public enum ConditionRating {
    EXCELLENT("Excellent"),
    GOOD("Good"),
    FAIR("Fair"),
    DAMAGED("Damaged");

    private final String value;

    ConditionRating(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static ConditionRating fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (ConditionRating rating : values()) {
            if (rating.value.equalsIgnoreCase(trimmed) || rating.name().equalsIgnoreCase(trimmed)) {
                return rating;
            }
        }
        throw new IllegalArgumentException("Unsupported condition rating: " + raw);
    }
}
