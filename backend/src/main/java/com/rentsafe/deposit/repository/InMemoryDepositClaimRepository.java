package com.rentsafe.deposit.repository;

import com.rentsafe.deposit.model.DepositClaim;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory repository for deposit claims until Teammate 2 confirms the database schema.
 */
@Repository
public class InMemoryDepositClaimRepository implements DepositClaimRepository {

    private final ConcurrentHashMap<String, DepositClaim> store = new ConcurrentHashMap<>();

    @Override
    public DepositClaim save(DepositClaim claim) {
        store.put(claim.id(), claim);
        return claim;
    }

    @Override
    public Optional<DepositClaim> findById(String id) {
        if (id == null || id.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(store.get(id));
    }

    @Override
    public List<DepositClaim> findAll() {
        return List.copyOf(store.values());
    }

    @Override
    public List<DepositClaim> findByRentalId(String rentalId) {
        if (rentalId == null || rentalId.isBlank()) {
            return List.of();
        }
        return store.values().stream()
                .filter(c -> rentalId.equals(c.rentalId()))
                .toList();
    }

    @Override
    public boolean deleteById(String id) {
        if (id == null || id.isBlank()) {
            return false;
        }
        return store.remove(id) != null;
    }

    public void clear() {
        store.clear();
    }
}
