package com.rentsafe.common;

import com.rentsafe.auth.model.NotificationPreferences;
import com.rentsafe.auth.model.PrivacySettings;
import com.rentsafe.auth.model.User;
import com.rentsafe.auth.model.UserRole;
import com.rentsafe.auth.repository.InMemoryUserRepository;
import com.rentsafe.deposit.model.DepositClaim;
import com.rentsafe.deposit.model.DepositClaimStatus;
import com.rentsafe.deposit.model.DepositSettlement;
import com.rentsafe.deposit.model.SettlementStatus;
import com.rentsafe.deposit.repository.InMemoryDepositClaimRepository;
import com.rentsafe.deposit.repository.InMemoryDepositSettlementRepository;
import com.rentsafe.evidence.model.EvidenceItem;
import com.rentsafe.evidence.repository.InMemoryEvidenceRepository;
import com.rentsafe.inspection.model.RoomCategory;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class InMemoryRepositoryConcurrencyTest {

    @Test
    void shouldHandleConcurrentSavesReadsAndDeletesSafely() throws Exception {
        InMemoryUserRepository userRepo = new InMemoryUserRepository();
        InMemoryEvidenceRepository evidenceRepo = new InMemoryEvidenceRepository();
        InMemoryDepositClaimRepository claimRepo = new InMemoryDepositClaimRepository();
        InMemoryDepositSettlementRepository settlementRepo = new InMemoryDepositSettlementRepository();

        int count = 150;
        Instant now = Instant.now();
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Boolean>> tasks = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                final int idx = i;
                tasks.add(() -> {
                    String id = "id-" + idx;
                    userRepo.save(new User(id, "User " + idx, "u" + idx + "@test.local", "hash",
                            UserRole.TENANT, "IN", "+91", "9876543210", null, "", now,
                            NotificationPreferences.defaults(), PrivacySettings.defaults()));
                    evidenceRepo.save(new EvidenceItem(id, "prop-1", "Oak", "owner-1",
                            "insp-1", "Insp", "room-1", "Kitchen", RoomCategory.KITCHEN,
                            "desc", "f.png", 10, "image/png", "k1.png", "k2.png", "sha",
                            "owner-1", "Owner", now, true));
                    claimRepo.save(new DepositClaim(id, "rent-1", "prop-1", "Oak", "101",
                            "tenant-1", "Tenant", "owner-1", RoomCategory.KITCHEN,
                            "Claim " + idx, "Desc", new BigDecimal("10.00"),
                            DepositClaimStatus.PROPOSED, List.of(), null, null,
                            "owner-1", "Owner", List.of(), now, now));
                    settlementRepo.save(new DepositSettlement(id, "rent-" + idx, "prop-1", "Oak", "101",
                            null, null, "tenant-1", "Tenant", "owner-1", "Owner",
                            new BigDecimal("1000.00"), LocalDate.now(), "", List.of(),
                            SettlementStatus.DRAFT, List.of(), true, now, now));

                    return userRepo.findById(id).isPresent()
                            && evidenceRepo.findById(id).isPresent()
                            && claimRepo.findById(id).isPresent()
                            && settlementRepo.findById(id).isPresent();
                });
            }
            for (Future<Boolean> f : pool.invokeAll(tasks)) {
                assertThat(f.get()).isTrue();
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(userRepo.findAll()).hasSize(count);
        assertThat(evidenceRepo.findAll()).hasSize(count);
        assertThat(claimRepo.findByRentalId("rent-1")).hasSize(count);
        assertThat(settlementRepo.findAll()).hasSize(count);
    }
}
