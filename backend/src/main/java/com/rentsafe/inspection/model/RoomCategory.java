package com.rentsafe.inspection.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code RoomCategory} in {@code web/src/types/index.ts}.
 */
public enum RoomCategory {
    LIVING_ROOM("Living Room"),
    BEDROOM("Bedroom"),
    KITCHEN("Kitchen"),
    BATHROOM("Bathroom"),
    BALCONY("Balcony"),
    OTHER_AREAS("Other Areas");

    private final String value;

    RoomCategory(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static RoomCategory fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (RoomCategory category : values()) {
            if (category.value.equalsIgnoreCase(trimmed) || category.name().equalsIgnoreCase(trimmed)) {
                return category;
            }
        }
        throw new IllegalArgumentException("Unsupported room category: " + raw);
    }
}
