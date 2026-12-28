package com.rentsafe.deposit.dto;

import java.math.BigDecimal;

public record SettlementTotalsDto(
        BigDecimal securityDeposit,
        BigDecimal totalDeductions,
        BigDecimal refundableAmount,
        int pendingReviews,
        int activeDisputes,
        int resolvedDisputes
) {
}
