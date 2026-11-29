# Docker Compose: application + MySQL

This guide covers the Compose part of requirement **E08**: `docker-compose.yml` for the application and
MySQL, with external configuration through environment variables and a `.env.example` template (no
real values in Git).

## Services

| Service | Image | Exposed | Role |
|---------|-------|---------|------|
| `app` | `localhost:8082/spring-petclinic:<version>` (Nexus, published by the pipeline) | `localhost:${APP_PORT}` (8080) | Spring PetClinic, profile `mysql` |
| `mysql` | `mysql:26.10` (same version as the integration tests) | **not exposed** | Database, data in the `mysql-data` volume |

`app` starts only when `mysql` is healthy (`mysqladmin ping`). The app's own health status comes from the
image healthcheck (`/actuator/health`).

## Configuration

The same image runs everywhere; only environment variables change.

| Variable (`.env`) | Used by | Default |
|-------------------|---------|---------|
| `APP_IMAGE` | app | `localhost:8082/spring-petclinic:4.0.0` |
| `APP_PORT` | app | `8080` |
| `MYSQL_USER` | app, mysql | `petclinic` |
| `MYSQL_PASSWORD` | app (`MYSQL_PASS`), mysql | **required**, no default |
| `MYSQL_ROOT_PASSWORD` | mysql | **required**, no default |

`docker compose` refuses to start if a required password is missing (`set MYSQL_PASSWORD in .env`).
The application receives `SPRING_PROFILES_ACTIVE=mysql`, `MYSQL_URL`, `MYSQL_USER` and `MYSQL_PASS`
(read by `application-mysql.properties`).

## Hardening

| Measure | Where |
|---------|-------|
| Database not published on the host | `mysql` has no `ports` |
| Read-only root filesystem, `/tmp` as tmpfs | `app` |
| All Linux capabilities dropped, `no-new-privileges` | `app` |
| Non-root process (uid 10001) | image |
| Secrets only in the git-ignored `.env` | `.env.example` holds placeholders |
| Read-only registry account for pulling | Nexus user `k8s-puller` (role `image-puller`: browse/read on `docker-hosted` only) |

## Start

```powershell
Copy-Item .env.example .env      # then replace the two passwords with long random values
docker login localhost:8082      # user k8s-puller, password NEXUS_PULL_PASSWORD from infra/.env
docker compose up -d
docker compose ps                # app and mysql: healthy
```

Open <http://localhost:8080>. Stop with `docker compose down` (data kept) or `docker compose down -v`
(data deleted).

## Verification (2026-11-29)

| Test | Result |
|------|--------|
| Image `spring-petclinic:4.0.0` pulled from Nexus as `k8s-puller` | ✅ |
| `mysql` then `app` healthy | ✅ |
| `/actuator/health`, `/actuator/info` (version 4.0.0) | ✅ 200 |
| `/actuator/env` | ✅ 404 |
| Owner search returns the seeded owners (Betty and Harold Davis) | ✅ |
| Data in MySQL survives `docker compose down` + `up` | ✅ (row inserted before, still present after) |
| App container: read-only rootfs, `cap_drop: ALL`, user `10001:10001` | ✅ |
| MySQL port published on the host | ✅ none |

## Note on the upstream file

The upstream `docker-compose.yml` started MySQL and PostgreSQL for development. This project targets
MySQL only; the PostgreSQL service is gone, and `PostgresIntegrationTests`, the only test that used it,
is already excluded from the build (see [TESTING.md](TESTING.md)).
