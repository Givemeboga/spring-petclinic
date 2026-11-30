# Technical report: industrializing Spring PetClinic (CI/CD and DevSecOps)

> **Skeleton.** This file follows the required outline and contains technical facts only. Sections
> marked `TODO (team)` are to be written by the team. Proofs are listed in [../EVIDENCE.md](../EVIDENCE.md).

---

## Title page

- Projet fil rouge DevOps / DevSecOps — ESPRIM, 5th year Cloud & Cybersecurity, 2026–2027
- Team: TODO (team) — Member A, Member B, Member C
- Supervisor: TODO (team)
- Repository: https://github.com/Givemeboga/spring-petclinic
- Date: TODO (team)

## Summary (10–15 lines)

TODO (team). Facts to cover:

- Starting point: upstream Spring PetClinic (Spring Boot 4.2, Java 17, Maven), no CI of ours, tag `baseline-upstream`.
- Result: one Jenkins pipeline (14 stages) from commit to a deployment on Minikube, with blocking tests,
  Quality Gate, dependency and image scans, smoke tests and automatic rollback.
- Artifacts versioned and traceable (`<version>-<build>-<sha>`, releases `4.0.0`, `4.1.0`), stored in Nexus.
- Observability: Prometheus metrics, Grafana dashboard, 3 alert rules (tested).
- Security: SonarQube security rating A, mass-assignment fix, Dependency-Check and Trivy with 0
  HIGH/CRITICAL shipped, no secret in Git or logs, least privilege everywhere.

---

## 1. Initial state and scope

| Item | Initial state (tag `baseline-upstream`) |
|------|------------------------------------------|
| Application | Spring PetClinic: owners, pets, visits, veterinarians (server-rendered, Thymeleaf) |
| Stack | Spring Boot 4.2.0, Java 17, Maven wrapper, Spring Data JPA, H2 (default) / MySQL / PostgreSQL profiles |
| Architecture | Monolith, one jar, embedded Tomcat, relational database |
| Tests | upstream unit and slice tests (`*Tests`), no separate integration test phase |
| CI | upstream GitHub Actions workflows (removed: Jenkins is the only CI) |
| Packaging | jar; upstream `k8s/` manifests for PostgreSQL with service bindings (removed) |

Limits observed: no quality gate, no artifact repository, no versioned image, no deployment procedure,
no monitoring, no security scan, forms bound directly to JPA entities (mass assignment).

DevOps objectives: requirements E01–E12 (see section 8). TODO (team): context and motivation.

Scope rule: the application is not rewritten; code changes only for tests, Prometheus metrics,
configuration externalization and security fixes (plus the J3.5 UI redesign, templates and styles only).

## 2. Target architecture

### Global CI/CD diagram

```mermaid
flowchart LR
  dev[Developer] -->|git push / pull request| gh[GitHub<br/>main, develop, feature/*]
  gh -->|webhook| smee[smee.io relay]
  smee --> jenkins
  subgraph toolchain [Docker Desktop: infra/docker-compose.yml, network petclinic-ci]
    jenkins[Jenkins 2.580.3<br/>configuration as code]
    dind[Docker-in-Docker]
    sonar[SonarQube 26.11<br/>+ PostgreSQL]
    nexus[Nexus 3.98<br/>maven-releases, maven-snapshots, docker-hosted]
    jenkins -->|Testcontainers, docker build| dind
    jenkins -->|analysis| sonar
    sonar -->|Quality Gate webhook| jenkins
    jenkins -->|mvn deploy, docker push| nexus
  end
  jenkins -->|commit status| gh
  subgraph cluster [Minikube profile petclinic]
    subgraph ns1 [namespace petclinic]
      app[petclinic Deployment<br/>NodePort 30080] --> db[(MySQL 26.10<br/>PVC mysql-data)]
    end
    subgraph ns2 [namespace monitoring]
      prom[Prometheus 3.16] --> app
      graf[Grafana 12.4<br/>NodePort 30300] --> prom
    end
  end
  jenkins -->|deploy.sh with SA jenkins-deployer, smoke-test.sh| app
  nexus -->|image pull, k8s-puller| app
```

