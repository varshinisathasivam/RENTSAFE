package com.rentsafe.rental.repository;

import com.rentsafe.rental.model.Rental;

import java.util.List;
import java.util.Optional;

/**
 * Storage abstraction for rentals.
 * Replaced with a Spring Data JPA adapter once Teammate 2 finalizes the database engine and schema.
 */
public interface RentalRepository {

    Rental save(Rental rental);

    Optional<Rental> findById(String id);

    List<Rental> findAll();

    boolean existsActiveForPropertyAndUnit(String propertyId, String normalizedUnitNumber, String excludeRentalId);
}
