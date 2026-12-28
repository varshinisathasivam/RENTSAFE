package com.rentsafe.evidence.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.Status;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;

class EvidenceStorageHealthIndicatorTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldReportUpWhenStorageDirectoryIsWritable() {
        LocalEvidenceStorageService storage = new LocalEvidenceStorageService(tempDir.toString());
        EvidenceStorageHealthIndicator indicator = new EvidenceStorageHealthIndicator(storage);

        Health health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.UP);
        assertThat(health.getDetails()).containsEntry("writable", true);
        assertThat(health.getDetails().values().toString()).doesNotContain(tempDir.toString());
    }

    @Test
    void shouldReportDownWhenStorageDirectoryIsDeleted() throws Exception {
        Path subDir = tempDir.resolve("ephemeral");
        LocalEvidenceStorageService storage = new LocalEvidenceStorageService(subDir.toString());
        Files.deleteIfExists(subDir);

        EvidenceStorageHealthIndicator indicator = new EvidenceStorageHealthIndicator(storage);
        Health health = indicator.health();
        assertThat(health.getStatus()).isEqualTo(Status.DOWN);
        assertThat(health.getDetails()).containsEntry("writable", false);
    }
}
