package com.rentsafe.inspection.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ChecklistItem(
        @Size(max = 80) String id,
        @NotBlank(message = "Checklist item label is required.")
        @Size(max = 150, message = "Checklist item label must be 150 characters or fewer.")
        String label,
        @NotNull(message = "Checklist item condition is required.")
        ConditionRating condition,
        @Size(max = 500, message = "Checklist item notes must be 500 characters or fewer.")
        String notes,
        boolean completed
) {
}
