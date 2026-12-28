package com.rentsafe.deposit.dto;

import com.rentsafe.deposit.model.DepositClaimStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TenantClaimResponseRequest(
        @NotNull(message = "Decision is required.")
        DepositClaimStatus decision,

        @Size(max = 500, message = "Note must not exceed 500 characters.")
        String note
) {
}
