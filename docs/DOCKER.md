# Docker: application image

This guide covers requirement **E08**: clean multi-stage `Dockerfile` (non-root user, pinned base
image, healthcheck), `.dockerignore`, image tagged with version and commit (never only `latest`),
pushed to the configured registry (Nexus `docker-hosted`).

## Image design

| Choice | Value | Why |
|--------|-------|-----|
| Source | The jar of the **Package** stage | The image contains exactly the artifact that was tested and published to Nexus |
| Multi-stage | Stage 1 extracts Spring Boot layers, stage 2 is the runtime | Only the small application layer changes between builds (≈ 0.5 MB) |
| Base image | `eclipse-temurin:17.0.21.1_2-jre-alpine`, **pinned by digest** | JRE only (no JDK, no Maven), small (≈ 67 MB compressed), fewer packages so fewer CVEs; the digest makes the build reproducible |
| User | `petclinic`, uid/gid **10001** | Never root; numeric id lets Kubernetes enforce `runAsNonRoot` |
| JVM | `-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError` | Heap sized from the container memory limit; a JVM out of memory restarts instead of hanging |
| Healthcheck | `wget /actuator/health` must return `"status":"UP"` (every 30 s, 60 s start period) | `docker ps` / Compose show the real application state |
| Labels | OCI `version`, `revision` (git commit), `created`, `source`, `licenses` | Trace any image back to its build and commit with `docker inspect` |
| Build context | `.dockerignore` sends **only** `target/spring-petclinic-*.jar` | No source, Git history, `.env` or local file can end up in the image |

Layers of the runtime stage, from least to most frequently changing: `dependencies`,
`spring-boot-loader`, `snapshot-dependencies`, `application`.

### Actuator endpoints

Only `health` and `info` are exposed over HTTP (`application.properties`). Upstream exposed every
endpoint (`*`), including `/actuator/env` and `/actuator/heapdump`, which leak configuration and memory
contents. Verified on the running container: `/actuator/health` and `/actuator/info` → 200,
`/actuator/env` and `/actuator/heapdump` → 404. `prometheus` is added in milestone J4.

## Tags

| Build | Image |
|-------|-------|
| Branch / PR | `host.docker.internal:8082/spring-petclinic:4.0.0-SNAPSHOT-<build>-<sha>`: built, **not pushed** |
| `main` | same naming, **pushed** |
| Tag `v4.0.0` | `host.docker.internal:8082/spring-petclinic:4.0.0`, **pushed** |

There is no `latest` tag: deployments always reference an exact version, which is also what makes a
rollback to the previous version possible (J3).

## Registry

The Nexus `docker-hosted` repository (see [NEXUS.md](NEXUS.md)):

- address **`host.docker.internal:8082`**: the same name works for the Docker-in-Docker daemon of the
  pipeline and for Minikube (J3), so the image name never changes between push and deployment;
- plain HTTP on the local machine, declared as an insecure registry in the Docker-in-Docker daemon
  (`infra/docker-compose.yml`); authentication is still required (anonymous access is disabled);
- write policy **allow once**: a tag can never be overwritten with different content.

## In the pipeline

| Stage | Runs on | What happens |
|-------|---------|--------------|
| Docker build | all | `docker build` with `VERSION`, `REVISION`, `CREATED` build arguments, tag = build version |
| Trivy image scan | all | J4 |
| Push image | `main`, tags | `docker login` with the `nexus-deployer` credential in a **temporary Docker config directory** deleted right after (the password is never stored), then `docker push` |
| post (always) | all | the local image is removed from the Docker-in-Docker daemon |

## Verification (2026-11-29)

| Test | Result |
|------|--------|
| Image runs, Docker health status | ✅ `healthy` |
| Process user in the container | ✅ `uid=10001(petclinic)` |
| `/actuator/env`, `/actuator/heapdump` | ✅ 404 |
| Application pages (`/owners/find`, owner search) | ✅ 200 |
| `/actuator/info` | ✅ build version, build number, git commit |
| Push to Nexus as `jenkins-deployer` from Docker-in-Docker | ✅ |
| Push **different content** with an existing tag | ✅ refused: *cannot be updated as asset already exists and redeploy is not allowed* |
| Pipeline on the feature branch | ✅ Docker build OK, image `…:4.0.0-SNAPSHOT-1-7cd6438`, user `10001:10001`; push skipped (not `main`) |

The test image was deleted from Nexus afterwards.

## Running the image locally

```powershell
./mvnw -B package -DskipTests
docker build -t spring-petclinic:local .
docker run --rm -p 8080:8080 spring-petclinic:local
```

Open <http://localhost:8080>. With the default profile the application uses the in-memory H2
database; `docker-compose.yml` with MySQL comes in milestone J3.

Pull an image published by the pipeline:

```powershell
docker login localhost:8082
docker pull localhost:8082/spring-petclinic:<version>
```
