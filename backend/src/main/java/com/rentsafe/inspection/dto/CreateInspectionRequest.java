package com.rentsafe.inspection.dto;

import com.rentsafe.inspection.model.InspectionRoom;
import com.rentsafe.inspection.model.InspectionStatus;
import com.rentsafe.inspection.model.InspectionType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Request body for creating a Move-In / Move-Out inspection.
 * {@code inspectorId} and {@code inspectorName} are intentionally omitted and derived
 * strictly from the authenticated JWT context and {@code UserRepository}.
 */
public record CreateInspectionRequest(
        @NotBlank(message = "Inspection title is required.")
        @Size(max = 150, message = "Inspection title must be 150 characters or fewer.")
        String title,

        @NotNull(message = "Inspection type is required.")
        InspectionType type,

        @NotBlank(message = "Property is required.")
        @Size(max = 80, message = "Property ID must be 80 characters or fewer.")
        String propertyId,

        @NotBlank(message = "Rental is required.")
        @Size(max = 80, message = "Rental ID must be 80 characters or fewer.")
        String rentalId,

        @Size(max = 80, message = "Agreement ID must be 80 characters or fewer.")
        String agreementId,

        @NotNull(message = "Scheduled date is required.")
        LocalDate scheduledDate,

        InspectionStatus status,

        @Size(max = 2000, message = "Overall notes must be 2000 characters or fewer.")
        String overallNotes,

        @Size(max = 30, message = "At most 30 rooms are allowed.")
        List<@Valid InspectionRoom> rooms
) {
}
