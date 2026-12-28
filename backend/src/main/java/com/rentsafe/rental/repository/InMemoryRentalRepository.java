package com.rentsafe.rental.repository;

import com.rentsafe.rental.model.Rental;
import com.rentsafe.rental.model.RentalStatus;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryRentalRepository implements RentalRepository {

    private final ConcurrentHashMap<String, Rental> rentalsById = new ConcurrentHashMap<>();

    @Override
    public Rental save(Rental rental) {
        rentalsById.put(rental.id(), rental);
        return rental;
    }

    @Override
    public Optional<Rental> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(rentalsById.get(id));
    }

    @Override
    public List<Rental> findAll() {
        return new ArrayList<>(rentalsById.values());
    }

    @Override
    public boolean existsActiveForPropertyAndUnit(
            String propertyId,
            String normalizedUnitNumber,
            String excludeRentalId) {
        return rentalsById.values().stream()
                .filter(r -> excludeRentalId == null || !r.id().equals(excludeRentalId))
                .filter(r -> r.status() != RentalStatus.ENDED)
                .anyMatch(r -> r.propertyId().equals(propertyId)
                        && normalize(r.unitNumber()).equals(normalizedUnitNumber));
    }

    public void clear() {
        rentalsById.clear();
    }

    private String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}
