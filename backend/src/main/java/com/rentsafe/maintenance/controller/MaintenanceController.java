package com.rentsafe.maintenance.controller;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.maintenance.dto.AddMaintenanceCommentRequest;
import com.rentsafe.maintenance.dto.CreateMaintenanceRequest;
import com.rentsafe.maintenance.dto.MaintenanceDto;
import com.rentsafe.maintenance.dto.UpdateMaintenanceStatusRequest;
import com.rentsafe.maintenance.model.MaintenancePriority;
import com.rentsafe.maintenance.model.MaintenanceStatus;
import com.rentsafe.maintenance.service.MaintenanceService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.function.Function;

@RestController
@RequestMapping("/api/v1/maintenance")
public class MaintenanceController {

    private final MaintenanceService maintenanceService;

    public MaintenanceController(MaintenanceService maintenanceService) {
        this.maintenanceService = maintenanceService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<MaintenanceDto>> create(
            @Valid @RequestBody CreateMaintenanceRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        MaintenanceDto created = maintenanceService.create(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created, "Maintenance request submitted."));
    }

    @GetMapping
    public ApiResponse<PagedResponse<MaintenanceDto>> list(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String priority,
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @AuthenticationPrincipal AuthenticatedUser actor) {

        return ApiResponse.ok(maintenanceService.list(
                parseEnum(status, MaintenanceStatus::fromValue, "maintenance status"),
                parseEnum(priority, MaintenancePriority::fromValue, "maintenance priority"),
                propertyId,
                search,
                page,
                size,
                sortBy,
                sortDir,
                actor
        ));
    }

    @GetMapping("/{id}")
    public ApiResponse<MaintenanceDto> getById(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(maintenanceService.getById(id, actor));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<MaintenanceDto> updateStatus(
            @PathVariable String id,
            @Valid @RequestBody UpdateMaintenanceStatusRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        MaintenanceDto updated = maintenanceService.updateStatus(id, request, actor);
        return ApiResponse.ok(updated, "Status updated to " + updated.status().getValue() + ".");
    }

    @PostMapping("/{id}/comments")
    public ResponseEntity<ApiResponse<MaintenanceDto>> addComment(
            @PathVariable String id,
            @Valid @RequestBody AddMaintenanceCommentRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        MaintenanceDto updated = maintenanceService.addComment(id, request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(updated, "Comment added."));
    }

    private <T> T parseEnum(String raw, Function<String, T> parser, String label) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        try {
            return parser.apply(raw);
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Unsupported " + label + ": " + raw);
        }
    }
}
