package com.rentsafe.evidence.storage;

import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Actuator health indicator verifying that the configured local evidence storage directory
 * exists and is writable. Host paths are intentionally omitted from health details.
 */
@Component("evidenceStorage")
public class EvidenceStorageHealthIndicator implements HealthIndicator {

    private final LocalEvidenceStorageService storageService;

    public EvidenceStorageHealthIndicator(LocalEvidenceStorageService storageService) {
        this.storageService = storageService;
    }

    @Override
    public Health health() {
        Path baseDir = storageService.getBaseDir();
        if (Files.isDirectory(baseDir) && Files.isWritable(baseDir)) {
            return Health.up().withDetail("writable", true).build();
        }
        return Health.down().withDetail("writable", false).build();
    }
}
