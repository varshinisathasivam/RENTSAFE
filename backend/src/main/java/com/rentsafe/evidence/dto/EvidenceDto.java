package com.rentsafe.evidence.dto;

import com.rentsafe.evidence.model.EvidenceItem;
import com.rentsafe.inspection.model.RoomCategory;

import java.time.Instant;

public record EvidenceDto(
        String id,
        String propertyId,
        String propertyName,
        String inspectionId,
        String inspectionTitle,
        String roomId,
        String roomName,
        RoomCategory roomCategory,
        String description,
        String fileName,
        long fileSize,
        String mimeType,
        String originalUrl,
        String previewUrl,
        String originalSha256,
        String uploadedById,
        String uploadedByName,
        Instant uploadedAt,
        boolean isOriginalPreserved
) {
    public static EvidenceDto from(EvidenceItem item) {
        return new EvidenceDto(
                item.id(),
                item.propertyId(),
                item.propertyName(),
                item.inspectionId(),
                item.inspectionTitle(),
                item.roomId(),
                item.roomName(),
                item.roomCategory(),
                item.description(),
                item.fileName(),
                item.fileSize(),
                item.mimeType(),
                "/api/v1/evidence/" + item.id() + "/original",
                "/api/v1/evidence/" + item.id() + "/preview",
                item.originalSha256(),
                item.uploadedById(),
                item.uploadedByName(),
                item.uploadedAt(),
                item.isOriginalPreserved()
        );
    }
}
