package com.rentsafe.maintenance.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code MaintenanceStatus} in {@code web/src/types/index.ts}.
 */
public enum MaintenanceStatus {
    PENDING("Pending"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
    REJECTED("Rejected");

    private final String value;

    MaintenanceStatus(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == REJECTED;
    }

    public boolean canTransitionTo(MaintenanceStatus target) {
        if (target == null) {
            return false;
        }
        if (this.isTerminal()) {
            return false;
        }
        return switch (this) {
            case PENDING -> target == PENDING || target == IN_PROGRESS || target == COMPLETED || target == REJECTED;
            case IN_PROGRESS -> target == IN_PROGRESS || target == COMPLETED || target == REJECTED;
            default -> false;
        };
    }

    @JsonCreator
    public static MaintenanceStatus fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (MaintenanceStatus status : values()) {
            if (status.value.equalsIgnoreCase(trimmed) || status.name().equalsIgnoreCase(trimmed)) {
                return status;
            }
        }
        throw new IllegalArgumentException("Unsupported maintenance status: " + raw);
    }
}
