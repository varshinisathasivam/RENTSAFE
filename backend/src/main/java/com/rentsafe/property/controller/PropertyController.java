package com.rentsafe.property.controller;

import com.rentsafe.auth.security.AuthenticatedUser;
import com.rentsafe.common.api.ApiResponse;
import com.rentsafe.common.api.PagedResponse;
import com.rentsafe.common.exception.BadRequestException;
import com.rentsafe.property.dto.CreatePropertyRequest;
import com.rentsafe.property.dto.PropertyDto;
import com.rentsafe.property.dto.PropertySearchCriteria;
import com.rentsafe.property.dto.UpdatePropertyRequest;
import com.rentsafe.property.model.FurnishingStatus;
import com.rentsafe.property.model.PropertyStatus;
import com.rentsafe.property.model.PropertyType;
import com.rentsafe.property.service.PropertyService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.function.Function;

@RestController
@RequestMapping("/api/v1/properties")
public class PropertyController {

    private final PropertyService propertyService;

    public PropertyController(PropertyService propertyService) {
        this.propertyService = propertyService;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<PropertyDto>> create(
            @Valid @RequestBody CreatePropertyRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        PropertyDto created = propertyService.create(request, actor);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.ok(created, "Property created successfully."));
    }

    @GetMapping
    public ApiResponse<PagedResponse<PropertyDto>> list(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) BigDecimal minRent,
            @RequestParam(required = false) BigDecimal maxRent,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Integer bedrooms,
            @RequestParam(required = false) String furnishingStatus,
            @RequestParam(required = false) Boolean parkingAvailable,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @AuthenticationPrincipal AuthenticatedUser actor) {

        PropertySearchCriteria criteria = new PropertySearchCriteria(
                search,
                parseEnum(type, PropertyType::fromValue, "property type"),
                minRent,
                maxRent,
                parseEnum(status, PropertyStatus::fromValue, "property status"),
                bedrooms,
                parseEnum(furnishingStatus, FurnishingStatus::fromValue, "furnishing status"),
                parkingAvailable,
                page,
                size,
                sortBy,
                sortDir
        );

        return ApiResponse.ok(propertyService.list(criteria, actor));
    }

    @GetMapping("/{id}")
    public ApiResponse<PropertyDto> getById(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(propertyService.getById(id, actor));
    }

    @PutMapping("/{id}")
    public ApiResponse<PropertyDto> replace(
            @PathVariable String id,
            @Valid @RequestBody UpdatePropertyRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(propertyService.update(id, request, actor), "Property updated successfully.");
    }

    @PatchMapping("/{id}")
    public ApiResponse<PropertyDto> update(
            @PathVariable String id,
            @Valid @RequestBody UpdatePropertyRequest request,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        return ApiResponse.ok(propertyService.update(id, request, actor), "Property updated successfully.");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Boolean> delete(
            @PathVariable String id,
            @AuthenticationPrincipal AuthenticatedUser actor) {
        propertyService.delete(id, actor);
        return ApiResponse.ok(true, "Property deleted.");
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
