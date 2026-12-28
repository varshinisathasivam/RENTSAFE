package com.rentsafe.deposit.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Domain model for a move-out deposit settlement packet.
 * Marked {@code isDemoRecord = true} because actual refund payment execution is out of scope.
 * Persistence mapping is deferred until Teammate 2 confirms the database schema.
 */
public record DepositSettlement(
        String id,
        String rentalId,
        String propertyId,
        String propertyName,
        String unitNumber,
        String agreementId,
        String agreementTitle,
        String tenantId,
        String tenantName,
        String ownerId,
        String ownerName,
        BigDecimal securityDeposit,
        LocalDate moveOutDate,
        String notes,
        List<SettlementDeduction> deductions,
        SettlementStatus status,
        List<SettlementHistoryEvent> history,
        boolean isDemoRecord,
        Instant createdAt,
        Instant updatedAt
) {
}
