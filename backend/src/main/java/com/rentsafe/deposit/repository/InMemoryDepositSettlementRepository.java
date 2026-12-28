package com.rentsafe.deposit.repository;

import com.rentsafe.deposit.model.DepositSettlement;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory repository for deposit settlements until Teammate 2 confirms the database schema.
 */
@Repository
public class InMemoryDepositSettlementRepository implements DepositSettlementRepository {

    private final ConcurrentHashMap<String, DepositSettlement> store = new ConcurrentHashMap<>();

    @Override
    public DepositSettlement save(DepositSettlement settlement) {
        store.put(settlement.id(), settlement);
        return settlement;
    }

    @Override
    public Optional<DepositSettlement> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<DepositSettlement> findAll() {
        return List.copyOf(store.values());
    }

    @Override
    public List<DepositSettlement> findByRentalId(String rentalId) {
        if (rentalId == null || rentalId.isBlank()) {
            return List.of();
        }
        return store.values().stream()
                .filter(s -> rentalId.equals(s.rentalId()))
                .toList();
    }

    public void clear() {
        store.clear();
    }
}
