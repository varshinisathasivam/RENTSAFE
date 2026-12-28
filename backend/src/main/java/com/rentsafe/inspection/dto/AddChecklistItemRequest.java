package com.rentsafe.inspection.dto;

import com.rentsafe.inspection.model.ConditionRating;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AddChecklistItemRequest(
        @NotBlank(message = "Checklist item label is required.")
        @Size(max = 150, message = "Checklist item label must be 150 characters or fewer.")
        String label,

        @NotNull(message = "Condition rating is required.")
        ConditionRating condition,

        @Size(max = 500, message = "Notes must be 500 characters or fewer.")
        String notes,

        Boolean completed
) {
}
