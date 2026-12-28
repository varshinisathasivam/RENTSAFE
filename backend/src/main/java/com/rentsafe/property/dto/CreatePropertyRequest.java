package com.rentsafe.property.dto;

import com.rentsafe.property.model.AreaUnit;
import com.rentsafe.property.model.FurnishingStatus;
import com.rentsafe.property.model.PropertyImageMetadata;
import com.rentsafe.property.model.PropertyStatus;
import com.rentsafe.property.model.PropertyType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * Request body for creating a property.
 * Intentionally excludes {@code ownerId} so ownership is always derived from the JWT security context.
 */
public record CreatePropertyRequest(
        @NotBlank(message = "Property title is required.")
        @Size(max = 150, message = "Property title must be 150 characters or fewer.")
        String name,

        @Size(max = 2000, message = "Description must be 2000 characters or fewer.")
        String description,

        @NotNull(message = "Property type is required.")
        PropertyType type,

        @NotBlank(message = "Street address is required.")
        @Size(max = 240, message = "Street address must be 240 characters or fewer.")
        String address,

        @NotBlank(message = "City is required.")
        @Size(max = 100, message = "City must be 100 characters or fewer.")
        String city,

        @NotBlank(message = "State is required.")
        @Size(max = 100, message = "State must be 100 characters or fewer.")
        String state,

        @NotBlank(message = "Postal code is required.")
        @Size(max = 20, message = "Postal code must be 20 characters or fewer.")
        String postalCode,

        @NotNull(message = "Number of bedrooms is required.")
        @Min(value = 1, message = "Number of bedrooms must be at least 1.")
        Integer bedrooms,

        @NotNull(message = "Number of bathrooms is required.")
        @Min(value = 0, message = "Number of bathrooms cannot be negative.")
        Integer bathrooms,

        @DecimalMin(value = "0.01", message = "Area must be greater than zero.")
        BigDecimal area,

        AreaUnit areaUnit,

        @NotNull(message = "Monthly rental price is required.")
        @DecimalMin(value = "0.01", message = "Monthly rental price must be greater than zero.")
        BigDecimal monthlyRentDefault,

        @DecimalMin(value = "0.00", message = "Security deposit cannot be negative.")
        BigDecimal securityDeposit,

        @Min(value = 1, message = "Total units must be at least 1.")
        Integer totalUnits,

        @Min(value = 0, message = "Available units cannot be negative.")
        Integer availableUnits,

        PropertyStatus status,

        @Size(max = 30, message = "At most 30 amenities are allowed.")
        List<@Size(max = 60, message = "Each amenity must be 60 characters or fewer.") String> amenities,

        @Size(max = 20, message = "At most 20 images are allowed.")
        List<@Valid PropertyImageMetadata> images,

        FurnishingStatus furnishingStatus,

        Boolean parkingAvailable,

        @Size(max = 500, message = "Image URL must be 500 characters or fewer.")
        String imageUrl,

        @Size(max = 80, message = "Manager ID must be 80 characters or fewer.")
        String managerId
) {
}
