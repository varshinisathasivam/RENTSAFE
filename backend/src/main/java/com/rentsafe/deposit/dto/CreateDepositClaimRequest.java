package com.rentsafe.deposit.dto;

import com.rentsafe.inspection.model.RoomCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record CreateDepositClaimRequest(
        @NotBlank(message = "Rental ID is required.")
        String rentalId,

        @NotNull(message = "Room category is required.")
        RoomCategory roomCategory,

        @NotBlank(message = "Claim title is required.")
        @Size(max = 120, message = "Claim title must not exceed 120 characters.")
        String title,

        @NotBlank(message = "Claim description is required.")
        @Size(max = 600, message = "Claim description must not exceed 600 characters.")
        String description,

        @NotNull(message = "Claim amount is required.")
        @DecimalMin(value = "0.01", message = "Deduction amount must be greater than zero.")
        BigDecimal amount,

        List<String> evidenceIds,

        String inspectionId
) {
}
