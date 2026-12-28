package com.rentsafe.evidence.repository;

import com.rentsafe.evidence.model.EvidenceItem;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Temporary thread-safe in-memory {@link EvidenceRepository} used until Teammate 2
 * confirms the database engine and schema.
 */
@Repository
public class InMemoryEvidenceRepository implements EvidenceRepository {

    private final ConcurrentHashMap<String, EvidenceItem> itemsById = new ConcurrentHashMap<>();

    @Override
    public EvidenceItem save(EvidenceItem item) {
        itemsById.put(item.id(), item);
        return item;
    }

    @Override
    public Optional<EvidenceItem> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(itemsById.get(id));
    }

    @Override
    public List<EvidenceItem> findAll() {
        return new ArrayList<>(itemsById.values());
    }

    @Override
    public boolean deleteById(String id) {
        return id != null && itemsById.remove(id) != null;
    }

    public void clear() {
        itemsById.clear();
    }
}
