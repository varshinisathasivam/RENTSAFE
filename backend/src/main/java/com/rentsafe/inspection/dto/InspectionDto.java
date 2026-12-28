package com.rentsafe.inspection.dto;

import com.rentsafe.inspection.model.AcknowledgementRecord;
import com.rentsafe.inspection.model.Inspection;
import com.rentsafe.inspection.model.InspectionRoom;
import com.rentsafe.inspection.model.InspectionStatus;
import com.rentsafe.inspection.model.InspectionType;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record InspectionDto(
        String id,
        String title,
        InspectionType type,
        String propertyId,
        String propertyName,
        String rentalId,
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
    public static InspectionDto from(Inspection inspection) {
        return new InspectionDto(
                inspection.id(),
                inspection.title(),
                inspection.type(),
                inspection.propertyId(),
                inspection.propertyName(),
                inspection.rentalId(),
                inspection.agreementId(),
                inspection.agreementTitle(),
                inspection.unitNumber(),
                inspection.inspectorId(),
                inspection.inspectorName(),
                inspection.scheduledDate(),
                inspection.submittedDate(),
                inspection.status(),
                inspection.overallNotes(),
                inspection.rooms(),
                inspection.tenantAck(),
                inspection.ownerAck(),
                inspection.createdAt(),
                inspection.updatedAt()
        );
    }
}
