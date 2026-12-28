package com.rentsafe.report.service;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.common.exception.ForbiddenException;
import com.rentsafe.common.exception.ResourceNotFoundException;
import com.rentsafe.deposit.model.DeductionStatus;
import com.rentsafe.deposit.model.DepositClaim;
import com.rentsafe.deposit.model.DepositClaimStatus;
import com.rentsafe.deposit.model.DepositSettlement;
import com.rentsafe.deposit.model.SettlementDeduction;
import com.rentsafe.deposit.model.SettlementStatus;
import com.rentsafe.deposit.repository.DepositClaimRepository;
import com.rentsafe.deposit.repository.DepositSettlementRepository;
import com.rentsafe.evidence.model.EvidenceItem;
import com.rentsafe.evidence.repository.EvidenceRepository;
import com.rentsafe.inspection.model.ChecklistItem;
import com.rentsafe.inspection.model.ConditionRating;
import com.rentsafe.inspection.model.Inspection;
import com.rentsafe.inspection.model.InspectionRoom;
import com.rentsafe.inspection.model.InspectionStatus;
import com.rentsafe.inspection.model.InspectionType;
import com.rentsafe.inspection.model.RoomCategory;
import com.rentsafe.inspection.repository.InspectionRepository;
import com.rentsafe.maintenance.model.MaintenanceRequest;
import com.rentsafe.maintenance.model.MaintenanceStatus;
import com.rentsafe.maintenance.repository.MaintenanceRepository;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.repository.PropertyRepository;
import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalStatus;
import com.rentsafe.rental.repository.RentalRepository;
import com.rentsafe.report.dto.ReportDtos.DashboardSummaryDto;
import com.rentsafe.report.dto.ReportDtos.DepositReportSummaryDto;
import com.rentsafe.report.dto.ReportDtos.InspectionComparisonDto;
import com.rentsafe.report.dto.ReportDtos.InspectionSummaryDto;
import com.rentsafe.report.dto.ReportDtos.ReportKind;
import com.rentsafe.report.dto.ReportDtos.RoomComparisonItemDto;
import com.rentsafe.report.dto.ReportDtos.RoomConditionBreakdownDto;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Role-scoped analytics, condition comparison, and formula-safe CSV export service.
 * Deposit claims and settlement deductions are always aggregated separately to prevent double-counting.
 */
@Service
public class ReportService {

    private static final BigDecimal ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

    private final PropertyRepository propertyRepository;
    private final RentalRepository rentalRepository;
    private final MaintenanceRepository maintenanceRepository;
    private final InspectionRepository inspectionRepository;
    private final EvidenceRepository evidenceRepository;
    private final DepositClaimRepository claimRepository;
    private final DepositSettlementRepository settlementRepository;

    public ReportService(
            PropertyRepository propertyRepository,
            RentalRepository rentalRepository,
            MaintenanceRepository maintenanceRepository,
            InspectionRepository inspectionRepository,
            EvidenceRepository evidenceRepository,
            DepositClaimRepository claimRepository,
            DepositSettlementRepository settlementRepository) {
        this.propertyRepository = propertyRepository;
        this.rentalRepository = rentalRepository;
        this.maintenanceRepository = maintenanceRepository;
        this.inspectionRepository = inspectionRepository;
        this.evidenceRepository = evidenceRepository;
        this.claimRepository = claimRepository;
        this.settlementRepository = settlementRepository;
    }

    public DashboardSummaryDto getDashboardSummary(
            String propertyId,
            LocalDate fromDate,
            LocalDate toDate,
            AuthenticatedUser actor) {
        validateDateRange(fromDate, toDate);

        List<Property> properties = visibleProperties(propertyId, actor);
        List<Rental> rentals = visibleRentals(propertyId, fromDate, toDate, actor);
        List<MaintenanceRequest> maintenance = visibleMaintenance(propertyId, fromDate, toDate, actor);
        List<Inspection> inspections = visibleInspections(propertyId, fromDate, toDate, actor);
        List<EvidenceItem> evidence = visibleEvidence(propertyId, fromDate, toDate, actor);

        long activeRentals = rentals.stream().filter(r -> r.status() == RentalStatus.ACTIVE).count();
        long endingSoonRentals = rentals.stream().filter(r -> r.status() == RentalStatus.ENDING_SOON).count();
        long pendingMaint = maintenance.stream().filter(m -> m.status() == MaintenanceStatus.PENDING).count();
        long inProgressMaint = maintenance.stream().filter(m -> m.status() == MaintenanceStatus.IN_PROGRESS).count();
        long completedMaint = maintenance.stream().filter(m -> m.status() == MaintenanceStatus.COMPLETED).count();

        return new DashboardSummaryDto(
                properties.size(),
                rentals.size(),
                activeRentals,
                endingSoonRentals,
                pendingMaint,
                inProgressMaint,
                completedMaint,
                evidence.size(),
                buildInspectionSummary(inspections),
                buildDepositSummary(propertyId, fromDate, toDate, actor)
        );
    }

