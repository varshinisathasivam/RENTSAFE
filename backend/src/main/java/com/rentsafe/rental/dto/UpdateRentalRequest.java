package com.rentsafe.rental.dto;

import com.rentsafe.rental.model.RentalStatus;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Update payload for an existing rental.
 * Ownership and property linkage remain immutable.
 */
public record UpdateRentalRequest(
        @Size(max = 40, message = "Unit number must be 40 characters or fewer.")
        String unitNumber,

        LocalDate startDate,

        LocalDate endDate,

        @DecimalMin(value = "0.01", message = "Monthly rent must be greater than zero.")
        BigDecimal monthlyRent,

        @DecimalMin(value = "0.00", message = "Security deposit cannot be negative.")
        BigDecimal securityDeposit,

        RentalStatus status,

        @Size(max = 1000, message = "Notes must be 1000 characters or fewer.")
        String notes
) {
}
