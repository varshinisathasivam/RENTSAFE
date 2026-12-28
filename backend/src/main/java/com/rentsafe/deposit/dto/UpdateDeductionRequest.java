package com.rentsafe.deposit.dto;

import com.rentsafe.deposit.model.DeductionCategory;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

public record UpdateDeductionRequest(
        @Size(max = 120, message = "Deduction title must not exceed 120 characters.")
        String title,

        DeductionCategory category,

        @Size(max = 500, message = "Deduction description must not exceed 500 characters.")
        String description,

        @DecimalMin(value = "0.01", message = "Deduction amount must be greater than zero.")
        BigDecimal amount,

        List<String> evidenceIds
) {
}
