package com.rentsafe.rental.dto;

import java.math.BigDecimal;

public record ActiveDepositSummaryDto(
        BigDecimal totalActiveDeposits,
        long activeRentalCount
) {
}
