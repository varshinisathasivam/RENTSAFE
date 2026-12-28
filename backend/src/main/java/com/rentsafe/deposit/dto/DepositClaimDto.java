package com.rentsafe.deposit.dto;

import com.rentsafe.deposit.model.DepositClaim;
import com.rentsafe.deposit.model.DepositClaimEvent;
import com.rentsafe.deposit.model.DepositClaimStatus;
import com.rentsafe.inspection.model.RoomCategory;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record DepositClaimDto(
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
    public static DepositClaimDto from(DepositClaim claim) {
        return new DepositClaimDto(
                claim.id(),
                claim.rentalId(),
                claim.propertyId(),
                claim.propertyName(),
                claim.unitNumber(),
                claim.tenantId(),
                claim.tenantName(),
                claim.ownerId(),
                claim.roomCategory(),
                claim.title(),
                claim.description(),
                claim.amount(),
                claim.status(),
                claim.evidenceIds(),
                claim.inspectionId(),
                claim.tenantResponse(),
                claim.createdById(),
                claim.createdByName(),
                claim.history(),
                claim.createdAt(),
                claim.updatedAt()
        );
    }
}
