package com.rentsafe.deposit.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code DeductionCategory} in {@code web/src/types/index.ts} and {@code mobile/src/types/index.ts}.
 */
public enum DeductionCategory {
    PROPERTY_DAMAGE("Property Damage"),
    CLEANING("Cleaning"),
    MAINTENANCE("Maintenance"),
    UNPAID_RENT("Unpaid Rent"),
    UTILITY_BILLS("Utility Bills"),
    OTHER("Other");

    private final String value;

    DeductionCategory(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static DeductionCategory fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (DeductionCategory category : values()) {
            if (category.value.equalsIgnoreCase(trimmed) || category.name().equalsIgnoreCase(trimmed)) {
                return category;
            }
        }
        throw new IllegalArgumentException("Unsupported deduction category: " + raw);
    }
}
