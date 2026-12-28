package com.rentsafe.property.repository;

import com.rentsafe.property.model.Property;

import java.util.List;
import java.util.Optional;

/**
 * Storage abstraction for properties.
 * Replaced with a Spring Data JPA adapter once Teammate 2 finalizes the database engine and schema.
 */
public interface PropertyRepository {

    Property save(Property property);

    Optional<Property> findById(String id);

    List<Property> findAll();

    boolean deleteById(String id);

    boolean existsDuplicate(String normalizedName, String normalizedAddress, String normalizedCity, String excludeId);
}
