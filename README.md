# Spring PetClinic: CI/CD and DevSecOps

"Projet fil rouge DevOps / DevSecOps", ESPRIM, 5th year Cloud & Cybersecurity, 2026–2027.

> **Livrables :** [rapport technique (PDF)](livrables/Rapport_technique_PetClinic_DevOps.pdf) ·
> [présentation de la soutenance (PDF)](livrables/Presentation_soutenance_PetClinic_DevOps.pdf) ·
> [script de la soutenance](docs/SCRIPT_SOUTENANCE.md) · [preuves E01–E12](docs/EVIDENCE.md) ·
> [release v4.2.0](https://github.com/Givemeboga/spring-petclinic/releases/tag/v4.2.0)

This repository is a fork of [spring-projects/spring-petclinic](https://github.com/spring-projects/spring-petclinic)
(Spring Boot 4.2, Java 17, Maven). The application is **not rewritten**: the project industrializes it so
that every change goes automatically through tests, quality and security checks before a versioned
artifact is published and deployed, in a controlled and reversible way, to a local Kubernetes cluster.

- Upstream state: tag `baseline-upstream`. Everything after it is our work: `git log baseline-upstream..`
- Releases (Git tags, artifacts in Nexus): `v4.0.0` (CI, quality, artifacts), `v4.1.0` (Compose, Kubernetes
  deployment), `v4.2.0` (monitoring, security scans, UI redesign, documentation). Evidence of each release:
  `docs/evidence/release-*.md`.
- Requirement-by-requirement proofs: [docs/EVIDENCE.md](docs/EVIDENCE.md). Operations: [docs/RUNBOOK.md](docs/RUNBOOK.md).

## Architecture

```mermaid
flowchart LR
  dev[Developer] -->|push / PR| gh[GitHub]
  gh -->|webhook via smee.io| jenkins[Jenkins<br/>Multibranch Pipeline]
  subgraph toolchain [Docker Desktop: infra/docker-compose.yml]
    jenkins --> dind[Docker-in-Docker<br/>Testcontainers, image build]
    jenkins --> sonar[SonarQube<br/>Quality Gate]
    jenkins --> nexus[Nexus<br/>Maven + Docker registry]
  end
  jenkins -->|commit status| gh
  subgraph minikube [Minikube profile petclinic]
    app[petclinic Deployment] --> mysql[(MySQL + PVC)]
    prom[Prometheus] -->|scrape /actuator/prometheus| app
    grafana[Grafana] --> prom
  end
  jenkins -->|deploy.sh, smoke tests| app
  nexus -->|image pull| app
```

Pipeline (`Jenkinsfile`), on every branch and pull request; the last four stages run only on `main` and
release tags:

```mermaid
flowchart LR
  A[Checkout<br/>version] --> B[Build] --> C[Unit tests] --> D[Integration tests<br/>MySQL] --> E[SonarQube] --> F[Quality Gate]
  F --> G[Dependency-Check<br/>CVSS ≥ 7 blocks] --> H[Package] --> I[Publish to Nexus*] --> J[Docker build] --> K[Trivy<br/>HIGH/CRITICAL blocks]
  K --> L[Push image*] --> M[Deploy to Minikube*] --> N[Smoke tests*<br/>rollback on failure]
```

`*` = `main` and `vX.Y.Z` tags only. Any failing stage stops the pipeline: nothing is published or
deployed from a red build.

## Repository layout

| Path | Content |
|------|---------|
| `src/` | The PetClinic application (upstream) plus our tests, DTO security fix and metrics |
| `Jenkinsfile` | The CI/CD pipeline |
| `Dockerfile`, `.dockerignore` | Application image (multi-stage, non-root, JRE Alpine pinned by digest) |
| `docker-compose.yml`, `.env.example` | Application + MySQL with Docker Compose |
| `k8s/` | Kubernetes manifests: namespace, CI service account, MySQL, application, monitoring |
| `scripts/` | `deploy.sh`, `smoke-test.sh`, `rollback.sh`, `backup-db.sh`, `restore-db.sh` |
| `infra/` | Local toolchain: Jenkins (configuration as code), SonarQube, Nexus, smee, Minikube setup |
| `monitoring/` | Grafana dashboard (JSON) |
| `dependency-check-suppressions.xml`, `.trivyignore.yaml` | Reviewed security exceptions (with owner and expiry) |
| `docs/` | Guides, runbook, evidence, report, demo script, work split |

## Prerequisites

| Tool | Version used | Needed for |
|------|--------------|------------|
| Java (JDK) | 17 | building and running locally (the Maven wrapper downloads Maven) |
| Docker Desktop (WSL 2) | 4.x, Docker 29 | integration tests (Testcontainers), Compose, the toolchain |
| Minikube | 1.39 | Kubernetes deployment |
| Git Bash | any | the `scripts/` and `infra/` shell scripts on Windows |
| RAM | 16 GB minimum for the full stack | WSL limits in `%UserProfile%\.wslconfig` (see [docs/RUNBOOK.md](docs/RUNBOOK.md)) |

SonarQube needs `vm.max_map_count=262144` in the Docker Desktop VM: see [docs/SONARQUBE.md](docs/SONARQUBE.md).

## Configuration variables

No secret is in Git. Each place has a committed **template** with placeholders; the real file is git-ignored.

| File (git-ignored) | Template | Used by | Variables |
|--------------------|----------|---------|-----------|
| `.env` | `.env.example` | `docker-compose.yml` | `APP_IMAGE`, `APP_PORT`, `MYSQL_USER`, `MYSQL_PASSWORD`, `MYSQL_ROOT_PASSWORD` |
| `infra/.env` | `infra/.env.example` | toolchain and Jenkins credentials | `JENKINS_ADMIN_ID`, `JENKINS_ADMIN_PASSWORD`, `JENKINS_URL`, `GITHUB_USER`, `GITHUB_TOKEN`, `GITHUB_WEBHOOK_SECRET`, `SMEE_URL`, `SONAR_ADMIN_PASSWORD`, `SONAR_DB_PASSWORD`, `SONAR_WEBHOOK_SECRET`, `NEXUS_ADMIN_PASSWORD`, `NEXUS_DEPLOY_PASSWORD`, `NEXUS_ACCEPT_EULA`, `NEXUS_PULL_PASSWORD`, `PETCLINIC_DB_PASSWORD`, `PETCLINIC_DB_ROOT_PASSWORD`, `GRAFANA_ADMIN_PASSWORD`, `NVD_API_KEY` |
| Kubernetes Secrets `petclinic-db`, `nexus-registry` | `k8s/secret.example.yaml` | cluster | created by `scripts/deploy.sh` from Jenkins credentials |

Application settings (Spring Boot): profile `mysql` with `MYSQL_URL`, `MYSQL_USER`, `MYSQL_PASS`
(`src/main/resources/application-mysql.properties`); in Kubernetes they come from the ConfigMap
`petclinic-config` and the Secret `petclinic-db`.

## Run it

### 1. Locally (H2 in-memory database)

```powershell
./mvnw spring-boot:run
```

Open http://localhost:8080. Tests: `./mvnw test` (unit), `./mvnw verify` (unit + integration, needs Docker).

### 2. With Docker Compose (application + MySQL)

```powershell
Copy-Item .env.example .env      # then set real values in .env
docker compose up -d
docker compose ps
```

Open http://localhost:8080 (or `APP_PORT`). The image comes from the Nexus registry (`docker login
localhost:8082` first). Details: [docs/COMPOSE.md](docs/COMPOSE.md).

### 3. The CI/CD toolchain

```powershell
Copy-Item infra/.env.example infra/.env     # then fill in the values
docker compose -f infra/docker-compose.yml up -d --build
```

| Service | URL |
|---------|-----|
| Jenkins | http://localhost:8085 |
| SonarQube | http://localhost:9000 |
| Nexus | http://localhost:8081 |

Everything is configured automatically (Jenkins configuration as code, init jobs for SonarQube and
Nexus). Details: [docs/JENKINS.md](docs/JENKINS.md), [docs/SONARQUBE.md](docs/SONARQUBE.md), [docs/NEXUS.md](docs/NEXUS.md).

### 4. On Minikube

```powershell
bash infra/minikube/setup.sh        # cluster, namespace, CI service account (idempotent)
bash infra/minikube/monitoring.sh   # Prometheus and Grafana
```

The application is then deployed by the pipeline on every build of `main` and every release tag.
Access:

```powershell
minikube -p petclinic service petclinic -n petclinic --url
minikube -p petclinic service grafana -n monitoring --url
```

Details: [docs/KUBERNETES.md](docs/KUBERNETES.md), [docs/MONITORING.md](docs/MONITORING.md).

## Documentation

| Guide | Topic | Requirements |
|-------|-------|--------------|
| [CONTRIBUTING.md](CONTRIBUTING.md) | Branches, commits, pull requests, reviews | E01 |
| [docs/JENKINS.md](docs/JENKINS.md) | Toolchain, pipeline, versioning, triggers | E02, E03 |
| [docs/TESTING.md](docs/TESTING.md) | Unit and integration tests, blocking failure demo | E04, E05 |
| [docs/SONARQUBE.md](docs/SONARQUBE.md) | Analysis, coverage, Quality Gate | E06 |
| [docs/NEXUS.md](docs/NEXUS.md) | Maven repositories, release procedure | E07 |
| [docs/DOCKER.md](docs/DOCKER.md), [docs/COMPOSE.md](docs/COMPOSE.md) | Image, registry, Compose | E08 |
| [docs/KUBERNETES.md](docs/KUBERNETES.md) | Manifests, deployment, smoke tests, rollback | E09 |
| [docs/MONITORING.md](docs/MONITORING.md) | Metrics, Prometheus, Grafana, alerts | E10 |
| [docs/SECURITY.md](docs/SECURITY.md) | Dependency-Check, Trivy, exceptions, residual risk | E11 |
| [docs/RUNBOOK.md](docs/RUNBOOK.md) | Diagnostics, backup and restore, rollback, limitations | E12 |
| [docs/DESIGN.md](docs/DESIGN.md) | UI redesign | J3.5 |
| [docs/EVIDENCE.md](docs/EVIDENCE.md) | Proof for each requirement | all |
| [docs/DEMO.md](docs/DEMO.md) | 15-minute demonstration script | |
| [livrables/](livrables/) | Technical report and defense presentation (PDF) | |
| [docs/report/rapport/](docs/report/rapport/) | Report sources (HTML, CSS, charts) and build script | |
| [docs/TASKS.md](docs/TASKS.md), [docs/WORK_SPLIT.md](docs/WORK_SPLIT.md) | Tasks, work split, declarations | |

## Upstream application

The PetClinic domain (owners, pets, visits, veterinarians), its database profiles (H2, MySQL,
PostgreSQL) and IDE instructions are documented upstream:
[spring-projects/spring-petclinic](https://github.com/spring-projects/spring-petclinic#readme).
Changes we made to the application code are limited to tests, Prometheus metrics, configuration
externalization and security fixes (see [docs/evidence/sonar-02-after.md](docs/evidence/sonar-02-after.md)).

## License

The Spring PetClinic sample application is released under version 2.0 of the
[Apache License](https://www.apache.org/licenses/LICENSE-2.0).
