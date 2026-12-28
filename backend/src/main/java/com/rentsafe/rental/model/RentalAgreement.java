package com.rentsafe.rental.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Domain model for a rental agreement draft and demo signature workflow.
 * Persistence mapping is intentionally deferred until Teammate 2 finalizes the database schema.
 */
public record RentalAgreement(
        String id,
        String title,
        String templateName,
        String propertyId,
        String propertyName,
        String propertyAddress,
        String unitNumber,
        String tenantId,
        String tenantName,
        String ownerId,
        String ownerName,
        String managerId,
        BigDecimal monthlyRent,
        BigDecimal securityDeposit,
        LocalDate startDate,
        LocalDate endDate,
        int paymentDueDay,
        String additionalTerms,
        List<AgreementClause> clauses,
        AgreementStatus status,
        AgreementSignature tenantSignature,
        AgreementSignature ownerSignature,
        String createdById,
        String createdByName,
        Instant createdAt,
        Instant updatedAt
) {
    public RentalAgreement withStatus(AgreementStatus newStatus) {
        return new RentalAgreement(
                id, title, templateName, propertyId, propertyName, propertyAddress, unitNumber,
                tenantId, tenantName, ownerId, ownerName, managerId, monthlyRent, securityDeposit,
                startDate, endDate, paymentDueDay, additionalTerms, clauses, newStatus,
                tenantSignature, ownerSignature, createdById, createdByName, createdAt, updatedAt
        );
    }
}
