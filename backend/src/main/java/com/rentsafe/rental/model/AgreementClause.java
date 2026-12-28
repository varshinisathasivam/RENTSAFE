package com.rentsafe.rental.model;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AgreementClause(
        @Size(max = 80) String id,
        @NotBlank(message = "Clause title is required.")
        @Size(max = 120, message = "Clause title must be 120 characters or fewer.")
        String title,
        @NotBlank(message = "Clause content is required.")
        @Size(max = 1000, message = "Clause content must be 1000 characters or fewer.")
        String content
) {
}
