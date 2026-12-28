package com.rentsafe.deposit.controller;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.deposit.dto.CreateDepositClaimRequest;
import com.rentsafe.deposit.dto.DepositClaimDto;
import com.rentsafe.deposit.dto.RentalDepositSummaryDto;
import com.rentsafe.deposit.dto.TenantClaimResponseRequest;
import com.rentsafe.deposit.dto.UpdateClaimStatusRequest;
import com.rentsafe.deposit.dto.UpdateDepositClaimRequest;
import com.rentsafe.deposit.model.DepositClaimStatus;
import com.rentsafe.deposit.service.DepositClaimService;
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
@RequestMapping("/api/v1/deposits")
public class DepositClaimController {

    private final DepositClaimService depositClaimService;

    public DepositClaimController(DepositClaimService depositClaimService) {
        this.depositClaimService = depositClaimService;
    }

    @GetMapping("/claims")
    public ResponseEntity<ApiResponse<PagedResponse<DepositClaimDto>>> list(
            @RequestParam(required = false) String rentalId,
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) DepositClaimStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        PagedResponse<DepositClaimDto> result = depositClaimService.list(rentalId, propertyId, status, page, size, actor);
        return ResponseEntity.ok(ApiResponse.ok(result));
    }

    @GetMapping("/claims/{id}")
    public ResponseEntity<ApiResponse<DepositClaimDto>> getById(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(ApiResponse.ok(depositClaimService.getById(id, actor)));
    }

    @GetMapping("/rentals/{rentalId}/summary")
    public ResponseEntity<ApiResponse<RentalDepositSummaryDto>> getRentalSummary(
            @PathVariable String rentalId,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(ApiResponse.ok(depositClaimService.getRentalSummary(rentalId, actor)));
    }

    @PostMapping("/claims")
    public ResponseEntity<ApiResponse<DepositClaimDto>> create(
            @Valid @RequestBody CreateDepositClaimRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        DepositClaimDto created = depositClaimService.create(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created, "Deposit claim created."));
    }

    @PatchMapping("/claims/{id}")
    public ResponseEntity<ApiResponse<DepositClaimDto>> update(
            @PathVariable String id,
            @Valid @RequestBody UpdateDepositClaimRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ResponseEntity.ok(ApiResponse.ok(depositClaimService.update(id, request, actor), "Deposit claim updated."));
    }

    @PostMapping("/claims/{id}/tenant-response")
    public ResponseEntity<ApiResponse<DepositClaimDto>> respondAsTenant(
            @PathVariable String id,
            @Valid @RequestBody TenantClaimResponseRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        DepositClaimDto updated = depositClaimService.respondAsTenant(id, request, actor);
        return ResponseEntity.ok(ApiResponse.ok(updated, "Claim marked as " + updated.status().getValue() + "."));
    }

    @PatchMapping("/claims/{id}/status")
    public ResponseEntity<ApiResponse<DepositClaimDto>> updateStatus(
            @PathVariable String id,
            @Valid @RequestBody UpdateClaimStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        DepositClaimDto updated = depositClaimService.updateStatus(id, request, actor);
        return ResponseEntity.ok(ApiResponse.ok(updated, "Claim marked as " + updated.status().getValue() + "."));
    }

    @DeleteMapping("/claims/{id}")
    public ResponseEntity<ApiResponse<Boolean>> delete(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        depositClaimService.delete(id, actor);
        return ResponseEntity.ok(ApiResponse.ok(true, "Deposit claim deleted."));
    }
}