### Components and flows

| Component | Role | Version |
|-----------|------|---------|
| GitHub | source, pull requests, reviews, branch protection | |
| smee.io + smee-client | relays webhooks to the local Jenkins | 5.0.0 |
| Jenkins | Multibranch Pipeline, credentials | 2.580.3 LTS |
| Docker-in-Docker | isolated daemon for Testcontainers and image builds | 29.10.1 |
| SonarQube | static analysis, coverage, Quality Gate | 26.11.0 Community |
| Nexus | Maven repositories and Docker registry | 3.98.3 |
| Minikube | Kubernetes cluster (Docker driver, containerd) | 1.39, Kubernetes 1.37.0 |
| Prometheus / Grafana | metrics, alerts / dashboard | 3.16.0 / 12.4.16 |

### Environments

| Environment | Where | Database | Deployed by |
|-------------|-------|----------|-------------|
| Developer machine | `./mvnw spring-boot:run` | H2 in memory | developer |
| Tests in CI | Docker-in-Docker | Testcontainers MySQL (throwaway) | pipeline |
| Compose | `docker-compose.yml` | MySQL container + volume | developer |
| Minikube | namespace `petclinic` | MySQL + PVC | pipeline (`main`, tags) |

### Git strategy and responsibilities

- `main` = released code, `develop` = integration, `feature/*` / `fix/*` / `docs/*` = one task each;
  merges only through PRs with one approval (ruleset); release = PR `develop` → `main` + tag `vX.Y.Z`.
- Conventional commits. Details: [../../CONTRIBUTING.md](../../CONTRIBUTING.md).
- Responsibilities: [../WORK_SPLIT.md](../WORK_SPLIT.md), [../TASKS.md](../TASKS.md). TODO (team).

## 3. CI implementation

### Jenkinsfile (commented)

TODO (team): include the commented `Jenkinsfile` (appendix or excerpts per stage) and explain each stage.

| # | Stage | Branches | Blocking condition | Reports |
|---|-------|----------|--------------------|---------|
| 1 | Checkout | all | | version computed |
| 2 | Build | all | compilation | |
| 3 | Unit tests | all | any failure | JUnit (surefire), JaCoCo |
| 4 | Integration tests | all | any failure, or no test run (`failIfNoTests`) | JUnit (failsafe), JaCoCo IT |
| 5 | SonarQube analysis | all | | SonarQube |
| 6 | Quality Gate | all | gate not OK (`abortPipeline: true`) | |
| 7 | OWASP Dependency-Check | all | CVSS ≥ 7 | HTML + JSON |
| 8 | Package | all | | jar archived, fingerprinted |
| 9 | Publish to Nexus | `main`, tags | | |
| 10 | Docker build | all | | |
| 11 | Trivy image scan | all | HIGH / CRITICAL | JSON |
| 12 | Push image | `main`, tags | | |
| 13 | Deploy to Minikube | `main`, tags | rollout failure (automatic rollback) | diagnostics |
| 14 | Smoke tests | `main`, tags | any check (automatic rollback) | |

### Triggers

GitHub webhook (push, pull request) → smee.io → Jenkins `/github-webhook/`, signature verified with a
shared secret. PR builds report a commit status to GitHub. Branch indexing as a fallback.

### Build and versions

- `./mvnw -B`, dependencies from Maven Central through the wrapper; versions pinned by the Spring Boot BOM.
- Version: `<pom version>-<build number>-<git short sha>` (e.g. `4.1.0-SNAPSHOT-3-b04b0d5`); on a tag
  `vX.Y.Z` → `X.Y.Z` (`versions:set`). Same value in the jar manifest, `/actuator/info` and the image tag.

### Runs

TODO (team): table of notable builds (link to `docs/evidence/release-*.md`), duration per stage, screenshot.

## 4. Automated validation

### Test matrix

