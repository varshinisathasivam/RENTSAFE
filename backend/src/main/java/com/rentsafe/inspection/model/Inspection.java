package com.rentsafe.inspection.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Domain model for a Move-In / Move-Out inspection.
 * Persistence mapping is deferred until Teammate 2 confirms the database schema.
 */
public record Inspection(
        String id,
        String title,
        InspectionType type,
        String propertyId,
        String propertyName,
        String rentalId,
        String tenantId,
        String ownerId,
        String agreementId,
        String agreementTitle,
        String unitNumber,
        String inspectorId,
        String inspectorName,
        LocalDate scheduledDate,
        Instant submittedDate,
        InspectionStatus status,
        String overallNotes,
        List<InspectionRoom> rooms,
        AcknowledgementRecord tenantAck,
        AcknowledgementRecord ownerAck,
        Instant createdAt,
        Instant updatedAt
) {
}
