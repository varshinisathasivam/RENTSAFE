package com.rentsafe.property.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code Property.type} in {@code web/src/types/index.ts}.
 */
public enum PropertyType {
    APARTMENT("Apartment"),
    HOUSE("House"),
    CONDO("Condo"),
    TOWNHOUSE("Townhouse"),
    STUDIO("Studio");

    private final String value;

    PropertyType(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static PropertyType fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (PropertyType type : values()) {
            if (type.value.equalsIgnoreCase(trimmed) || type.name().equalsIgnoreCase(trimmed)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unsupported property type: " + raw);
    }
}
