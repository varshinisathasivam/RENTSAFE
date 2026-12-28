package com.rentsafe.maintenance.repository;

import com.rentsafe.maintenance.model.MaintenanceRequest;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryMaintenanceRepository implements MaintenanceRepository {

    private final ConcurrentHashMap<String, MaintenanceRequest> requestsById = new ConcurrentHashMap<>();

    @Override
    public MaintenanceRequest save(MaintenanceRequest request) {
        requestsById.put(request.id(), request);
        return request;
    }

    @Override
    public Optional<MaintenanceRequest> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(requestsById.get(id));
    }

    @Override
    public List<MaintenanceRequest> findAll() {
        return new ArrayList<>(requestsById.values());
    }

    public void clear() {
        requestsById.clear();
    }
}
