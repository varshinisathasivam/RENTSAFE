package com.rentsafe.inspection.repository;

import com.rentsafe.inspection.model.Inspection;

import java.util.List;
import java.util.Optional;

/**
 * Storage abstraction for inspections.
 * Replaced with a Spring Data JPA adapter once Teammate 2 confirms the database schema.
 */
public interface InspectionRepository {

    Inspection save(Inspection inspection);

    Optional<Inspection> findById(String id);

    List<Inspection> findAll();
}
