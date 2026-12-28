package com.rentsafe.maintenance.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AddMaintenanceCommentRequest(
        @NotBlank(message = "Comment text is required.")
        @Size(max = 1000, message = "Comment must be 1000 characters or fewer.")
        String text
) {
}
