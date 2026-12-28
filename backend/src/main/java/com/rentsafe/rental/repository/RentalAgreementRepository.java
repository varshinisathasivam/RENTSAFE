package com.rentsafe.rental.repository;

import com.rentsafe.rental.model.RentalAgreement;

import java.util.List;
import java.util.Optional;

/**
 * Storage abstraction for rental agreements.
 * Replaced with a Spring Data JPA adapter once Teammate 2 finalizes the database engine and schema.
 */
public interface RentalAgreementRepository {

    RentalAgreement save(RentalAgreement agreement);

    Optional<RentalAgreement> findById(String id);

    List<RentalAgreement> findAll();

    boolean deleteById(String id);
}
