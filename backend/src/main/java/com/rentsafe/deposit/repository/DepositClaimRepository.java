package com.rentsafe.deposit.repository;

import com.rentsafe.deposit.model.DepositClaim;

import java.util.List;
import java.util.Optional;

public interface DepositClaimRepository {
    DepositClaim save(DepositClaim claim);

    Optional<DepositClaim> findById(String id);

    List<DepositClaim> findAll();

    List<DepositClaim> findByRentalId(String rentalId);

    boolean deleteById(String id);
}
