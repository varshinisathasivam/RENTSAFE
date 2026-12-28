package com.rentsafe.rental.controller;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.rental.dto.AgreementDto;
import com.rentsafe.rental.dto.AgreementRequest;
import com.rentsafe.rental.dto.SignAgreementRequest;
import com.rentsafe.rental.model.AgreementStatus;
import com.rentsafe.rental.service.RentalAgreementService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/agreements")
public class RentalAgreementController {

    private final RentalAgreementService agreementService;

    public RentalAgreementController(RentalAgreementService agreementService) {
        this.agreementService = agreementService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<AgreementDto>> createDraft(
            @Valid @RequestBody AgreementRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        AgreementDto created = agreementService.createDraft(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created, "Draft agreement saved."));
    }

    @GetMapping
    public ApiResponse<PagedResponse<AgreementDto>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthenticatedUser actor) {

        AgreementStatus parsedStatus = null;
        if (status != null && !status.isBlank()) {
            try {
                parsedStatus = AgreementStatus.fromValue(status);
            } catch (IllegalArgumentException ex) {
                throw new BadRequestException("Unsupported agreement status: " + status);
            }
        }

        return ApiResponse.ok(agreementService.list(parsedStatus, propertyId, search, page, size, actor));
    }

    @GetMapping("/{id}")
    public ApiResponse<AgreementDto> getById(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(agreementService.getById(id, actor));
    }

    @PutMapping("/{id}")
    public ApiResponse<AgreementDto> updateDraft(
            @PathVariable String id,
            @Valid @RequestBody AgreementRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(agreementService.updateDraft(id, request, actor), "Draft agreement updated.");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Boolean> deleteDraft(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        agreementService.deleteDraft(id, actor);
        return ApiResponse.ok(true, "Draft agreement deleted.");
    }

    @PostMapping("/{id}/submit")
    public ApiResponse<AgreementDto> submitForSignature(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(
                agreementService.submitForSignature(id, actor),
                "Agreement submitted for signature."
        );
    }

    @PostMapping("/{id}/sign")
    public ApiResponse<AgreementDto> sign(
            @PathVariable String id,
            @Valid @RequestBody SignAgreementRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        AgreementDto signed = agreementService.sign(id, request, actor);
        String message = signed.status() == AgreementStatus.SIGNED
                ? "Agreement fully signed (demo record)."
                : "Your demo signature has been recorded.";
        return ApiResponse.ok(signed, message);
    }
}