| Level | Tool | Classes | Scenarios | Data | Report |
|-------|------|---------|-----------|------|--------|
| Unit | JUnit 5, Mockito, Surefire | `OwnerControllerUnitTest`, `PetControllerUnitTest`, `VisitControllerUnitTest` (+ upstream `*Tests`) | 16 new (95 in total) | mocks | `target/surefire-reports` |
| Integration | Failsafe, Testcontainers MySQL 26.10 | `OwnerRegistrationIT`, `PetAndVisitIT` | 7 (incl. controlled failures, mass-assignment protection) | schema + seed data of the app, fresh container | `target/failsafe-reports` |
| Smoke | `scripts/smoke-test.sh` (curl) | | 5: health, readiness, owner search, vets, deployed commit | seeded data | build log |

Details: [../TESTING.md](../TESTING.md).

### Coverage

JaCoCo (unit + integration) sent to SonarQube: **95.8 %** overall (target ≥ 60 %), 92.3 % on new code
(gate ≥ 80 %). Coverage exclusions: `PetClinicApplication` (entry point) and `PetClinicRuntimeHints` (native-image
hints), no business logic. TODO (team): comment.

### Blocking demo

Branch `demo/failing-test`: one unit test expects a wrong message → **Unit tests** red, every later stage
skipped. TODO (team): screenshot.

## 5. Quality, artifacts and containers

### SonarQube and Quality Gate

Gate `petclinic-gate` (created as code by `infra/sonarqube/init.sh`):

| Condition | Threshold |
|-----------|-----------|
| Coverage | ≥ 60 % |
| Coverage on new code | ≥ 80 % |
| Duplicated lines | ≤ 3 % |
| Reliability, security rating | A |
| New issues | 0 |

### Fixes

First analysis: gate **ERROR** → after fixes: **OK**. Main fix: forms bound to DTOs (`OwnerForm`,
`PetForm`, `VisitForm`) instead of JPA entities (mass assignment), proven by an integration test.
Details: [../evidence/sonar-01-before.md](../evidence/sonar-01-before.md), [../evidence/sonar-02-after.md](../evidence/sonar-02-after.md).

### Nexus

`maven-releases` (redeploy refused), `maven-snapshots`, `docker-hosted` (port 8082). Users
`jenkins-deployer` (publish only) and `k8s-puller` (read only). `settings.xml` from the Config File
Provider, credentials injected at run time. GAV: `org.springframework.samples:spring-petclinic:<version>`.

### Docker and Compose

- Multi-stage `Dockerfile`: build stage JDK, runtime `eclipse-temurin:17.0.21.1_2-jre-alpine` pinned by
  digest, uid 10001, healthcheck on `/actuator/health`, ~67 MB base.
- Tags: exact version (+ build + sha), never only `latest`; image tags immutable in Nexus.
- `docker-compose.yml`: app + MySQL, healthchecks, configuration from `.env` (template `.env.example`).

## 6. Kubernetes deployment

### Manifests

| File | Object |
|------|--------|
| `k8s/namespace.yaml` | Namespace `petclinic` (Pod Security `restricted`, warn/audit) |
| `k8s/ci/jenkins-deployer.yaml` | ServiceAccount + Role + RoleBinding (namespace only, no delete/exec) |
| `k8s/mysql/*` | PVC 1 Gi RWO, Deployment (Recreate), Service ClusterIP |
| `k8s/app/*` | ConfigMap (profile `mysql`), Deployment (init container, probes, resources), Service NodePort 30080 |
| `k8s/secret.example.yaml` | Secret template (placeholders) |

### Storage, configuration, services

TODO (team): explain PVC, ConfigMap vs Secret (Secrets created by `deploy.sh` from Jenkins credentials,
through temporary files, never on the command line), probes (startup / liveness / readiness), resources
(250m/512Mi → 1 CPU/768Mi), rolling update `maxUnavailable: 0`.

### Proof

`kubectl get/describe/logs/rollout history` outputs: [../KUBERNETES.md](../KUBERNETES.md) § Verification.

### Recovery

- Rollback: `scripts/rollback.sh` (`kubectl rollout undo`), automatic on failed rollout or smoke tests;
  tested with a non-existent image (HTTP 200 the whole time).
- Database: `scripts/backup-db.sh` / `restore-db.sh` (mysqldump), tested after a total data loss
  ([../RUNBOOK.md](../RUNBOOK.md) §4.3).

