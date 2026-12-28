package com.rentsafe.maintenance.dto;

import com.rentsafe.maintenance.model.MaintenanceStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateMaintenanceStatusRequest(
        @NotNull(message = "Status is required.")
        MaintenanceStatus status,

        @Size(max = 80, message = "Assigned manager ID must be 80 characters or fewer.")
        String assignedManagerId
) {
}
