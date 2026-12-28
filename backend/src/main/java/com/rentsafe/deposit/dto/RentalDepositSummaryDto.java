package com.rentsafe.deposit.dto;

import java.math.BigDecimal;

public record RentalDepositSummaryDto(
        String rentalId,
        BigDecimal securityDeposit,
        BigDecimal activeClaimed,
        BigDecimal approvedOrSettled,
        BigDecimal disputedAmount,
        BigDecimal refundableBalance,
        int deductionPct
) {
}
