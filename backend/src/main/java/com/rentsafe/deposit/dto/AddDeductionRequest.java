package com.rentsafe.deposit.dto;

import com.rentsafe.deposit.model.DeductionCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record AddDeductionRequest(
        @NotBlank(message = "Deduction title is required.")
        @Size(max = 120, message = "Deduction title must not exceed 120 characters.")
        String title,

        @NotNull(message = "Deduction category is required.")
        DeductionCategory category,

        @NotBlank(message = "Deduction description is required.")
        @Size(max = 500, message = "Deduction description must not exceed 500 characters.")
        String description,

        @NotNull(message = "Deduction amount is required.")
        @DecimalMin(value = "0.01", message = "Deduction amount must be greater than zero.")
        BigDecimal amount,

        List<String> evidenceIds
) {
}
