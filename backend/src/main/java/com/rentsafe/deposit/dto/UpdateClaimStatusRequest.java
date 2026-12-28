package com.rentsafe.deposit.dto;

import com.rentsafe.deposit.model.DepositClaimStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateClaimStatusRequest(
        @NotNull(message = "Status is required.")
        DepositClaimStatus status,

        @Size(max = 500, message = "Note must not exceed 500 characters.")
        String note
) {
}
