package com.rentsafe.rental.dto;

import com.rentsafe.rental.model.RentalStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Request body for creating a rental.
 * {@code ownerId} and {@code managerId} are intentionally omitted so they are always derived
 * from the verified property record and authenticated JWT context.
 */
public record CreateRentalRequest(
        @NotBlank(message = "Property is required.")
        @Size(max = 80, message = "Property ID must be 80 characters or fewer.")
        String propertyId,

        @NotBlank(message = "Unit number is required.")
        @Size(max = 40, message = "Unit number must be 40 characters or fewer.")
        String unitNumber,

        @NotBlank(message = "Tenant is required.")
        @Size(max = 80, message = "Tenant ID must be 80 characters or fewer.")
        String tenantId,

        @NotNull(message = "Start date is required.")
        LocalDate startDate,

        @NotNull(message = "End date is required.")
        LocalDate endDate,

        @NotNull(message = "Monthly rent is required.")
        @DecimalMin(value = "0.01", message = "Monthly rent must be greater than zero.")
        BigDecimal monthlyRent,

        @NotNull(message = "Security deposit is required.")
        @DecimalMin(value = "0.00", message = "Security deposit cannot be negative.")
        BigDecimal securityDeposit,

        RentalStatus status,

        @Size(max = 1000, message = "Notes must be 1000 characters or fewer.")
        String notes
) {
}
