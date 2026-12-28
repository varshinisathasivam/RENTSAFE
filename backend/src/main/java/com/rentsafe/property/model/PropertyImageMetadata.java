package com.rentsafe.property.model;

import jakarta.validation.constraints.Size;

/**
 * Lightweight image metadata (no raw Base64 blobs). Actual binary upload/storage
 * is handled separately in the Evidence/Media phase.
 */
public record PropertyImageMetadata(
        @Size(max = 80) String id,
        @Size(max = 200) String fileName,
        @Size(max = 100) String mimeType,
        @Size(max = 500) String url,
        @Size(max = 200) String caption,
        boolean primary
) {
}
