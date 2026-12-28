package com.rentsafe.notification.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code NotificationType} in {@code web/src/types/index.ts}.
 */
public enum NotificationType {
    RENTAL("rental"),
    INSPECTION("inspection"),
    ACKNOWLEDGEMENT("acknowledgement"),
    EVIDENCE("evidence"),
    MAINTENANCE("maintenance"),
    DEPOSIT("deposit"),
    SETTLEMENT("settlement"),
    AGREEMENT("agreement"),
    SYSTEM("system");

    private final String value;

    NotificationType(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static NotificationType fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (NotificationType type : values()) {
            if (type.value.equalsIgnoreCase(trimmed) || type.name().equalsIgnoreCase(trimmed)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unsupported notification type: " + raw);
    }
}
