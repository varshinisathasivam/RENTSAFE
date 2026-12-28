package com.rentsafe.evidence.repository;

import com.rentsafe.evidence.model.EvidenceItem;

import java.util.List;
import java.util.Optional;

/**
 * Storage abstraction for evidence metadata (separate from binary file storage).
 * Replaced with a Spring Data JPA adapter once Teammate 2 confirms the database schema.
 */
public interface EvidenceRepository {

    EvidenceItem save(EvidenceItem item);

    Optional<EvidenceItem> findById(String id);

    List<EvidenceItem> findAll();

    boolean deleteById(String id);
}
