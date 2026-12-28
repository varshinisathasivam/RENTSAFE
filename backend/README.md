# RENTSAFE Backend (Spring Boot 3 + Java 17)

REST API backend for **RENTSAFE — Rental Evidence & Deposit Protection**.

> **Current Stage:** Phase 1 Foundation (project scaffold, health check, `ApiResponse<T>` envelope, CORS config, global exception handling, and unit tests). No database schema, entities, or authentication endpoints have been added yet pending teammate alignment.

## Prerequisites
- **Java 17+** (JDK 17 or 21; compiled with `<java.version>17</java.version>`)
- **Maven 3.9+**

## Project Structure
```text
backend/
├── pom.xml
└── src/
    ├── main/
    │   ├── java/com/rentsafe/
    │   │   ├── RentsafeApplication.java
    │   │   ├── common/
    │   │   │   ├── api/ApiResponse.java
    │   │   │   └── exception/          # ApiException hierarchy + GlobalExceptionHandler
    │   │   ├── config/CorsConfig.java
    │   │   └── health/                 # HealthController + HealthResponse
    │   └── resources/
    │       ├── application.yml
    │       └── application-dev.yml
    └── test/
        └── java/com/rentsafe/
            ├── RentsafeApplicationTests.java
            ├── common/exception/GlobalExceptionHandlerTest.java
            └── health/HealthControllerTest.java
```

## Build, Test & Run
```bash
cd backend

# Run unit tests
mvn test

# Build executable JAR (runs tests)
mvn clean package

# Run the application (defaults to dev profile on port 8080)
mvn spring-boot:run
```

## Available Endpoints (Phase 1)
| Method | Path | Description |
|--------|------|-------------|
| `GET` | `/api/v1/health` | Application health wrapped in `ApiResponse<HealthResponse>` |
| `GET` | `/actuator/health` | Spring Boot Actuator health endpoint |
| `GET` | `/actuator/info` | Spring Boot Actuator info endpoint |

### Standard Response Envelope
Matches `web/src/types/index.ts` (`ApiResponse<T>`):
```json
{
  "success": true,
  "data": {
    "status": "UP",
    "service": "rentsafe-backend",
    "version": "0.1.0-SNAPSHOT",
    "javaVersion": "17.x",
    "timestamp": "2026-12-28T02:45:00Z"
  },
  "message": "RENTSAFE backend is running."
}
```

## Environment Variables
| Variable | Default | Description |
|----------|---------|-------------|
| `SERVER_PORT` | `8080` | HTTP server port |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://localhost:3000` | Comma-separated allowed origins for `/api/**` |

## Pending Teammate Decisions (Before Phase 2+)
- **Database (Teammate 2):** Confirm engine (PostgreSQL vs. MySQL), ERD/DDL schema, ID strategy, Flyway ownership, and media storage strategy (local disk vs. object storage).
- **Frontend (Teammate 1):** Confirm Web vs. Mobile contract alignment for Inspections, Agreements, Signatures, Settlements, and Notifications, plus JWT token storage/refresh flow.
