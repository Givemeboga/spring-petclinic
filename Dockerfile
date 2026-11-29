# syntax=docker/dockerfile:1
#
# Spring PetClinic image (requirement E08).
#
# The image is built from the jar produced and tested by the pipeline (Package stage), the same
# artifact that is published to Nexus: the image never contains code that was not tested.
#
#   ./mvnw -B package -DskipTests
#   docker build -t spring-petclinic:<version> .
#
# Stage 1 splits the jar into Spring Boot layers (dependencies change rarely, application code
# often), so a new build only re-creates the small top layers. Stage 2 is the runtime image:
# JRE only, no build tools, no shell tools beyond the base image, non-root user.

ARG BASE_IMAGE=eclipse-temurin:17.0.21.1_2-jre-alpine@sha256:2b4113ae80e31f103b284dd3bc3e008add670cf8555417b5b289fa1128f2f0a3

# ---------------------------------------------------------------- stage 1: extract layers
FROM ${BASE_IMAGE} AS extract
WORKDIR /build
COPY target/spring-petclinic-*.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --destination extracted

# ---------------------------------------------------------------- stage 2: runtime
FROM ${BASE_IMAGE}

# Traceability: filled by the pipeline (version, git commit, build date)
ARG VERSION=dev
ARG REVISION=unknown
ARG CREATED=unknown
LABEL org.opencontainers.image.title="spring-petclinic" \
      org.opencontainers.image.description="Spring PetClinic - Projet fil rouge DevOps / DevSecOps (ESPRIT)" \
      org.opencontainers.image.source="https://github.com/Givemeboga/spring-petclinic" \
      org.opencontainers.image.licenses="Apache-2.0" \
      org.opencontainers.image.version="${VERSION}" \
      org.opencontainers.image.revision="${REVISION}" \
      org.opencontainers.image.created="${CREATED}"

# Dedicated unprivileged user with a fixed numeric id (Kubernetes runAsNonRoot can check it)
RUN addgroup -S -g 10001 petclinic && adduser -S -D -H -u 10001 -G petclinic petclinic

WORKDIR /app
# Least changing layers first
COPY --from=extract --chown=10001:10001 /build/extracted/dependencies/ ./
COPY --from=extract --chown=10001:10001 /build/extracted/spring-boot-loader/ ./
COPY --from=extract --chown=10001:10001 /build/extracted/snapshot-dependencies/ ./
COPY --from=extract --chown=10001:10001 /build/extracted/application/ ./

USER 10001:10001

# JVM sized from the container memory limit, not from the host
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75.0 -XX:+ExitOnOutOfMemoryError"

EXPOSE 8080

# Docker / Compose health status. Kubernetes uses its own liveness and readiness probes.
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -q -O - http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
