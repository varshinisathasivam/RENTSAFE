package com.rentsafe.deposit.dto;

import com.rentsafe.inspection.model.RoomCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record UpdateDepositClaimRequest(
        RoomCategory roomCategory,

        @Size(max = 120, message = "Claim title must not exceed 120 characters.")
        String title,

        @Size(max = 600, message = "Claim description must not exceed 600 characters.")
        String description,

        @DecimalMin(value = "0.01", message = "Deduction amount must be greater than zero.")
        BigDecimal amount,

        List<String> evidenceIds
) {
}
