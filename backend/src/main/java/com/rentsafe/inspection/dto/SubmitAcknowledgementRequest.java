package com.rentsafe.inspection.dto;

import com.rentsafe.inspection.model.AcknowledgementStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SubmitAcknowledgementRequest(
        @NotNull(message = "Acknowledgement decision is required.")
        AcknowledgementStatus decision,

        @Size(max = 1000, message = "Comment must be 1000 characters or fewer.")
        String comment
) {
}
