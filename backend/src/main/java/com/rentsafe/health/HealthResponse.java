package com.rentsafe.health;

import java.time.Instant;

public record HealthResponse(
        String status,
        String service,
        String version,
        String javaVersion,
        Instant timestamp
) {
}
