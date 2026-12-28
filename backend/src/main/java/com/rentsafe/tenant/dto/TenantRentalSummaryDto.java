package com.rentsafe.tenant.dto;

import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalStatus;
import com.rentsafe.rental.service.RentalService;

import java.time.LocalDate;

public record TenantRentalSummaryDto(
        String rentalId,
        String propertyId,
        String propertyName,
        String unitNumber,
        LocalDate startDate,
        LocalDate endDate,
        RentalStatus status
) {
    public static TenantRentalSummaryDto from(Rental rental) {
        RentalStatus effective = RentalService.resolveStatus(rental.status(), rental.endDate(), LocalDate.now());
        return new TenantRentalSummaryDto(
                rental.id(),
                rental.propertyId(),
                rental.propertyName(),
                rental.unitNumber(),
                rental.startDate(),
                rental.endDate(),
                effective
        );
    }
}
