package com.rentsafe.report.service;

import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ForbiddenException;
import com.rentsafe.deposit.model.DeductionCategory;
import com.rentsafe.deposit.model.DeductionStatus;
import com.rentsafe.deposit.model.DepositClaim;
import com.rentsafe.deposit.model.DepositClaimStatus;
import com.rentsafe.deposit.model.DepositSettlement;
import com.rentsafe.deposit.model.SettlementDeduction;
import com.rentsafe.deposit.model.SettlementStatus;
import com.rentsafe.deposit.repository.InMemoryDepositClaimRepository;
import com.rentsafe.deposit.repository.InMemoryDepositSettlementRepository;
import com.rentsafe.evidence.repository.InMemoryEvidenceRepository;
import com.rentsafe.inspection.model.AcknowledgementRecord;
import com.rentsafe.inspection.model.ChecklistItem;
import com.rentsafe.inspection.model.ConditionRating;
import com.rentsafe.inspection.model.Inspection;
import com.rentsafe.inspection.model.InspectionRoom;
import com.rentsafe.inspection.model.InspectionStatus;
import com.rentsafe.inspection.model.InspectionType;
import com.rentsafe.inspection.model.RoomCategory;
import com.rentsafe.inspection.repository.InMemoryInspectionRepository;
import com.rentsafe.maintenance.repository.InMemoryMaintenanceRepository;
import com.rentsafe.property.model.AreaUnit;
import com.rentsafe.property.model.FurnishingStatus;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.model.PropertyStatus;
import com.rentsafe.property.model.PropertyType;
import com.rentsafe.property.repository.InMemoryPropertyRepository;
import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalStatus;
import com.rentsafe.rental.repository.InMemoryRentalRepository;
import com.rentsafe.report.dto.ReportDtos.DashboardSummaryDto;
import com.rentsafe.report.dto.ReportDtos.InspectionComparisonDto;
import com.rentsafe.report.dto.ReportDtos.ReportKind;
import com.rentsafe.report.dto.ReportDtos.RoomConditionBreakdownDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReportServiceTest {

    private ReportService reportService;
    private InMemoryPropertyRepository propertyRepo;
    private InMemoryDepositClaimRepository claimRepo;

    private final AuthenticatedUser owner = new AuthenticatedUser("usr-owner-1", "o@test.local", UserRole.OWNER, "t1", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser otherOwner = new AuthenticatedUser("usr-owner-2", "o2@test.local", UserRole.OWNER, "t2", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser assignedManager = new AuthenticatedUser("usr-mgr-1", "m1@test.local", UserRole.MANAGER, "t3", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser unassignedManager = new AuthenticatedUser("usr-mgr-2", "m2@test.local", UserRole.MANAGER, "t4", Instant.now().plusSeconds(3600));
    private final AuthenticatedUser tenant = new AuthenticatedUser("usr-tenant-1", "t@test.local", UserRole.TENANT, "t5", Instant.now().plusSeconds(3600));

    @BeforeEach
    void setUp() {
        propertyRepo = new InMemoryPropertyRepository();
        InMemoryRentalRepository rentalRepo = new InMemoryRentalRepository();
        InMemoryMaintenanceRepository maintenanceRepo = new InMemoryMaintenanceRepository();
        InMemoryInspectionRepository inspectionRepo = new InMemoryInspectionRepository();
        InMemoryEvidenceRepository evidenceRepo = new InMemoryEvidenceRepository();
        claimRepo = new InMemoryDepositClaimRepository();
        InMemoryDepositSettlementRepository settlementRepo = new InMemoryDepositSettlementRepository();

        reportService = new ReportService(
                propertyRepo, rentalRepo, maintenanceRepo, inspectionRepo, evidenceRepo, claimRepo, settlementRepo);

        Instant now = Instant.now();
        propertyRepo.save(new Property("prop-1", "Oak Residency", "Modern", PropertyType.APARTMENT, "10 Main St",
                "Austin", "TX", "78701", 2, 2, new BigDecimal("1200.00"), AreaUnit.SQFT,
                new BigDecimal("1500.00"), new BigDecimal("2000.00"), 1, 1, PropertyStatus.AVAILABLE,
                List.of(), List.of(), FurnishingStatus.FURNISHED, true, null,
                owner.id(), assignedManager.id(), now, now));

        rentalRepo.save(new Rental(
                "rent-1", "prop-1", "Oak Residency", "A-101",
                tenant.id(), "Tenant One", owner.id(), assignedManager.id(),
                LocalDate.now().minusMonths(6), LocalDate.now(),
                new BigDecimal("1500.00"), new BigDecimal("2000.00"),
                RentalStatus.ACTIVE, null, now, now
        ));

        inspectionRepo.save(new Inspection(
                "insp-in", "Move-In", InspectionType.MOVE_IN,
                "prop-1", "Oak Residency", "rent-1", tenant.id(), owner.id(), null, null, "A-101",
                owner.id(), "Owner One", LocalDate.now().minusMonths(6), now,
                InspectionStatus.ACKNOWLEDGED, "",
                List.of(new InspectionRoom("r1", RoomCategory.KITCHEN, "Kitchen", ConditionRating.GOOD, "",
                        List.of(new ChecklistItem("i1", "Stove", ConditionRating.GOOD, "", true)))),
                AcknowledgementRecord.pending(), AcknowledgementRecord.pending(), now, now
        ));

        inspectionRepo.save(new Inspection(
                "insp-out", "Move-Out", InspectionType.MOVE_OUT,
                "prop-1", "Oak Residency", "rent-1", tenant.id(), owner.id(), null, null, "A-101",
                owner.id(), "Owner One", LocalDate.now(), now,
                InspectionStatus.SUBMITTED, "",
                List.of(new InspectionRoom("r2", RoomCategory.KITCHEN, "Kitchen", ConditionRating.DAMAGED, "",
                        List.of(new ChecklistItem("i2", "Stove", ConditionRating.DAMAGED, "", true),
                                new ChecklistItem("i3", "Sink", ConditionRating.GOOD, "", false)))),
                AcknowledgementRecord.pending(), AcknowledgementRecord.pending(), now, now
        ));

        claimRepo.save(new DepositClaim(
                "dc-1", "rent-1", "prop-1", "Oak Residency", "A-101",
                tenant.id(), "Tenant One", owner.id(), RoomCategory.KITCHEN,
                "=SUM(A1:A2)", "Stove crack", new BigDecimal("300.00"),
                DepositClaimStatus.PROPOSED, List.of(), "insp-out", null,
                owner.id(), "Owner One", List.of(), now, now
        ));

        settlementRepo.save(new DepositSettlement(
                "set-1", "rent-1", "prop-1", "Oak Residency", "A-101",
                null, null, tenant.id(), "Tenant One", owner.id(), "Owner One",
                new BigDecimal("2000.00"), LocalDate.now(), "",
                List.of(new SettlementDeduction("d1", "Repair", DeductionCategory.PROPERTY_DAMAGE,
                        "Stove", new BigDecimal("300.00"), List.of(),
                        DeductionStatus.PENDING_REVIEW, null, List.of(), null, null, List.of())),
                SettlementStatus.PENDING_TENANT_REVIEW, List.of(), true, now, now
        ));
    }

    @Test
    void shouldComputeDashboardSummarySeparatingClaimsAndSettlementsAndScopingRoles() {
        DashboardSummaryDto ownerSummary = reportService.getDashboardSummary(null, null, null, owner);
        assertThat(ownerSummary.totalProperties()).isEqualTo(1);
        assertThat(ownerSummary.totalRentals()).isEqualTo(1);
        assertThat(ownerSummary.inspections().total()).isEqualTo(2);
        assertThat(ownerSummary.inspections().confirmed()).isEqualTo(1);
        // Claims and settlements are reported in distinct fields (not summed together).
        assertThat(ownerSummary.deposits().activeClaimedAmount()).isEqualByComparingTo("300.00");
        assertThat(ownerSummary.deposits().totalSettlementDeductions()).isEqualByComparingTo("300.00");
        assertThat(ownerSummary.deposits().totalSettlementRefundable()).isEqualByComparingTo("1700.00");

        DashboardSummaryDto unassignedSummary = reportService.getDashboardSummary(null, null, null, unassignedManager);
        assertThat(unassignedSummary.totalProperties()).isZero();
        assertThat(unassignedSummary.totalRentals()).isZero();
        assertThat(unassignedSummary.deposits().claimCount()).isZero();

        DashboardSummaryDto otherOwnerSummary = reportService.getDashboardSummary(null, null, null, otherOwner);
        assertThat(otherOwnerSummary.totalProperties()).isZero();
    }

    @Test
    void shouldBuildBreakdownComparisonAndNeutralizeCsvFormulaInjection() {
        RoomConditionBreakdownDto breakdown = reportService.getInspectionBreakdown("insp-out", tenant);
        assertThat(breakdown.totalRooms()).isEqualTo(1);
        assertThat(breakdown.totalChecklistItems()).isEqualTo(2);
        assertThat(breakdown.completedChecklistItems()).isEqualTo(1);
        assertThat(breakdown.completionPct()).isEqualTo(50);

        assertThatThrownBy(() -> reportService.getInspectionBreakdown("insp-out", otherOwner))
                .isInstanceOf(ForbiddenException.class);

        List<InspectionComparisonDto> comparisons = reportService.getComparisons(null, null, assignedManager);
        assertThat(comparisons).hasSize(1);
        assertThat(comparisons.get(0).degradedRoomCount()).isEqualTo(1);
        assertThat(comparisons.get(0).rooms().get(0).degraded()).isTrue();

        String csv = reportService.exportCsv(ReportKind.DEPOSIT, null, null, null, owner);
        assertThat(csv).contains("'=SUM(A1:A2)");
    }

    @Test
    void shouldRejectInvalidDateRange() {
        assertThatThrownBy(() -> reportService.getDashboardSummary(
                null, LocalDate.now(), LocalDate.now().minusDays(1), owner))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void shouldExportAllReportKindsAndFilterByDateRange() {
        assertThat(reportService.exportCsv(ReportKind.PROPERTY, null, null, null, owner)).contains("Oak Residency");
        assertThat(reportService.exportCsv(ReportKind.RENTAL, null, null, null, owner)).contains("A-101");
        assertThat(reportService.exportCsv(ReportKind.INSPECTION, null, null, null, owner)).contains("Move-Out");
        assertThat(reportService.exportCsv(ReportKind.MAINTENANCE, null, null, null, owner)).startsWith("ID,Property,Room");
        assertThat(reportService.exportCsv(ReportKind.COMPARISON, null, null, null, owner)).contains("Yes");
        assertThat(reportService.exportCsv(ReportKind.SETTLEMENT, null, null, null, owner)).contains("1700.00");

        // Future date range filters out today's inspection and rental.
        DashboardSummaryDto futureOnly = reportService.getDashboardSummary(
                null, LocalDate.now().plusDays(1), LocalDate.now().plusDays(10), owner);
        assertThat(futureOnly.inspections().total()).isZero();
        assertThat(futureOnly.totalRentals()).isZero();
    }
}
