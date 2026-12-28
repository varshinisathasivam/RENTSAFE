package com.rentsafe.auth.security;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;

class TokenRevocationServiceTest {

    @Test
    void shouldRevokeTokenAndExpireAutomatically() {
        TokenRevocationService service = new TokenRevocationService();
        assertThat(service.isRevoked("jti-1")).isFalse();

        service.revoke("jti-1", Instant.now().plusSeconds(60));
        assertThat(service.isRevoked("jti-1")).isTrue();

        service.revoke("jti-expired", Instant.now().minusSeconds(1));
        assertThat(service.isRevoked("jti-expired")).isFalse();
    }

    @Test
    void shouldIgnoreNullInputsAndSupportClear() {
        TokenRevocationService service = new TokenRevocationService();
        service.revoke(null, Instant.now().plusSeconds(60));
        service.revoke("jti-null-exp", null);

        assertThat(service.isRevoked(null)).isFalse();
        assertThat(service.isRevoked("jti-null-exp")).isFalse();

        service.revoke("jti-2", Instant.now().plusSeconds(60));
        service.clear();
        assertThat(service.isRevoked("jti-2")).isFalse();
    }

    @Test
    void shouldBeThreadSafeUnderConcurrentRevocationsAndChecks() throws Exception {
        TokenRevocationService service = new TokenRevocationService();
        int count = 200;
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Boolean>> tasks = new ArrayList<>();
            Instant exp = Instant.now().plusSeconds(120);
            for (int i = 0; i < count; i++) {
                String jti = "jti-" + i;
                tasks.add(() -> {
                    service.revoke(jti, exp);
                    return service.isRevoked(jti);
                });
            }
            List<Future<Boolean>> results = pool.invokeAll(tasks);
            for (Future<Boolean> result : results) {
                assertThat(result.get()).isTrue();
            }
        } finally {
            pool.shutdownNow();
        }
    }
}
