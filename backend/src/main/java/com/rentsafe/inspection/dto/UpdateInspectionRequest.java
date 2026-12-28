package com.rentsafe.inspection.dto;

import com.rentsafe.inspection.model.InspectionRoom;
import com.rentsafe.inspection.model.InspectionStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public record UpdateInspectionRequest(
        @Size(max = 150, message = "Inspection title must be 150 characters or fewer.")
        String title,

        LocalDate scheduledDate,

        InspectionStatus status,

        @Size(max = 2000, message = "Overall notes must be 2000 characters or fewer.")
        String overallNotes,

        @Size(max = 30, message = "At most 30 rooms are allowed.")
        List<@Valid InspectionRoom> rooms
) {
}
