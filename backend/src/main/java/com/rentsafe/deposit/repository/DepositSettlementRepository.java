package com.rentsafe.deposit.repository;

import com.rentsafe.deposit.model.DepositSettlement;

import java.util.List;
import java.util.Optional;

public interface DepositSettlementRepository {
    DepositSettlement save(DepositSettlement settlement);

    Optional<DepositSettlement> findById(String id);

    List<DepositSettlement> findAll();

    List<DepositSettlement> findByRentalId(String rentalId);
}
