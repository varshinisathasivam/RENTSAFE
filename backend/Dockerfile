# Multi-stage build for RENTSAFE Spring Boot backend (Java 17)
FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -DskipTests package

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# Run as a non-root user with a dedicated writable directory for temporary evidence files.
RUN addgroup -S rentsafe && adduser -S rentsafe -G rentsafe \
    && mkdir -p /var/lib/rentsafe/evidence \
    && chown -R rentsafe:rentsafe /app /var/lib/rentsafe

COPY --from=build /app/target/*.jar /app/app.jar

USER rentsafe
EXPOSE 8080

ENV SERVER_PORT=8080 \
    EVIDENCE_STORAGE_DIR=/var/lib/rentsafe/evidence

HEALTHCHECK --interval=30s --timeout=5s --start-period=20s --retries=3 \
    CMD wget -q -O /dev/null http://localhost:${SERVER_PORT}/actuator/health || exit 1

ENTRYPOINT ["java", "-XX:+UseContainerSupport", "-XX:MaxRAMPercentage=75.0", "-jar", "/app/app.jar"]
