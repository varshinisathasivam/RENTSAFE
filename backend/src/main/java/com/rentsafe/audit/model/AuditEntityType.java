package com.rentsafe.audit.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/**
 * Matches {@code ActivityLog.entityType} in {@code web/src/types/index.ts}.
 */
public enum AuditEntityType {
    PROPERTY("property"),
    RENTAL("rental"),
    INSPECTION("inspection"),
    EVIDENCE("evidence"),
    MAINTENANCE("maintenance"),
    DEPOSIT("deposit"),
    SETTLEMENT("settlement"),
    AGREEMENT("agreement"),
    AUTH("auth");

    private final String value;

    AuditEntityType(String value) {
        this.value = value;
    }

    @JsonValue
    public String getValue() {
        return value;
    }

    @JsonCreator
    public static AuditEntityType fromValue(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        for (AuditEntityType type : values()) {
            if (type.value.equalsIgnoreCase(trimmed) || type.name().equalsIgnoreCase(trimmed)) {
                return type;
            }
        }
        throw new IllegalArgumentException("Unsupported audit entity type: " + raw);
    }
}