    public InspectionSummaryDto getInspectionSummary(
            String propertyId,
            LocalDate fromDate,
            LocalDate toDate,
            AuthenticatedUser actor) {
        validateDateRange(fromDate, toDate);
        return buildInspectionSummary(visibleInspections(propertyId, fromDate, toDate, actor));
    }

    public RoomConditionBreakdownDto getInspectionBreakdown(String inspectionId, AuthenticatedUser actor) {
        Inspection inspection = inspectionRepository.findById(inspectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Inspection not found."));
        if (!canAccessInspection(inspection, actor)) {
            throw new ForbiddenException("You do not have permission to view this inspection report.");
        }

        Map<ConditionRating, Integer> byCondition = new EnumMap<>(ConditionRating.class);
        for (ConditionRating rating : ConditionRating.values()) {
            byCondition.put(rating, 0);
        }

        int totalItems = 0;
        int completedItems = 0;
        for (InspectionRoom room : inspection.rooms()) {
            if (room.condition() != null) {
                byCondition.merge(room.condition(), 1, Integer::sum);
            }
            for (ChecklistItem item : room.items()) {
                totalItems++;
                if (item.completed()) {
                    completedItems++;
                }
            }
        }

        int completionPct = totalItems == 0 ? 0 : (int) Math.round((completedItems * 100.0) / totalItems);
        long evidenceCount = evidenceRepository.findAll().stream()
                .filter(ev -> inspection.id().equals(ev.inspectionId()))
                .count();

        return new RoomConditionBreakdownDto(
                inspection.id(),
                inspection.rooms().size(),
                totalItems,
                completedItems,
                completionPct,
                evidenceCount,
                byCondition
        );
    }

    public List<InspectionComparisonDto> getComparisons(
            String propertyId,
            String rentalId,
            AuthenticatedUser actor) {
        List<Inspection> inspections = visibleInspections(propertyId, null, null, actor).stream()
                .filter(i -> rentalId == null || rentalId.isBlank() || rentalId.trim().equals(i.rentalId()))
                .toList();

        Map<String, List<Inspection>> byRental = inspections.stream()
                .filter(i -> i.rentalId() != null && !i.rentalId().isBlank())
                .collect(Collectors.groupingBy(Inspection::rentalId, LinkedHashMap::new, Collectors.toList()));

        Map<String, Long> evidenceByInspectionAndRoom = evidenceRepository.findAll().stream()
                .filter(ev -> ev.inspectionId() != null && ev.roomId() != null)
                .collect(Collectors.groupingBy(ev -> ev.inspectionId() + "::" + ev.roomId(), Collectors.counting()));

        List<InspectionComparisonDto> comparisons = new ArrayList<>();
        for (Map.Entry<String, List<Inspection>> entry : byRental.entrySet()) {
            List<Inspection> group = entry.getValue();
            Inspection moveIn = group.stream()
                    .filter(i -> i.type() == InspectionType.MOVE_IN)
                    .max(Comparator.comparing(Inspection::scheduledDate).thenComparing(Inspection::updatedAt))
                    .orElse(null);
            Inspection moveOut = group.stream()
                    .filter(i -> i.type() == InspectionType.MOVE_OUT)
                    .max(Comparator.comparing(Inspection::scheduledDate).thenComparing(Inspection::updatedAt))
                    .orElse(null);

            if (moveIn == null && moveOut == null) {
                continue;
            }
            Inspection ref = moveOut != null ? moveOut : moveIn;

            Map<String, InspectionRoom> moveInRooms = indexRooms(moveIn);
            Map<String, InspectionRoom> moveOutRooms = indexRooms(moveOut);
            List<String> keys = new ArrayList<>(moveInRooms.keySet());
            for (String k : moveOutRooms.keySet()) {
                if (!keys.contains(k)) {
                    keys.add(k);
                }
            }

            List<RoomComparisonItemDto> roomItems = new ArrayList<>();
            int degradedCount = 0;
            for (String key : keys) {
                InspectionRoom inRoom = moveInRooms.get(key);
                InspectionRoom outRoom = moveOutRooms.get(key);
                RoomCategory category = outRoom != null ? outRoom.category() : inRoom.category();
                String roomName = outRoom != null ? outRoom.name() : inRoom.name();
                ConditionRating inCond = inRoom != null ? inRoom.condition() : null;
                ConditionRating outCond = outRoom != null ? outRoom.condition() : null;
                boolean degraded = isDegraded(inCond, outCond);
                if (degraded) {
                    degradedCount++;
                }
                long inEv = (moveIn != null && inRoom != null)
                        ? evidenceByInspectionAndRoom.getOrDefault(moveIn.id() + "::" + inRoom.id(), 0L)
                        : 0L;
                long outEv = (moveOut != null && outRoom != null)
                        ? evidenceByInspectionAndRoom.getOrDefault(moveOut.id() + "::" + outRoom.id(), 0L)
                        : 0L;

                roomItems.add(new RoomComparisonItemDto(category, roomName, inCond, outCond, degraded, inEv, outEv));
            }

            comparisons.add(new InspectionComparisonDto(
                    entry.getKey(),
                    ref.propertyId(),
                    ref.propertyName(),
                    ref.unitNumber(),
                    moveIn != null ? moveIn.id() : null,
                    moveIn != null ? moveIn.scheduledDate() : null,
                    moveOut != null ? moveOut.id() : null,
                    moveOut != null ? moveOut.scheduledDate() : null,
                    degradedCount,
                    roomItems
            ));
        }
        return comparisons;
    }

    public DepositReportSummaryDto getDepositSummary(
            String propertyId,
            LocalDate fromDate,
            LocalDate toDate,
            AuthenticatedUser actor) {
        validateDateRange(fromDate, toDate);
        return buildDepositSummary(propertyId, fromDate, toDate, actor);
    }

    public String exportCsv(
            ReportKind kind,
            String propertyId,
            LocalDate fromDate,
            LocalDate toDate,
            AuthenticatedUser actor) {
        if (kind == null) {
            throw new BadRequestException("Report kind is required.");
        }
        validateDateRange(fromDate, toDate);

        return switch (kind) {
            case PROPERTY -> {
                List<String> headers = List.of("ID", "Name", "Type", "City", "State", "Bedrooms", "Bathrooms", "Default Rent", "Security Deposit", "Status");
                List<List<Object>> rows = visibleProperties(propertyId, actor).stream()
                        .map(p -> List.<Object>of(
                                p.id(), p.name(), p.type().getValue(), p.city(), p.state(),
                                p.bedrooms(), p.bathrooms(), p.monthlyRentDefault(), p.securityDeposit(),
                                p.status().getValue()))
                        .toList();
                yield CsvExportUtil.buildCsv(headers, rows);
            }
            case RENTAL -> {
                List<String> headers = List.of("ID", "Property", "Unit", "Tenant", "Start Date", "End Date", "Monthly Rent", "Security Deposit", "Status");
                List<List<Object>> rows = visibleRentals(propertyId, fromDate, toDate, actor).stream()
                        .map(r -> List.<Object>of(
                                r.id(), r.propertyName(), r.unitNumber(), r.tenantName(),
                                r.startDate(), r.endDate(), r.monthlyRent(), r.securityDeposit(),
                                r.status().getValue()))
                        .toList();
                yield CsvExportUtil.buildCsv(headers, rows);
            }
            case INSPECTION -> {
                List<String> headers = List.of("ID", "Title", "Type", "Property", "Unit", "Scheduled Date", "Status", "Rooms");
                List<List<Object>> rows = visibleInspections(propertyId, fromDate, toDate, actor).stream()
                        .map(i -> List.<Object>of(
                                i.id(), i.title(), i.type().getValue(), i.propertyName(),
                                i.unitNumber(), i.scheduledDate(), i.status().getValue(), i.rooms().size()))
                        .toList();
                yield CsvExportUtil.buildCsv(headers, rows);
            }
            case MAINTENANCE -> {
                List<String> headers = List.of("ID", "Property", "Room", "Title", "Priority", "Status", "Requested By", "Created At");
                List<List<Object>> rows = visibleMaintenance(propertyId, fromDate, toDate, actor).stream()
                        .map(m -> List.<Object>of(
                                m.id(), m.propertyName(), m.roomName(), m.title(),
                                m.priority().getValue(), m.status().getValue(), m.requestedByName(), m.createdAt()))
                        .toList();
                yield CsvExportUtil.buildCsv(headers, rows);
            }
            case COMPARISON -> {
                List<String> headers = List.of("Rental ID", "Property", "Unit", "Category", "Room", "Move-In Condition", "Move-Out Condition", "Degraded");
                List<List<Object>> rows = new ArrayList<>();
                for (InspectionComparisonDto c : getComparisons(propertyId, null, actor)) {
                    for (RoomComparisonItemDto r : c.rooms()) {
                        rows.add(List.of(
                                c.rentalId(), c.propertyName(), c.unitNumber(), r.category().getValue(), r.roomName(),
                                r.moveInCondition() != null ? r.moveInCondition().getValue() : "N/A",
                                r.moveOutCondition() != null ? r.moveOutCondition().getValue() : "N/A",
                                r.degraded() ? "Yes" : "No"));
                    }
                }
                yield CsvExportUtil.buildCsv(headers, rows);
            }
            case DEPOSIT -> {
                List<String> headers = List.of("ID", "Rental ID", "Property", "Unit", "Tenant", "Category", "Title", "Amount", "Status");
                List<List<Object>> rows = visibleClaims(propertyId, fromDate, toDate, actor).stream()
                        .map(c -> List.<Object>of(
                                c.id(), c.rentalId(), c.propertyName(), c.unitNumber(), c.tenantName(),
                                c.roomCategory().getValue(), c.title(), c.amount(), c.status().getValue()))
                        .toList();
                yield CsvExportUtil.buildCsv(headers, rows);
            }
            case SETTLEMENT -> {
                List<String> headers = List.of("ID", "Rental ID", "Property", "Unit", "Tenant", "Move-Out Date", "Security Deposit", "Total Deductions", "Refundable Amount", "Status");
                List<List<Object>> rows = visibleSettlements(propertyId, fromDate, toDate, actor).stream()
                        .map(s -> {
                            BigDecimal totalDed = sumDeductions(s);
                            BigDecimal refundable = normalizeMoney(s.securityDeposit()).subtract(totalDed).max(ZERO);
                            return List.<Object>of(
                                    s.id(), s.rentalId(), s.propertyName(), s.unitNumber(), s.tenantName(),
                                    s.moveOutDate(), s.securityDeposit(), totalDed, refundable, s.status().getValue());
                        })
                        .toList();
                yield CsvExportUtil.buildCsv(headers, rows);
            }
        };
    }

    private InspectionSummaryDto buildInspectionSummary(List<Inspection> inspections) {
        long moveIn = 0;
        long moveOut = 0;
        long confirmed = 0;
        long pending = 0;
        long disputed = 0;
        for (Inspection insp : inspections) {
            if (insp.type() == InspectionType.MOVE_IN) {
                moveIn++;
            } else if (insp.type() == InspectionType.MOVE_OUT) {
                moveOut++;
            }
            if (insp.status() == InspectionStatus.ACKNOWLEDGED) {
                confirmed++;
            } else if (insp.status() == InspectionStatus.CHANGES_REQUESTED) {
                disputed++;
            } else {
                pending++;
            }
        }
        return new InspectionSummaryDto(inspections.size(), moveIn, moveOut, confirmed, pending, disputed);
    }

    private DepositReportSummaryDto buildDepositSummary(
            String propertyId,
            LocalDate fromDate,
            LocalDate toDate,
            AuthenticatedUser actor) {
        List<DepositClaim> claims = visibleClaims(propertyId, fromDate, toDate, actor);
        BigDecimal activeClaimed = ZERO;
        BigDecimal approvedOrSettled = ZERO;
        BigDecimal disputed = ZERO;
        for (DepositClaim c : claims) {
            BigDecimal amt = normalizeMoney(c.amount());
            if (c.status() != DepositClaimStatus.REJECTED) {
                activeClaimed = activeClaimed.add(amt);
            }
            if (c.status() == DepositClaimStatus.APPROVED || c.status() == DepositClaimStatus.SETTLED) {
                approvedOrSettled = approvedOrSettled.add(amt);
            }
            if (c.status() == DepositClaimStatus.DISPUTED) {
                disputed = disputed.add(amt);
            }
        }

        List<DepositSettlement> settlements = visibleSettlements(propertyId, fromDate, toDate, actor);
        long finalizedCount = 0;
        BigDecimal totalDeposits = ZERO;
        BigDecimal totalDeductions = ZERO;
        BigDecimal totalRefundable = ZERO;
        long activeDisputes = 0;
        for (DepositSettlement s : settlements) {
            if (s.status() == SettlementStatus.FINALIZED) {
                finalizedCount++;
            }
            BigDecimal dep = normalizeMoney(s.securityDeposit()).max(ZERO);
            BigDecimal ded = sumDeductions(s);
            totalDeposits = totalDeposits.add(dep);
            totalDeductions = totalDeductions.add(ded);
            totalRefundable = totalRefundable.add(dep.subtract(ded).max(ZERO));
            activeDisputes += s.deductions().stream()
                    .filter(d -> d.status() == DeductionStatus.DISPUTED || d.status() == DeductionStatus.OWNER_RESPONDED)
                    .count();
        }

        return new DepositReportSummaryDto(
                claims.size(),
                activeClaimed,
                approvedOrSettled,
                disputed,
                settlements.size(),
                finalizedCount,
                totalDeposits,
                totalDeductions,
                totalRefundable,
                activeDisputes
        );
    }

    private List<Property> visibleProperties(String propertyId, AuthenticatedUser actor) {
        return propertyRepository.findAll().stream()
                .filter(p -> propertyId == null || propertyId.isBlank() || p.id().equals(propertyId.trim()))
                .filter(p -> switch (actor.role()) {
                    case ADMIN -> true;
                    case OWNER -> actor.id().equals(p.ownerId());
                    case MANAGER -> actor.id().equals(p.managerId());
                    case TENANT -> rentalRepository.findAll().stream()
                            .anyMatch(r -> actor.id().equals(r.tenantId()) && p.id().equals(r.propertyId()));
                })
                .toList();
    }

    private List<Rental> visibleRentals(String propertyId, LocalDate fromDate, LocalDate toDate, AuthenticatedUser actor) {
        return rentalRepository.findAll().stream()
                .filter(r -> propertyId == null || propertyId.isBlank() || r.propertyId().equals(propertyId.trim()))
                .filter(r -> inDateRange(r.startDate(), fromDate, toDate))
                .filter(r -> switch (actor.role()) {
                    case ADMIN -> true;
                    case OWNER -> actor.id().equals(r.ownerId());
                    case MANAGER -> isCurrentPropertyManager(r.propertyId(), actor);
                    case TENANT -> actor.id().equals(r.tenantId());
                })
                .toList();
    }

    private List<MaintenanceRequest> visibleMaintenance(String propertyId, LocalDate fromDate, LocalDate toDate, AuthenticatedUser actor) {
        return maintenanceRepository.findAll().stream()
                .filter(m -> propertyId == null || propertyId.isBlank() || m.propertyId().equals(propertyId.trim()))
                .filter(m -> inInstantDateRange(m.createdAt(), fromDate, toDate))
                .filter(m -> switch (actor.role()) {
                    case ADMIN -> true;
                    case OWNER -> actor.id().equals(m.ownerId());
                    case MANAGER -> isCurrentPropertyManager(m.propertyId(), actor);
                    case TENANT -> actor.id().equals(m.requestedById());
                })
                .toList();
    }

    private List<Inspection> visibleInspections(String propertyId, LocalDate fromDate, LocalDate toDate, AuthenticatedUser actor) {
        return inspectionRepository.findAll().stream()
                .filter(i -> propertyId == null || propertyId.isBlank() || i.propertyId().equals(propertyId.trim()))
                .filter(i -> inDateRange(i.scheduledDate(), fromDate, toDate))
                .filter(i -> canAccessInspection(i, actor))
                .toList();
    }

    private List<EvidenceItem> visibleEvidence(String propertyId, LocalDate fromDate, LocalDate toDate, AuthenticatedUser actor) {
        return evidenceRepository.findAll().stream()
                .filter(ev -> propertyId == null || propertyId.isBlank() || ev.propertyId().equals(propertyId.trim()))
                .filter(ev -> inInstantDateRange(ev.uploadedAt(), fromDate, toDate))
                .filter(ev -> inspectionRepository.findById(ev.inspectionId())
                        .map(insp -> canAccessInspection(insp, actor))
                        .orElse(false))
                .toList();
    }

    private List<DepositClaim> visibleClaims(String propertyId, LocalDate fromDate, LocalDate toDate, AuthenticatedUser actor) {
        return claimRepository.findAll().stream()
                .filter(c -> propertyId == null || propertyId.isBlank() || c.propertyId().equals(propertyId.trim()))
                .filter(c -> inInstantDateRange(c.createdAt(), fromDate, toDate))
                .filter(c -> switch (actor.role()) {
                    case ADMIN -> true;
                    case OWNER -> actor.id().equals(c.ownerId());
                    case MANAGER -> isCurrentPropertyManager(c.propertyId(), actor);
                    case TENANT -> actor.id().equals(c.tenantId());
                })
                .toList();
    }

    private List<DepositSettlement> visibleSettlements(String propertyId, LocalDate fromDate, LocalDate toDate, AuthenticatedUser actor) {
        return settlementRepository.findAll().stream()
                .filter(s -> propertyId == null || propertyId.isBlank() || s.propertyId().equals(propertyId.trim()))
                .filter(s -> inDateRange(s.moveOutDate(), fromDate, toDate))
                .filter(s -> switch (actor.role()) {
                    case ADMIN -> true;
                    case OWNER -> actor.id().equals(s.ownerId());
                    case MANAGER -> isCurrentPropertyManager(s.propertyId(), actor);
                    case TENANT -> actor.id().equals(s.tenantId());
                })
                .toList();
    }

    private boolean canAccessInspection(Inspection inspection, AuthenticatedUser actor) {
        return switch (actor.role()) {
            case ADMIN -> true;
            case OWNER -> actor.id().equals(inspection.ownerId());
            case MANAGER -> isCurrentPropertyManager(inspection.propertyId(), actor);
            case TENANT -> actor.id().equals(inspection.tenantId());
        };
    }

    private boolean isCurrentPropertyManager(String propertyId, AuthenticatedUser actor) {
        return propertyRepository.findById(propertyId)
                .map(Property::managerId)
                .filter(Objects::nonNull)
                .filter(managerId -> actor.id().equals(managerId))
                .isPresent();
    }

    private Map<String, InspectionRoom> indexRooms(Inspection inspection) {
        Map<String, InspectionRoom> map = new LinkedHashMap<>();
        if (inspection == null) {
            return map;
        }
        for (InspectionRoom room : inspection.rooms()) {
            String key = room.category().name() + "::" + room.name().trim().toLowerCase(Locale.ROOT);
            map.putIfAbsent(key, room);
        }
        return map;
    }

    private boolean isDegraded(ConditionRating moveIn, ConditionRating moveOut) {
        if (moveIn == null || moveOut == null) {
            return false;
        }
        return severity(moveOut) > severity(moveIn);
    }

    private int severity(ConditionRating rating) {
        return switch (rating) {
            case EXCELLENT -> 0;
            case GOOD -> 1;
            case FAIR -> 2;
            case DAMAGED -> 3;
        };
    }

    private BigDecimal sumDeductions(DepositSettlement settlement) {
        return settlement.deductions().stream()
                .map(SettlementDeduction::amount)
                .map(this::normalizeMoney)
                .filter(a -> a.compareTo(BigDecimal.ZERO) > 0)
                .reduce(ZERO, BigDecimal::add);
    }

    private BigDecimal normalizeMoney(BigDecimal raw) {
        return raw == null ? ZERO : raw.setScale(2, RoundingMode.HALF_UP);
    }

    private void validateDateRange(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new BadRequestException("fromDate must not be after toDate.");
        }
    }

    private boolean inDateRange(LocalDate date, LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null && toDate == null) {
            return true;
        }
        if (date == null) {
            return false;
        }
        if (fromDate != null && date.isBefore(fromDate)) {
            return false;
        }
        return toDate == null || !date.isAfter(toDate);
    }

    private boolean inInstantDateRange(Instant instant, LocalDate fromDate, LocalDate toDate) {
        if (fromDate == null && toDate == null) {
            return true;
        }
        if (instant == null) {
            return false;
        }
        return inDateRange(instant.atZone(ZoneOffset.UTC).toLocalDate(), fromDate, toDate);
    }
}
