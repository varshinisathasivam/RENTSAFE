package com.rentsafe.rental.dto;

import com.rentsafe.rental.model.AgreementClause;
import com.rentsafe.rental.model.AgreementSignature;
import com.rentsafe.rental.model.AgreementStatus;
import com.rentsafe.rental.model.RentalAgreement;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record AgreementDto(
        String id,
        String title,
        String templateName,
        String propertyId,
        String propertyName,
        String propertyAddress,
        String unitNumber,
        String tenantId,
        String tenantName,
        String ownerId,
        String ownerName,
        String managerId,
        BigDecimal monthlyRent,
        BigDecimal securityDeposit,
        LocalDate startDate,
        LocalDate endDate,
        int paymentDueDay,
        String additionalTerms,
        List<AgreementClause> clauses,
        AgreementStatus status,
        AgreementSignature tenantSignature,
        AgreementSignature ownerSignature,
        String createdById,
        String createdByName,
        Instant createdAt,
        Instant updatedAt
) {
    public static AgreementDto from(RentalAgreement agreement) {
        return new AgreementDto(
                agreement.id(),
                agreement.title(),
                agreement.templateName(),
                agreement.propertyId(),
                agreement.propertyName(),
                agreement.propertyAddress(),
                agreement.unitNumber(),
                agreement.tenantId(),
                agreement.tenantName(),
                agreement.ownerId(),
                agreement.ownerName(),
                agreement.managerId(),
                agreement.monthlyRent(),
                agreement.securityDeposit(),
                agreement.startDate(),
                agreement.endDate(),
                agreement.paymentDueDay(),
                agreement.additionalTerms(),
                agreement.clauses(),
                agreement.status(),
                agreement.tenantSignature(),
                agreement.ownerSignature(),
                agreement.createdById(),
                agreement.createdByName(),
                agreement.createdAt(),
                agreement.updatedAt()
        );
    }
}
