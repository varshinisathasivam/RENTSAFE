package com.rentsafe.inspection.model;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record InspectionRoom(
        @Size(max = 80) String id,
        @NotNull(message = "Room category is required.")
        RoomCategory category,
        @NotBlank(message = "Room name is required.")
        @Size(max = 100, message = "Room name must be 100 characters or fewer.")
        String name,
        @NotNull(message = "Room condition is required.")
        ConditionRating condition,
        @Size(max = 500, message = "Room notes must be 500 characters or fewer.")
        String notes,
        @Size(max = 50, message = "At most 50 checklist items per room are allowed.")
        List<@Valid ChecklistItem> items
) {
}
