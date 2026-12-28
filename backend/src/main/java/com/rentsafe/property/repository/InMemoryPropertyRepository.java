package com.rentsafe.property.repository;

import com.rentsafe.property.model.Property;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory {@link PropertyRepository} used until Teammate 2 finalizes
 * the shared relational database engine and schema.
 */
@Repository
public class InMemoryPropertyRepository implements PropertyRepository {

    private final ConcurrentHashMap<String, Property> propertiesById = new ConcurrentHashMap<>();

    @Override
    public Property save(Property property) {
        propertiesById.put(property.id(), property);
        return property;
    }

    @Override
    public Optional<Property> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(propertiesById.get(id));
    }

    @Override
    public List<Property> findAll() {
        return new ArrayList<>(propertiesById.values());
    }

    @Override
    public boolean deleteById(String id) {
        return id != null && propertiesById.remove(id) != null;
    }

    @Override
    public boolean existsDuplicate(
            String normalizedName,
            String normalizedAddress,
            String normalizedCity,
            String excludeId) {
        return propertiesById.values().stream()
                .filter(p -> excludeId == null || !p.id().equals(excludeId))
                .anyMatch(p ->
                        normalize(p.name()).equals(normalizedName)
                                && normalize(p.address()).equals(normalizedAddress)
                                && normalize(p.city()).equals(normalizedCity)
                );
    }

    public void clear() {
        propertiesById.clear();
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
