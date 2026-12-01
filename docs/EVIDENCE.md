# Evidence: requirements ↔ proofs

For each requirement (E01–E12) and each item of the jury checklist, where the proof is: a file in the
repository, a Jenkins stage or report, a measured result, and the **screenshot to capture** for the
report and the defense backup plan (store them in `docs/evidence/screenshots/`, named
`<id>-<what>-<YYYYMMDD-HHMM>.png`).

Jenkins URLs are relative to http://localhost:8085/job/spring-petclinic/.

## Requirements E01–E12

| ID | Requirement | Proof in the repository | Proof in the tools | Measured result | Screenshot to capture |
|----|-------------|-------------------------|--------------------|-----------------|-----------------------|
| **E01** | Git & traceability | `README.md`, `CONTRIBUTING.md` (main / develop / feature/*, conventional commits), `docs/TASKS.md`, tag `baseline-upstream` | GitHub: 19 pull requests, ruleset `protect-main-develop` (PR + 1 approval, no force push), PR reviews (#16, #18) | every change merged through a PR; `git log baseline-upstream..` = our work | E01-branches (network graph), E01-ruleset, E01-pr-list, E01-pr-review (#18 "changes requested") |
| **E02** | Pipeline as code | `Jenkinsfile` (14 stages in the required order, commented), `infra/jenkins/casc/jobs/spring-petclinic.groovy` (Multibranch job), `infra/jenkins/casc/jenkins.yaml` | Jenkins Multibranch job, GitHub webhook through smee (`docs/JENKINS.md`); commit statuses on PRs | push → build in seconds; push/deploy stages only on `main` and tags | E02-stage-view (all 14 stages green on `main` or a tag), E02-webhook-delivery, E02-pr-status-check |
| **E03** | Build, version | `Jenkinsfile` Checkout stage (`<pom>-<build>-<sha>`, tag → `X.Y.Z`), `pom.xml` (`build.number`, manifest), `./mvnw -B` | `/actuator/info` (version, build, commit); image tags in Nexus | e.g. `4.1.0-SNAPSHOT-3-b04b0d5`, release `4.1.0` | E03-build-version (console: version line), E03-actuator-info |
| **E04** | Unit tests | `OwnerControllerUnitTest` (8), `PetControllerUnitTest` (4), `VisitControllerUnitTest` (4): 16 new scenarios, 3 controllers, error cases, Mockito; `docs/TESTING.md` | Jenkins **Unit tests** stage, JUnit report (`target/surefire-reports`) | 95 unit tests, 100 % pass | E04-junit-report |
| **E05** | Integration tests | `integration/AbstractMySqlIT` (Testcontainers MySQL 26.10), `OwnerRegistrationIT` (3), `PetAndVisitIT` (4, incl. controlled failures and the mass-assignment test); `demo/failing-test` branch | Jenkins **Integration tests** stage, separate Failsafe report | 7 integration tests, 100 % pass; blocking demo: unit stage red, all later stages skipped | E05-failsafe-report, E05-blocking-failure (stage view of `demo/failing-test`) |
| **E06** | SonarQube | `pom.xml` (sonar + JaCoCo unit + IT), `infra/sonarqube/init.sh` (gate `petclinic-gate`), `docs/SONARQUBE.md`, `docs/evidence/sonar-01-before.md`, `sonar-02-after.md` | SonarQube project `spring-petclinic`; Jenkins **SonarQube analysis** + **Quality Gate** (`abortPipeline: true`) | gate ERROR → **OK** after fixes; coverage **95.8 %** (target ≥ 60 %) | E06-sonar-before, E06-sonar-after, E06-quality-gate-conditions |
| **E07** | Nexus | `pom.xml` `distributionManagement`, `infra/jenkins/casc/jenkins.yaml` (Config File Provider, credentials injected), `infra/nexus/init.sh`, `docs/NEXUS.md` | Nexus `maven-releases`, `maven-snapshots`; Jenkins **Publish to Nexus** | releases `4.0.0`, `4.1.0` (immutable: redeploy refused) and snapshots | E07-nexus-releases, E07-nexus-snapshots, E07-publish-log |
| **E08** | Docker, Compose | `Dockerfile` (multi-stage, uid 10001, base pinned by digest, healthcheck), `.dockerignore`, `docker-compose.yml`, `.env.example`, `docs/DOCKER.md`, `docs/COMPOSE.md` | Nexus `docker-hosted`; Jenkins **Docker build**, **Push image** | tags `4.1.0`, `4.1.0-SNAPSHOT-3-b04b0d5` (never `latest` only) | E08-registry-tags, E08-compose-ps (healthy) |
| **E09** | Kubernetes | `k8s/` (namespace, MySQL + PVC + Service, app Deployment + Service, ConfigMap, `secret.example.yaml`, CI RBAC), `scripts/deploy.sh`, `smoke-test.sh`, `rollback.sh`, `docs/KUBERNETES.md` | Jenkins **Deploy to Minikube**, **Smoke tests** (rollback on failure) | smoke tests 5/5; manual rollback and automatic rollback (bad image) tested, no downtime | E09-get-all, E09-rollout-history, E09-smoke-tests-log, E09-rollback |
| **E10** | Monitoring | `pom.xml` (`micrometer-registry-prometheus`), `k8s/monitoring/`, `monitoring/grafana-dashboard.json`, `infra/minikube/monitoring.sh`, `docs/MONITORING.md` | Prometheus targets and alerts, Grafana dashboard "Spring PetClinic" | 3 alert rules; `PetclinicDown` and `PetclinicHighErrorRate` triggered and resolved; Grafana password from a Secret | E10-dashboard, E10-targets-up, E10-alert-firing, E10-alert-resolved |
| **E11** | DevSecOps | `pom.xml` (`dependency-check-maven`, `failBuildOnCVSS 7`), `Jenkinsfile` (Trivy `HIGH,CRITICAL --exit-code 1`), `dependency-check-suppressions.xml`, `.trivyignore.yaml`, `docs/SECURITY.md` | Jenkins **OWASP Dependency-Check** (HTML report), **Trivy image scan** (`trivy-report.json`) | first scan blocked (CVE-2022-31691, false positive, reviewed exception); Trivy 0 HIGH/CRITICAL, 4 MEDIUM documented | E11-dependency-check-report, E11-dependency-check-blocked, E11-trivy-log |
| **E12** | Operability | `README.md`, `docs/RUNBOOK.md`, `scripts/backup-db.sh`, `scripts/restore-db.sh` | | restore tested: total data loss → identical row counts, smoke tests 5/5 (RUNBOOK §4.3); rollback tested (KUBERNETES.md) | E12-restore-log |

## Jury checklist

The items below follow the acceptance criteria and milestones of the specification. **Check the wording
against §12 of the official specification** and adjust the left column if it differs.

| # | Checklist item | Status | Proof |
|---|----------------|--------|-------|
| 1 | Repository with README, branch strategy, PR-based merges, task list | ✅ | E01 |
| 2 | Declarative Jenkinsfile, Multibranch, triggered by webhook | ✅ | E02 |
| 3 | Stages in the required order; a failure stops downstream stages | ✅ | E02, E05 (blocking demo) |
| 4 | Non-interactive, reproducible build; version identifiable in artifact and image | ✅ | E03 |
| 5 | Unit tests: ≥ 5 scenarios, ≥ 2 components, ≥ 1 error case, mocks, 100 % pass, report archived | ✅ 16 scenarios, 3 components | E04 |
| 6 | Integration tests: ≥ 3 end-to-end scenarios, ≥ 1 controlled failure, isolated test DB, separate reports | ✅ 7 scenarios | E05 |
| 7 | Simulated failure shown to block the pipeline | ✅ | `demo/failing-test`, `docs/TESTING.md` |
| 8 | SonarQube analysis, blocking Quality Gate, coverage ≥ 60 %, before/after | ✅ 95.8 % | E06 |
| 9 | Artifacts published to Nexus (snapshots and releases), credentials not committed | ✅ | E07 |
| 10 | Docker image (multi-stage, non-root, pinned, healthcheck), tagged and pushed; Compose with `.env.example` | ✅ | E08 |
| 11 | App + DB on Minikube: ConfigMap, Secret template, probes, resources, PVC | ✅ | E09 |
| 12 | Smoke tests run by Jenkins and failing the build on error | ✅ | E09 |
| 13 | Rollback documented and demonstrated | ✅ | E09, RUNBOOK §5 |
| 14 | Prometheus + Grafana, dashboard JSON, alert rule triggered with proof, admin UIs protected | ✅ | E10 |
| 15 | Dependency-Check (CVSS ≥ 7) and Trivy (HIGH/CRITICAL) blocking, justified; exceptions with owner and expiry | ✅ | E11 |
| 16 | No secret in Git or in logs | ✅ | `docs/SECURITY.md` (summary), `docs/evidence/release-4.1.0.md` (0 password occurrences in logs) |
| 17 | README + RUNBOOK with tested restore / rollback | ✅ | E12 |
| 18 | Full pipeline green (J4) | ✅ release 4.2.0, all 14 stages | `docs/evidence/release-4.2.0.md` |
| 19 | Report, defense presentation, script, work split and declarations | ✅ report and presentation; AI declaration to sign by the team | `livrables/` (report and presentation, PDF), `docs/SCRIPT_SOUTENANCE.md`, `docs/WORK_SPLIT.md` |

## Recorded evidence files

| File | Content |
|------|---------|
| `docs/evidence/sonar-01-before.md` | First SonarQube analysis: gate ERROR, findings |
| `docs/evidence/sonar-02-after.md` | After fixes: gate OK, coverage, fixed issues |
| `docs/evidence/release-4.0.0.md` | Release J1 + J2: builds, Nexus artifacts, image |
| `docs/evidence/release-4.1.0.md` | Release J3: first deployment by Jenkins, smoke tests, secrets check |
| `docs/evidence/release-4.2.0.md` | Release J4: all 14 stages green, scans, deployment, an incident and its fix |
| `docs/evidence/ui/before/`, `ui/after/` | UI redesign screenshots, 10 screens × 3 widths |
| `docs/SECURITY.md` § Results | Dependency-Check and Trivy results, residual risk |
| `docs/MONITORING.md` § Verification | Alerts triggered and resolved |
| `docs/KUBERNETES.md` § Verification | Least privilege, deployment, smoke tests, rollback tests |
| `docs/RUNBOOK.md` § 4.3 | Backup and restore test |

## Commands to regenerate the proofs

```powershell
$env:KUBECTL = "minikube -p petclinic kubectl -- --context petclinic"
minikube -p petclinic kubectl -- --context petclinic -n petclinic get all,pvc,configmap,secret
minikube -p petclinic kubectl -- --context petclinic -n petclinic rollout history deployment/petclinic
minikube -p petclinic kubectl -- --context petclinic -n monitoring get pods,svc
bash scripts/backup-db.sh
git log --oneline baseline-upstream..main
```
