package com.rentsafe.evidence.storage;

/**
 * Abstraction for storing raw evidence file bytes separately from metadata persistence.
 * Can be swapped for S3-compatible object storage without changing service or controller layers.
 */
public interface EvidenceStorageService {

    String store(byte[] content, String safeExtension);

    byte[] load(String storageKey);

    void delete(String storageKey);
}
