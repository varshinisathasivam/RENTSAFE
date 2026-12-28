package com.rentsafe.evidence.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RemoveEvidenceRequest(
        @NotBlank(message = "A reason is required to remove evidence.")
        @Size(max = 500, message = "Removal reason must be 500 characters or fewer.")
        String reason
) {
}
