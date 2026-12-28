package com.rentsafe.property.dto;

import com.rentsafe.property.model.FurnishingStatus;
import com.rentsafe.property.model.PropertyStatus;
import com.rentsafe.property.model.PropertyType;

import java.math.BigDecimal;

public record PropertySearchCriteria(
        String search,
        PropertyType type,
        BigDecimal minRent,
        BigDecimal maxRent,
        PropertyStatus status,
        Integer bedrooms,
        FurnishingStatus furnishingStatus,
        Boolean parkingAvailable,
        int page,
        int size,
        String sortBy,
        String sortDir
) {
}
