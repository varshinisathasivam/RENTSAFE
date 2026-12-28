package com.rentsafe.inspection.dto;

public record InspectionSummaryDto(
        long total,
        long moveIn,
        long moveOut,
        long confirmed,
        long pending,
        long disputed
) {
}
