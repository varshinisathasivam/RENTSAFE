package com.rentsafe.property.dto;

import com.rentsafe.property.model.AreaUnit;
import com.rentsafe.property.model.FurnishingStatus;
import com.rentsafe.property.model.Property;
import com.rentsafe.property.model.PropertyImageMetadata;
import com.rentsafe.property.model.PropertyStatus;
import com.rentsafe.property.model.PropertyType;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Property response payload compatible with both {@code web/src/types/index.ts} ({@code Property})
 * and Phase 3 extended property fields.
 */
public record PropertyDto(
        String id,
        String name,
        String description,
        PropertyType type,
        String address,
        String city,
        String state,
        String postalCode,
        int bedrooms,
        int rooms,
        int bathrooms,
        BigDecimal area,
        AreaUnit areaUnit,
        BigDecimal monthlyRentDefault,
        BigDecimal securityDeposit,
        int totalUnits,
        int availableUnits,
        PropertyStatus status,
        List<String> amenities,
        List<PropertyImageMetadata> images,
        FurnishingStatus furnishingStatus,
        boolean parkingAvailable,
        String imageUrl,
        String ownerId,
        String managerId,
        Instant createdAt,
        Instant updatedAt
) {
    public static PropertyDto from(Property property) {
        return new PropertyDto(
                property.id(),
                property.name(),
                property.description(),
                property.type(),
                property.address(),
                property.city(),
                property.state(),
                property.postalCode(),
                property.bedrooms(),
                property.bedrooms(),
                property.bathrooms(),
                property.area(),
                property.areaUnit(),
                property.monthlyRentDefault(),
                property.securityDeposit(),
                property.totalUnits(),
                property.availableUnits(),
                property.status(),
                property.amenities(),
                property.images(),
                property.furnishingStatus(),
                property.parkingAvailable(),
                property.imageUrl(),
                property.ownerId(),
                property.managerId(),
                property.createdAt(),
                property.updatedAt()
        );
    }
}
