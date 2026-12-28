package com.rentsafe.rental.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Demo signature submission payload.
 * Limited to 512,000 characters (~380 KB decoded PNG) to prevent oversized payload abuse.
 */
public record SignAgreementRequest(
        @NotBlank(message = "Please draw your signature before submitting.")
        @Size(max = 512_000, message = "Signature payload exceeds the maximum allowed size.")
        String signatureDataUrl
) {
}
