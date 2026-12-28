package com.rentsafe.maintenance.dto;

import com.rentsafe.maintenance.model.MaintenancePriority;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request body for creating a maintenance request.
 * {@code requestedById} and {@code requestedByName} are intentionally omitted and derived
 * strictly from the authenticated JWT context and {@code UserRepository}.
 */
public record CreateMaintenanceRequest(
        @NotBlank(message = "Property is required.")
        @Size(max = 80, message = "Property ID must be 80 characters or fewer.")
        String propertyId,

        @NotBlank(message = "Room name is required.")
        @Size(max = 80, message = "Room name must be 80 characters or fewer.")
        String roomName,

        @NotBlank(message = "Issue title is required.")
        @Size(max = 150, message = "Issue title must be 150 characters or fewer.")
        String title,

        @NotBlank(message = "Issue description is required.")
        @Size(max = 2000, message = "Issue description must be 2000 characters or fewer.")
        String description,

        @NotNull(message = "Priority is required.")
        MaintenancePriority priority,

        @Size(max = 500, message = "Image URL must be 500 characters or fewer.")
        String imageUrl
) {
}
