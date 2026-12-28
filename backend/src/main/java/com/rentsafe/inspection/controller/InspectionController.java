package com.rentsafe.inspection.controller;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.inspection.dto.AddChecklistItemRequest;
import com.rentsafe.inspection.dto.CreateInspectionRequest;
import com.rentsafe.inspection.dto.InspectionDto;
import com.rentsafe.inspection.dto.InspectionSummaryDto;
import com.rentsafe.inspection.dto.SubmitAcknowledgementRequest;
import com.rentsafe.inspection.dto.UpdateChecklistItemRequest;
import com.rentsafe.inspection.dto.UpdateInspectionRequest;
import com.rentsafe.inspection.model.InspectionStatus;
import com.rentsafe.inspection.model.InspectionType;
import com.rentsafe.inspection.service.InspectionService;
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

import java.util.function.Function;

@RestController
@RequestMapping("/api/v1/inspections")
public class InspectionController {

    private final InspectionService inspectionService;

    public InspectionController(InspectionService inspectionService) {
        this.inspectionService = inspectionService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<InspectionDto>> create(
            @Valid @RequestBody CreateInspectionRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        InspectionDto created = inspectionService.create(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created, "Inspection created."));
    }

    @GetMapping
    public ApiResponse<PagedResponse<InspectionDto>> list(
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String propertyId,
            @RequestParam(required = false) String rentalId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "updatedAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @AuthenticationPrincipal AuthenticatedUser actor) {

        return ApiResponse.ok(inspectionService.list(
                parseEnum(type, InspectionType::fromValue, "inspection type"),
                parseEnum(status, InspectionStatus::fromValue, "inspection status"),
                propertyId,
                rentalId,
                search,
                page,
                size,
                sortBy,
                sortDir,
                actor
        ));
    }

    @GetMapping("/summary")
    public ApiResponse<InspectionSummaryDto> summary(@AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(inspectionService.summary(actor));
    }

    @GetMapping("/{id}")
    public ApiResponse<InspectionDto> getById(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(inspectionService.getById(id, actor));
    }

    @PutMapping("/{id}")
    public ApiResponse<InspectionDto> replace(
            @PathVariable String id,
            @Valid @RequestBody UpdateInspectionRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(inspectionService.update(id, request, actor), "Inspection saved.");
    }

    @PatchMapping("/{id}")
    public ApiResponse<InspectionDto> update(
            @PathVariable String id,
            @Valid @RequestBody UpdateInspectionRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(inspectionService.update(id, request, actor), "Inspection saved.");
    }

    @PostMapping("/{id}/rooms/{roomId}/items")
    public ResponseEntity<ApiResponse<InspectionDto>> addChecklistItem(
            @PathVariable String id,
            @PathVariable String roomId,
            @Valid @RequestBody AddChecklistItemRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        InspectionDto updated = inspectionService.addChecklistItem(id, roomId, request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(updated, "Checklist item added."));
    }

    @PatchMapping("/{id}/rooms/{roomId}/items/{itemId}")
    public ApiResponse<InspectionDto> updateChecklistItem(
            @PathVariable String id,
            @PathVariable String roomId,
            @PathVariable String itemId,
            @Valid @RequestBody UpdateChecklistItemRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(
                inspectionService.updateChecklistItem(id, roomId, itemId, request, actor),
                "Checklist item updated."
        );
    }

    @PostMapping("/{id}/acknowledgements")
    public ApiResponse<InspectionDto> submitAcknowledgement(
            @PathVariable String id,
            @Valid @RequestBody SubmitAcknowledgementRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        InspectionDto updated = inspectionService.submitAcknowledgement(id, request, actor);
        return ApiResponse.ok(
                updated,
                "Demo acknowledgement recorded (" + request.decision().getValue() + ")."
        );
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
