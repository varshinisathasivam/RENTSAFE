package com.rentsafe.tenant.dto;

import java.util.List;

/**
 * Read-only aggregated tenant view combining {@code UserRepository} and {@code RentalRepository}.
 * Phone fields are omitted when {@code sharePhoneWithCounterparty} is {@code false} for counterparties.
 */
public record TenantSummaryDto(
        String id,
        String name,
        String email,
        String phoneCountryCode,
        String phoneCallingCode,
        String phone,
        boolean phoneShared,
        long activeRentalCount,
        int totalRentals,
        List<TenantRentalSummaryDto> rentals
) {
}
