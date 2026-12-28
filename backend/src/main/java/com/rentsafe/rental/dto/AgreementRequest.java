package com.rentsafe.rental.dto;

import com.rentsafe.rental.model.AgreementClause;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Request body for creating or updating a draft rental agreement.
 * {@code ownerId}, {@code managerId}, and {@code createdById} are intentionally omitted
 * and derived strictly from the verified property record and JWT context.
 */
public record AgreementRequest(
        @NotBlank(message = "Agreement title is required.")
        @Size(max = 150, message = "Agreement title must be 150 characters or fewer.")
        String title,

        @Size(max = 100, message = "Template name must be 100 characters or fewer.")
        String templateName,

        @NotBlank(message = "Property is required.")
        @Size(max = 80, message = "Property ID must be 80 characters or fewer.")
        String propertyId,

        @Size(max = 240, message = "Property address must be 240 characters or fewer.")
        String propertyAddress,

        @NotBlank(message = "Unit number is required.")
        @Size(max = 40, message = "Unit number must be 40 characters or fewer.")
        String unitNumber,

        @NotBlank(message = "Tenant is required.")
        @Size(max = 80, message = "Tenant ID must be 80 characters or fewer.")
        String tenantId,

        @NotNull(message = "Monthly rent is required.")
        @DecimalMin(value = "0.01", message = "Monthly rent must be greater than zero.")
        BigDecimal monthlyRent,

        @NotNull(message = "Security deposit is required.")
        @DecimalMin(value = "0.00", message = "Security deposit cannot be negative.")
        BigDecimal securityDeposit,

        @NotNull(message = "Start date is required.")
        LocalDate startDate,

        @NotNull(message = "End date is required.")
        LocalDate endDate,

        @NotNull(message = "Payment due day is required.")
        @Min(value = 1, message = "Payment due day must be between 1 and 28.")
        @Max(value = 28, message = "Payment due day must be between 1 and 28.")
        Integer paymentDueDay,

        @Size(max = 1000, message = "Additional terms must be 1000 characters or fewer.")
        String additionalTerms,

        @NotEmpty(message = "Include at least one agreement clause.")
        @Size(max = 30, message = "At most 30 agreement clauses are allowed.")
        List<@Valid AgreementClause> clauses
) {
}
