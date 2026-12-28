package com.rentsafe.rental.controller;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.rental.dto.ActiveDepositSummaryDto;
import com.rentsafe.rental.dto.CreateRentalRequest;
import com.rentsafe.rental.dto.RentalDto;
import com.rentsafe.rental.dto.UpdateRentalRequest;
import com.rentsafe.rental.model.RentalStatus;
import com.rentsafe.rental.service.RentalService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rentals")
public class RentalController {

    private final RentalService rentalService;

    public RentalController(RentalService rentalService) {
        this.rentalService = rentalService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RentalDto>> create(
            @Valid @RequestBody CreateRentalRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        RentalDto created = rentalService.create(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created, "Rental created successfully."));
    }

    @GetMapping
    public ApiResponse<PagedResponse<RentalDto>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @AuthenticationPrincipal AuthenticatedUser actor) {

        RentalStatus parsedStatus = null;
        if (status != null && !status.isBlank()) {
            try {
                parsedStatus = RentalStatus.fromValue(status);
            } catch (IllegalArgumentException ex) {
                throw new BadRequestException("Unsupported rental status: " + status);
            }
        }

        return ApiResponse.ok(rentalService.list(parsedStatus, propertyId, search, page, size, sortBy, sortDir, actor));
    }

    @GetMapping("/deposits/total")
    public ApiResponse<ActiveDepositSummaryDto> totalActiveDeposits(
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(rentalService.calculateTotalActiveDeposits(actor));
    }

    @GetMapping("/{id}")
    public ApiResponse<RentalDto> getById(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(rentalService.getById(id, actor));
    }

    @PutMapping("/{id}")
    public ApiResponse<RentalDto> replace(
            @PathVariable String id,
            @Valid @RequestBody UpdateRentalRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(rentalService.update(id, request, actor), "Rental updated successfully.");
    }

    @PatchMapping("/{id}")
    public ApiResponse<RentalDto> update(
            @PathVariable String id,
            @Valid @RequestBody UpdateRentalRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(rentalService.update(id, request, actor), "Rental updated successfully.");
    }

    @PostMapping("/{id}/end")
    public ApiResponse<RentalDto> endRental(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(rentalService.endRental(id, actor), "Rental marked as ended.");
    }
}
