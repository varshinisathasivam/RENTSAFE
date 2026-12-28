package com.rentsafe.deposit.dto;

import com.rentsafe.deposit.model.ResolvedOutcome;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OwnerDisputeResponseRequest(
        @NotNull(message = "Outcome is required.")
        ResolvedOutcome outcome,

        @Size(max = 500, message = "Response text must not exceed 500 characters.")
        String responseText
) {
}
