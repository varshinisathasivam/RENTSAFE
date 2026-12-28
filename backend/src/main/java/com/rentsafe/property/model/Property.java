package com.rentsafe.property.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Domain model for a managed rental property.
 * Persistence mapping is intentionally deferred until Teammate 2 confirms the database engine and schema.
 */
public record Property(
        String id,
        String name,
        String description,
        PropertyType type,
        String address,
        String city,
        String state,
        String postalCode,
        int bedrooms,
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
}
