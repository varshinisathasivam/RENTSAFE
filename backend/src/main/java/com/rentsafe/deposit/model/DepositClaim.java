package com.rentsafe.deposit.model;

import com.rentsafe.inspection.model.RoomCategory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Domain model for a security deposit deduction claim.
 * Persistence mapping is deferred until Teammate 2 confirms the database schema.
 */
public record DepositClaim(
        String id,
        String rentalId,
        String propertyId,
        String propertyName,
        String unitNumber,
        String tenantId,
        String tenantName,
        String ownerId,
        RoomCategory roomCategory,
        String title,
        String description,
        BigDecimal amount,
        DepositClaimStatus status,
        List<String> evidenceIds,
        String inspectionId,
        String tenantResponse,
        String createdById,
        String createdByName,
        List<DepositClaimEvent> history,
        Instant createdAt,
        Instant updatedAt
) {
}
