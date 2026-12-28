package com.rentsafe.deposit.controller;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.deposit.dto.AddDeductionRequest;
import com.rentsafe.deposit.dto.CreateSettlementRequest;
import com.rentsafe.deposit.dto.DepositSettlementDto;
import com.rentsafe.deposit.dto.OwnerDisputeResponseRequest;
import com.rentsafe.deposit.dto.ResolveDeductionRequest;
import com.rentsafe.deposit.dto.TenantDeductionResponseRequest;
import com.rentsafe.deposit.dto.UpdateDeductionRequest;
import com.rentsafe.deposit.model.SettlementStatus;
import com.rentsafe.deposit.service.DepositSettlementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/settlements")
public class DepositSettlementController {

    private final DepositSettlementService settlementService;

    public DepositSettlementController(DepositSettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<PagedResponse<DepositSettlementDto>>> list(
            @RequestParam(required = false) String rentalId,
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) SettlementStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        PagedResponse<DepositSettlementDto> result = settlementService.list(rentalId, propertyId, status, page, size, actor);
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<DepositSettlementDto>> getById(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(ApiResponse.ok(settlementService.getById(id, actor)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<DepositSettlementDto>> create(
            @Valid @RequestBody CreateSettlementRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        DepositSettlementDto created = settlementService.create(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created, "Deposit settlement created."));
    }

    @PostMapping("/{id}/deductions")
    public ResponseEntity<ApiResponse<DepositSettlementDto>> addDeduction(
            @PathVariable String id,
            @Valid @RequestBody AddDeductionRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(settlementService.addDeduction(id, request, actor), "Deduction added."));
    }

    @PatchMapping("/{id}/deductions/{deductionId}")
    public ResponseEntity<ApiResponse<DepositSettlementDto>> updateDeduction(
            @PathVariable String id,
            @PathVariable String deductionId,
            @Valid @RequestBody UpdateDeductionRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(
                ApiResponse.ok(settlementService.updateDeduction(id, deductionId, request, actor), "Deduction updated."));
    }

    @DeleteMapping("/{id}/deductions/{deductionId}")
    public ResponseEntity<ApiResponse<DepositSettlementDto>> removeDeduction(
            @PathVariable String id,
            @PathVariable String deductionId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(
                ApiResponse.ok(settlementService.removeDeduction(id, deductionId, actor), "Deduction removed."));
    }

    @PostMapping("/{id}/submit")
    public ResponseEntity<ApiResponse<DepositSettlementDto>> submitForReview(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(
                ApiResponse.ok(settlementService.submitForReview(id, actor), "Settlement sent for tenant review."));
    }

    @PostMapping("/{id}/deductions/{deductionId}/tenant-response")
    public ResponseEntity<ApiResponse<DepositSettlementDto>> tenantRespondDeduction(
            @PathVariable String id,
            @PathVariable String deductionId,
            @Valid @RequestBody TenantDeductionResponseRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(
                ApiResponse.ok(settlementService.tenantRespondDeduction(id, deductionId, request, actor),
                        "Deduction response recorded."));
    }

    @PostMapping("/{id}/deductions/{deductionId}/owner-response")
    public ResponseEntity<ApiResponse<DepositSettlementDto>> ownerRespondDispute(
            @PathVariable String id,
            @PathVariable String deductionId,
            @Valid @RequestBody OwnerDisputeResponseRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(
                ApiResponse.ok(settlementService.ownerRespondDispute(id, deductionId, request, actor),
                        "Response recorded."));
    }

    @PostMapping("/{id}/deductions/{deductionId}/resolve")
    public ResponseEntity<ApiResponse<DepositSettlementDto>> resolveDeduction(
            @PathVariable String id,
            @PathVariable String deductionId,
            @Valid @RequestBody(required = false) ResolveDeductionRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(
                ApiResponse.ok(settlementService.resolveDeduction(id, deductionId, request, actor),
                        "Dispute marked as Resolved."));
    }

    @PostMapping("/{id}/finalize")
    public ResponseEntity<ApiResponse<DepositSettlementDto>> finalizeSettlement(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(
                ApiResponse.ok(settlementService.finalizeSettlement(id, actor), "Settlement finalized."));
    }
}
