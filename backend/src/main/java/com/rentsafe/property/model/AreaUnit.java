package com.rentsafe.property.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum AreaUnit {
    SQFT("sqft"),
    SQM("sqm");

    private final String value;

    AreaUnit(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static AreaUnit fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (AreaUnit unit : values()) {
            if (unit.value.equalsIgnoreCase(trimmed) || unit.name().equalsIgnoreCase(trimmed)) {
                return unit;
            }
        }
        throw new IllegalArgumentException("Unsupported area unit: " + raw);
    }
}