## 7. Observability and security

### Metrics, dashboard, alert

- `micrometer-registry-prometheus`, `/actuator/prometheus` (only `health`, `info`, `prometheus` exposed).
- Dashboard `monitoring/grafana-dashboard.json`: availability, request rate, error rate, latency
  (p50/p95/p99), CPU, JVM memory, database connections, alerts firing.
- Alerts: `PetclinicDown` (up == 0 for 1 min), `PetclinicHighErrorRate` (5xx > 5 % for 1 min),
  `PetclinicSlowResponses` (p95 > 1 s for 5 min).
  Triggered and resolved: [../MONITORING.md](../MONITORING.md) § Verification.

### Scans

| Tool | Rule | Result |
|------|------|--------|
| OWASP Dependency-Check 13.0.0 | CVSS ≥ 7 blocks | first run blocked: CVE-2022-31691 (false positive on devtools, not shipped) → reviewed exception, expiry 2027-06-30 |
| Trivy 0.76.2 | HIGH/CRITICAL blocks | 0 HIGH/CRITICAL; 4 MEDIUM in Alpine (libexpat, zlib), fixed versions exist |

### Secret management

Templates only in Git (`.env.example`, `infra/.env.example`, `k8s/secret.example.yaml`); Jenkins
credentials used with `withCredentials` (masked); Kubernetes Secrets created at deploy time; no default
admin password in any tool. Verified: 0 occurrences of any password in build logs.

### Fixed vulnerabilities

TODO (team): mass assignment (SonarQube), other fixes from `sonar-02-after.md`, residual risk table from
[../SECURITY.md](../SECURITY.md).

## 8. Results and limits

### Requirements ↔ evidence

See [../EVIDENCE.md](../EVIDENCE.md) (one row per requirement E01–E12 + jury checklist).

### Incidents met (and fixes)

| Incident | Cause | Fix |
|----------|-------|-----|
| Integration tests "passed" without running | Failsafe without compiled tests | `test-compile` + `-DfailIfNoTests=true` |
| Webhook returned 405 | smee-client dropped the trailing slash, redirect became GET | `?source=smee` in the target URL |
| Nexus uploads refused (403) | Community Edition EULA not accepted | explicit opt-in `NEXUS_ACCEPT_EULA` |
| Docker Desktop restarting | WSL out of memory with the full stack | `.wslconfig` limits (16 GB, swap) |
| Minikube node IP collided with a toolchain container | dynamic addresses on the same network | fixed address plan (172.28.0.0/24 vs 172.28.1.10) |
| Application crash-looping on cold start | MySQL not ready yet | `wait-for-mysql` init container |
| Grafana 13 segfault on Minikube | runtime incompatibility | pinned Grafana 12.4.16 |
| Restore failed on GTID | dump carried the GTID state | `--set-gtid-purged=OFF` |

TODO (team): complete.

### Technical choices

TODO (team): Docker Desktop + Minikube instead of VMs; Nexus as Docker registry; smee.io for webhooks;
manifests instead of Helm; Deployment for MySQL; Docker-in-Docker instead of the host daemon.

### Limits and improvements

See [../RUNBOOK.md](../RUNBOOK.md) §7. TODO (team): improvements (Helm, GitOps with Argo CD,
Alertmanager, separate Jenkins agents, TLS on the registry, StatefulSet for MySQL, base image bump).

---

## Conclusion

TODO (team).

## Appendices

- A. Work split: [../WORK_SPLIT.md](../WORK_SPLIT.md)
- B. Reproduction guides: [../../README.md](../../README.md), [../JENKINS.md](../JENKINS.md),
  [../KUBERNETES.md](../KUBERNETES.md), [../MONITORING.md](../MONITORING.md), [../RUNBOOK.md](../RUNBOOK.md)
- C. Links: repository, releases, pull requests
- D. Report and log excerpts: TODO (team) — Jenkins stage view, Quality Gate, Dependency-Check summary,
  Trivy table, `kubectl get all`, smoke-test log, alert firing
- E. Commented `Jenkinsfile`
