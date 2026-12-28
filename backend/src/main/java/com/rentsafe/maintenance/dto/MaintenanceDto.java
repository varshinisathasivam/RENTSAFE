package com.rentsafe.maintenance.dto;

import com.rentsafe.maintenance.model.MaintenancePriority;
import com.rentsafe.maintenance.model.MaintenanceRequest;
import com.rentsafe.maintenance.model.MaintenanceStatus;

import java.time.Instant;
import java.util.List;

/**
 * Response payload aligned with {@code MaintenanceRequest} in {@code web/src/types/index.ts}.
 */
public record MaintenanceDto(
        String id,
        String propertyId,
        String propertyName,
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
        List<MaintenanceCommentDto> comments,
        Instant createdAt,
        Instant updatedAt
) {
    public static MaintenanceDto from(MaintenanceRequest request) {
        return new MaintenanceDto(
                request.id(),
                request.propertyId(),
                request.propertyName(),
                request.roomName(),
                request.title(),
                request.description(),
                request.priority(),
                request.status(),
                request.imageUrl(),
                request.requestedById(),
                request.requestedByName(),
                request.assignedManagerId(),
                request.assignedManagerName(),
                request.comments().stream().map(MaintenanceCommentDto::from).toList(),
                request.createdAt(),
                request.updatedAt()
        );
    }
}
