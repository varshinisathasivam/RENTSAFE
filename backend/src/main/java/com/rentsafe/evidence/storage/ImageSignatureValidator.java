package com.rentsafe.evidence.storage;

import com.rentsafe.common.exception.BadRequestException;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Validates uploaded image bytes using actual file signatures (magic bytes).
 * Rejects SVG, HTML, executables, spoofed MIME types, and mismatched extensions.
 */
public final class ImageSignatureValidator {

    private ImageSignatureValidator() {
    }

    public record DetectedImageFormat(String mimeType, String extension) {
    }

    public static DetectedImageFormat validateAndDetect(
            byte[] bytes,
            String declaredMimeType,
            String originalFileName) {

        if (bytes == null || bytes.length == 0) {
            throw new BadRequestException("Uploaded evidence file is empty.");
        }

        DetectedImageFormat detected = detectByMagicBytes(bytes);
        if (detected == null) {
            throw new BadRequestException(
                    "Unsupported or invalid image file. Only genuine JPEG, PNG, WebP, and GIF images are allowed.");
        }

        if (declaredMimeType != null && !declaredMimeType.isBlank()) {
            String normalizedMime = declaredMimeType.trim().toLowerCase(Locale.ROOT);
            if (normalizedMime.equals("image/svg+xml") || normalizedMime.contains("html") || normalizedMime.contains("script")) {
                throw new BadRequestException("SVG, HTML, and script uploads are strictly prohibited.");
            }
            // Allow generic octet-stream from CLI tools only if magic bytes passed; otherwise enforce exact MIME match.
            if (!normalizedMime.equals("application/octet-stream") && !normalizedMime.equals(detected.mimeType())) {
                throw new BadRequestException(
                        "Declared MIME type (" + normalizedMime + ") does not match actual file signature (" + detected.mimeType() + ").");
            }
        }

        if (originalFileName != null && !originalFileName.isBlank()) {
            String lowerName = originalFileName.trim().toLowerCase(Locale.ROOT);
            int dotIdx = lowerName.lastIndexOf('.');
            if (dotIdx >= 0 && dotIdx < lowerName.length() - 1) {
                String ext = lowerName.substring(dotIdx + 1);
                if (!matchesExtension(ext, detected)) {
                    throw new BadRequestException(
                            "File extension (." + ext + ") does not match actual image format (" + detected.mimeType() + ").");
                }
            }
        }

        return detected;
    }

    private static DetectedImageFormat detectByMagicBytes(byte[] b) {
        // JPEG: FF D8 FF
        if (b.length >= 3
                && (b[0] & 0xFF) == 0xFF
                && (b[1] & 0xFF) == 0xD8
                && (b[2] & 0xFF) == 0xFF) {
            return new DetectedImageFormat("image/jpeg", "jpg");
        }

        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (b.length >= 8
                && (b[0] & 0xFF) == 0x89
                && b[1] == 0x50
                && b[2] == 0x4E
                && b[3] == 0x47
                && b[4] == 0x0D
                && b[5] == 0x0A
                && b[6] == 0x1A
                && b[7] == 0x0A) {
            return new DetectedImageFormat("image/png", "png");
        }

        // WebP: RIFF....WEBP
        if (b.length >= 12
                && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return new DetectedImageFormat("image/webp", "webp");
        }

        // GIF: GIF87a or GIF89a
        if (b.length >= 6) {
            String header = new String(b, 0, 6, StandardCharsets.US_ASCII);
            if ("GIF87a".equals(header) || "GIF89a".equals(header)) {
                return new DetectedImageFormat("image/gif", "gif");
            }
        }

        return null;
    }

    private static boolean matchesExtension(String ext, DetectedImageFormat detected) {
        return switch (detected.extension()) {
            case "jpg" -> ext.equals("jpg") || ext.equals("jpeg");
            case "png" -> ext.equals("png");
            case "webp" -> ext.equals("webp");
            case "gif" -> ext.equals("gif");
            default -> false;
        };
    }
}
