package com.rentsafe.report.controller;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.report.dto.ReportDtos.DashboardSummaryDto;
import com.rentsafe.report.dto.ReportDtos.DepositReportSummaryDto;
import com.rentsafe.report.dto.ReportDtos.InspectionComparisonDto;
import com.rentsafe.report.dto.ReportDtos.InspectionSummaryDto;
import com.rentsafe.report.dto.ReportDtos.ReportKind;
import com.rentsafe.report.dto.ReportDtos.RoomConditionBreakdownDto;
import com.rentsafe.report.service.ReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping("/dashboard")
    public ResponseEntity<ApiResponse<DashboardSummaryDto>> getDashboard(
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getDashboardSummary(propertyId, fromDate, toDate, actor)));
    }

    @GetMapping("/inspections/summary")
    public ResponseEntity<ApiResponse<InspectionSummaryDto>> getInspectionSummary(
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getInspectionSummary(propertyId, fromDate, toDate, actor)));
    }

    @GetMapping("/inspections/{id}/breakdown")
    public ResponseEntity<ApiResponse<RoomConditionBreakdownDto>> getInspectionBreakdown(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getInspectionBreakdown(id, actor)));
    }

    @GetMapping("/comparisons")
    public ResponseEntity<ApiResponse<List<InspectionComparisonDto>>> getComparisons(
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) String rentalId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getComparisons(propertyId, rentalId, actor)));
    }

    @GetMapping("/deposits/summary")
    public ResponseEntity<ApiResponse<DepositReportSummaryDto>> getDepositSummary(
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(ApiResponse.ok(reportService.getDepositSummary(propertyId, fromDate, toDate, actor)));
    }

    @GetMapping("/export/csv")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam String kind,
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        ReportKind parsedKind = ReportKind.fromValue(kind);
        if (parsedKind == null) {
            throw new com.rentsafe.common.exception.BadRequestException("Report kind is required.");
        }
        String csv = reportService.exportCsv(parsedKind, propertyId, fromDate, toDate, actor);
        String filename = "rentsafe-" + parsedKind.getValue() + "-report.csv";
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header("X-Content-Type-Options", "nosniff")
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }
}
