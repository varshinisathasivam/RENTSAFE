package com.rentsafe.report.dto;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;
import com.rentsafe.inspection.model.ConditionRating;
import com.rentsafe.inspection.model.RoomCategory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public final class ReportDtos {

    private ReportDtos() {
    }

    public enum ReportKind {
        PROPERTY("property"),
        RENTAL("rental"),
        INSPECTION("inspection"),
        MAINTENANCE("maintenance"),
        COMPARISON("comparison"),
        DEPOSIT("deposit"),
        SETTLEMENT("settlement");

        private final String value;

        ReportKind(String value) {
            this.value = value;
        }

        @JsonValue
        public String getValue() {
            return value;
        }

        @JsonCreator
        public static ReportKind fromValue(String raw) {
            if (raw == null || raw.isBlank()) {
                return null;
            }
            String trimmed = raw.trim();
            for (ReportKind kind : values()) {
                if (kind.value.equalsIgnoreCase(trimmed) || kind.name().equalsIgnoreCase(trimmed)) {
                    return kind;
                }
            }
            throw new IllegalArgumentException("Unsupported report kind: " + raw);
        }
    }

    public record DashboardSummaryDto(
            long totalProperties,
            long totalRentals,
            long activeRentals,
            long endingSoonRentals,
            long pendingMaintenance,
            long inProgressMaintenance,
            long completedMaintenance,
            long totalEvidenceItems,
            InspectionSummaryDto inspections,
            DepositReportSummaryDto deposits
    ) {
    }

    public record InspectionSummaryDto(
            long total,
            long moveIn,
            long moveOut,
            long confirmed,
            long pending,
            long disputed
    ) {
    }

    public record RoomConditionBreakdownDto(
            String inspectionId,
            int totalRooms,
            int totalChecklistItems,
            int completedChecklistItems,
            int completionPct,
            long evidenceCount,
            Map<ConditionRating, Integer> byCondition
    ) {
    }

    public record RoomComparisonItemDto(
            RoomCategory category,
            String roomName,
            ConditionRating moveInCondition,
            ConditionRating moveOutCondition,
            boolean degraded,
            long moveInEvidenceCount,
            long moveOutEvidenceCount
    ) {
    }

    public record InspectionComparisonDto(
            String rentalId,
            String propertyId,
            String propertyName,
            String unitNumber,
            String moveInInspectionId,
            LocalDate moveInDate,
            String moveOutInspectionId,
            LocalDate moveOutDate,
            int degradedRoomCount,
            List<RoomComparisonItemDto> rooms
    ) {
    }

    /**
     * Deposit claims and settlement deductions are intentionally kept separate
     * so consumers never double-count the same liability.
     */
    public record DepositReportSummaryDto(
            long claimCount,
            BigDecimal activeClaimedAmount,
            BigDecimal approvedOrSettledClaimAmount,
            BigDecimal disputedClaimAmount,
            long settlementCount,
            long finalizedSettlementCount,
            BigDecimal totalSettlementDeposits,
            BigDecimal totalSettlementDeductions,
            BigDecimal totalSettlementRefundable,
            long activeSettlementDisputes
    ) {
    }
}
