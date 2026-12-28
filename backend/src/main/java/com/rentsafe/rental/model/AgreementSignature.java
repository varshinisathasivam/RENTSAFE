package com.rentsafe.rental.model;

import com.rentsafe.auth.model.UserRole;

import java.time.Instant;

/**
 * Demo electronic signature record matching {@code AgreementSignature} in {@code web/src/types/index.ts}.
 * NOTE: {@code isDemoRecord} is always {@code true}; these are NOT legally certified e-signatures.
 */
public record AgreementSignature(
        String signedById,
        String signedByName,
        UserRole role,
        String signatureDataUrl,
        Instant signedAt,
        boolean isDemoRecord
) {
    public static AgreementSignature demo(
            String signedById,
            String signedByName,
            UserRole role,
            String signatureDataUrl,
            Instant signedAt) {
        return new AgreementSignature(signedById, signedByName, role, signatureDataUrl, signedAt, true);
    }
}
