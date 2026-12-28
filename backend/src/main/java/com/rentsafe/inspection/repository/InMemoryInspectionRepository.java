package com.rentsafe.inspection.repository;

import com.rentsafe.inspection.model.Inspection;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryInspectionRepository implements InspectionRepository {

    private final ConcurrentHashMap<String, Inspection> inspectionsById = new ConcurrentHashMap<>();

    @Override
    public Inspection save(Inspection inspection) {
        inspectionsById.put(inspection.id(), inspection);
        return inspection;
    }

    @Override
    public Optional<Inspection> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(inspectionsById.get(id));
    }

    @Override
    public List<Inspection> findAll() {
        return new ArrayList<>(inspectionsById.values());
    }

    public void clear() {
        inspectionsById.clear();
    }
}
