package com.rentsafe.maintenance.model;

import java.time.Instant;
import java.util.List;

/**
 * Domain model for a maintenance request.
 * Persistence mapping is intentionally deferred until Teammate 2 confirms the database schema.
 */
public record MaintenanceRequest(
        String id,
        String propertyId,
        String propertyName,
        String ownerId,
        String roomName,
        String title,
        String description,
        MaintenancePriority priority,
        MaintenanceStatus status,
        String imageUrl,
        String requestedById,
        String requestedByName,
        String assignedManagerId,
        String assignedManagerName,
        List<MaintenanceComment> comments,
        Instant createdAt,
        Instant updatedAt
) {
}
