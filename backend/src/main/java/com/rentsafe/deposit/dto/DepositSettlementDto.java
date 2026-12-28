package com.rentsafe.deposit.dto;

import com.rentsafe.deposit.model.DepositSettlement;
import com.rentsafe.deposit.model.SettlementDeduction;
import com.rentsafe.deposit.model.SettlementHistoryEvent;
import com.rentsafe.deposit.model.SettlementStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record DepositSettlementDto(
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
        SettlementTotalsDto totals,
        List<SettlementHistoryEvent> history,
        boolean isDemoRecord,
        Instant createdAt,
        Instant updatedAt
) {
    public static DepositSettlementDto from(DepositSettlement settlement, SettlementTotalsDto totals) {
        return new DepositSettlementDto(
                settlement.id(),
                settlement.rentalId(),
                settlement.propertyId(),
                settlement.propertyName(),
                settlement.unitNumber(),
                settlement.agreementId(),
                settlement.agreementTitle(),
                settlement.tenantId(),
                settlement.tenantName(),
                settlement.ownerId(),
                settlement.ownerName(),
                settlement.securityDeposit(),
                settlement.moveOutDate(),
                settlement.notes(),
                settlement.deductions(),
                settlement.status(),
                totals,
                settlement.history(),
                settlement.isDemoRecord(),
                settlement.createdAt(),
                settlement.updatedAt()
        );
    }
}
