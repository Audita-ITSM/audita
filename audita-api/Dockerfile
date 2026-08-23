# syntax=docker/dockerfile:1.7

# ── Build stage ─────────────────────────────────────────────────────────────────
FROM eclipse-temurin:25.0.3_9-jdk-noble AS builder
WORKDIR /app

ENV GRADLE_OPTS="-Dorg.gradle.wrapper.networkTimeout=60000 -Dorg.gradle.internal.http.connectionTimeout=60000 -Dorg.gradle.internal.http.socketTimeout=60000"

COPY settings.gradle.kts build.gradle.kts gradle.properties ./
COPY gradle gradle
COPY gradlew ./

COPY domain/build.gradle.kts domain/
COPY application/build.gradle.kts application/
COPY infrastructure/build.gradle.kts infrastructure/
COPY api/build.gradle.kts api/

RUN chmod +x ./gradlew

# Prime Gradle dependency cache using only build scripts.
RUN sh -c 'for i in 1 2 3; do ./gradlew :api:dependencies --no-daemon && exit 0; sleep 5; done; exit 1'

COPY domain/src domain/src
COPY application/src application/src
COPY infrastructure/src infrastructure/src
COPY api/src api/src

RUN sh -c 'for i in 1 2 3; do ./gradlew :api:bootJar --no-daemon && exit 0; sleep 5; done; exit 1'

# ── Runtime stage ────────────────────────────────────────────────────────────────
FROM eclipse-temurin:25.0.3_9-jre-noble
WORKDIR /app

# Install curl for Docker healthcheck (not included in JRE base image)
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*

COPY --from=builder --chown=65532:65532 /app/api/build/libs/audita-api.jar app.jar

USER 65532:65532

EXPOSE 8080
ENV HOST=0.0.0.0
ENV HOSTNAME=0.0.0.0

HEALTHCHECK --interval=15s --timeout=5s --start-period=90s --retries=3 \
    CMD curl -f http://localhost:8080/actuator/health || exit 1

# Virtual threads available natively in Java 25 — no flag needed
ENTRYPOINT ["java", "-jar", "app.jar"]
