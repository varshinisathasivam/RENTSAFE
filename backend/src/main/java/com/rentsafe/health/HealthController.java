package com.rentsafe.health;

import com.rentsafe.common.api.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    private final String serviceName;
    private final String version;

    public HealthController(
            @Value("${spring.application.name:rentsafe-backend}") String serviceName,
            @Value("${app.version:0.1.0-SNAPSHOT}") String version) {
        this.serviceName = serviceName;
        this.version = version;
    }

    @GetMapping
    public ApiResponse<HealthResponse> checkHealth() {
        HealthResponse payload = new HealthResponse(
                "UP",
                serviceName,
                version,
                System.getProperty("java.version"),
                Instant.now()
        );
        return ApiResponse.ok(payload, "RENTSAFE backend is running.");
    }
}
