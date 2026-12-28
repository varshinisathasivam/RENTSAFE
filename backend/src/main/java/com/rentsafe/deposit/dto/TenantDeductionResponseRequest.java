package com.rentsafe.deposit.dto;

import com.rentsafe.deposit.model.DeductionStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record TenantDeductionResponseRequest(
        @NotNull(message = "Decision is required.")
        DeductionStatus decision,

        @Size(max = 500, message = "Reason must not exceed 500 characters.")
        String reason,

        List<String> tenantEvidenceIds
) {
}
