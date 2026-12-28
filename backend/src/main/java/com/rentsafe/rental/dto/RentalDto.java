package com.rentsafe.rental.dto;

import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalStatus;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record RentalDto(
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
    public static RentalDto from(Rental rental) {
        return new RentalDto(
                rental.id(),
                rental.propertyId(),
                rental.propertyName(),
                rental.unitNumber(),
                rental.tenantId(),
                rental.tenantName(),
                rental.ownerId(),
                rental.managerId(),
                rental.startDate(),
                rental.endDate(),
                rental.monthlyRent(),
                rental.securityDeposit(),
                rental.status(),
                rental.notes(),
                rental.createdAt(),
                rental.updatedAt()
        );
    }
}
