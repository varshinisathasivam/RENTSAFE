package com.rentsafe.maintenance.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code MaintenancePriority} in {@code web/src/types/index.ts}.
 */
public enum MaintenancePriority {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High"),
    URGENT("Urgent");

    private final String value;

    MaintenancePriority(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static MaintenancePriority fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (MaintenancePriority priority : values()) {
            if (priority.value.equalsIgnoreCase(trimmed) || priority.name().equalsIgnoreCase(trimmed)) {
                return priority;
            }
        }
        throw new IllegalArgumentException("Unsupported maintenance priority: " + raw);
    }
}
