package com.rentsafe.rental.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Domain model for a rental lease.
 * Persistence mapping is intentionally deferred until Teammate 2 finalizes the database schema.
 */
public record Rental(
        String id,
        String propertyId,
        String propertyName,
        String unitNumber,
        String tenantId,
        String tenantName,
        String ownerId,
        String managerId,
        LocalDate startDate,
        LocalDate endDate,
        BigDecimal monthlyRent,
        BigDecimal securityDeposit,
        RentalStatus status,
        String notes,
        Instant createdAt,
        Instant updatedAt
) {
    public Rental withStatus(RentalStatus newStatus) {
        return new Rental(
                id, propertyId, propertyName, unitNumber, tenantId, tenantName,
                ownerId, managerId, startDate, endDate, monthlyRent, securityDeposit,
                newStatus, notes, createdAt, updatedAt
        );
    }
}
