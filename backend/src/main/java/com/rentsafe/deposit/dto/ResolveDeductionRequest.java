package com.rentsafe.deposit.dto;

import jakarta.validation.constraints.Size;

public record ResolveDeductionRequest(
        @Size(max = 400, message = "Note must not exceed 400 characters.")
        String note
) {
}
