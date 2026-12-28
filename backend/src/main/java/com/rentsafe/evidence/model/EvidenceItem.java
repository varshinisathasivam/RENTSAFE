package com.rentsafe.evidence.model;

import com.rentsafe.inspection.model.RoomCategory;

import java.time.Instant;

/**
 * Domain model for inspection photographic evidence metadata.
 * <p>
 * Binary bytes are stored separately via {@code EvidenceStorageService} using server-generated
 * UUID keys ({@code originalStorageKey} and {@code previewStorageKey}).
 * <p>
 * NOTE: Metadata persistence is currently in-memory until Teammate 2 confirms the database schema.
 */
public record EvidenceItem(
        String id,
        String propertyId,
        String propertyName,
        String ownerId,
        String inspectionId,
        String inspectionTitle,
        String roomId,
        String roomName,
        RoomCategory roomCategory,
        String description,
        String fileName,
        long fileSize,
        String mimeType,
        String originalStorageKey,
        String previewStorageKey,
        String originalSha256,
        String uploadedById,
        String uploadedByName,
        Instant uploadedAt,
        boolean isOriginalPreserved
) {
}
