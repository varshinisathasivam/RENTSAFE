package com.rentsafe.rental.repository;

import com.rentsafe.rental.model.RentalAgreement;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

@Repository
public class InMemoryRentalAgreementRepository implements RentalAgreementRepository {

    private final ConcurrentHashMap<String, RentalAgreement> agreementsById = new ConcurrentHashMap<>();

    @Override
    public RentalAgreement save(RentalAgreement agreement) {
        agreementsById.put(agreement.id(), agreement);
        return agreement;
    }

    @Override
    public Optional<RentalAgreement> findById(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(agreementsById.get(id));
    }

    @Override
    public List<RentalAgreement> findAll() {
        return new ArrayList<>(agreementsById.values());
    }

    @Override
    public boolean deleteById(String id) {
        return id != null && agreementsById.remove(id) != null;
    }

    public void clear() {
        agreementsById.clear();
    }
}
