package com.rentsafe.deposit.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/**
 * Ownership, tenant, property, unit, and security deposit are always derived from the verified {@code Rental}.
 */
public record CreateSettlementRequest(
        @NotBlank(message = "Rental ID is required.")
        String rentalId,

        String agreementId,

        @NotNull(message = "Move-out date is required.")
        LocalDate moveOutDate,

        @Size(max = 600, message = "Notes must not exceed 600 characters.")
        String notes
) {
}
