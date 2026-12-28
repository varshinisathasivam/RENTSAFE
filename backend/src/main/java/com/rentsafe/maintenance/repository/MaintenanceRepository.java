package com.rentsafe.maintenance.repository;

import com.rentsafe.maintenance.model.MaintenanceRequest;

import java.util.List;
import java.util.Optional;

/**
 * Storage abstraction for maintenance requests.
 * Replaced with a Spring Data JPA adapter once Teammate 2 finalizes the database engine and schema.
 */
public interface MaintenanceRepository {

    MaintenanceRequest save(MaintenanceRequest request);

    Optional<MaintenanceRequest> findById(String id);

    List<MaintenanceRequest> findAll();
}
