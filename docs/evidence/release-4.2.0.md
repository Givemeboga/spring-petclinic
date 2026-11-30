# Release 4.2.0: milestone J4, full pipeline green

| | |
|---|---|
| Date | 2026-11-29 |
| Version bump | PR #21: `develop` → `4.2.0-SNAPSHOT` (4.1.0 already released) |
| Release PR | #22 `develop` → `main`, merge commit `edd9894` |
| Tag | `v4.2.0` (annotated) on `edd9894` |
| Content | J4: monitoring (#17), DevSecOps scans (#19), final docs (#20), J3.5 UI redesign (#16, #18), 4.1.0 evidence (#15) |
| Before the release | database backup with `scripts/backup-db.sh` (RUNBOOK §6) |

This is the first release that runs **all 14 stages** of the pipeline, including OWASP Dependency-Check
and the Trivy image scan, before publishing and deploying.

## Builds

| Jenkins build | Trigger | Duration | Result | What it proves |
|---------------|---------|----------|--------|----------------|
| `develop` #17 `4.1.0-SNAPSHOT-17-af462cf` | merge of #18 | | ✅ | UI iteration 2 integrated |
| `PR-21` #1 `4.2.0-SNAPSHOT-1-f37a417` | version bump PR | | ✅ | new version line |
| `develop` #18 `4.2.0-SNAPSHOT-18-3092bb2` | merge of #21 | | ✅ | release PR opened only after `develop` was green |
| `PR-22` #1 `4.2.0-SNAPSHOT-1-f8298ad` | release PR | 3.0 min | ✅ | 98 unit + 10 integration tests, Quality Gate OK, Dependency-Check and Trivy pass; no deployment from a PR |
| `main` #4 `4.2.0-SNAPSHOT-4-edd9894` | merge into `main` | 3.2 min | ❌ Push image | incident below: registry unreachable, **nothing pushed or deployed** |
| `main` #5 `4.2.0-SNAPSHOT-5-edd9894` | rebuild after the fix | 3.5 min | ✅ | all 14 stages: snapshot published, image pushed, deployed, smoke tests 5/5 |
| `v4.2.0` #1 `4.2.0` | tag push (webhook) | 3.8 min | ✅ | release `4.2.0` published, image `:4.2.0` pushed, **deployed and smoke-tested** |

### `v4.2.0` #1, stage by stage

| Stage | Result |
|-------|--------|
| Unit tests | ✅ 98 tests, 0 failures |
| Integration tests | ✅ 10 tests (Testcontainers MySQL), incl. `HomeDashboardIT` |
| SonarQube analysis, Quality Gate | ✅ gate `OK` |
| OWASP Dependency-Check | ✅ no finding with CVSS ≥ 7 (analysis 3 s, cached database) |
| Package, Publish to Nexus | ✅ `spring-petclinic-4.2.0.jar` → `maven-releases` |
| Docker build, Trivy image scan | ✅ 0 HIGH / CRITICAL (Alpine 3.24.4, 73 packages, and every jar) |
| Push image | ✅ `spring-petclinic:4.2.0`, digest `sha256:c188aeff06ef1a59c8bcceb690ffe95b1c4e6ee9f950228d7962b601cb5586e1` |
| Deploy to Minikube | ✅ `mysql` and `petclinic` rolled out |
| Smoke tests | ✅ 5/5: health, readiness, owner search, vets, deployed commit `edd9894` |

## Incident during the release: registry unreachable (`main` #4)

| | |
|---|---|
| Symptom | **Push image** failed: `docker login host.docker.internal:8082` → `Error response from daemon: Get "…/v2/": EOF` (plain-HTTP registry API at `host.docker.internal:8082`) |
| Impact | none on the running application: Deploy and Smoke tests were skipped, the cluster kept the previous version. The snapshot jar of this build was already in `maven-snapshots` (harmless, snapshots are not deployed). |
| Diagnosis | Nexus healthy inside the Docker network (`http://nexus:8082/v2/` → 401, authentication required), but its published ports 8081/8082 answered nothing on the host: Docker Desktop port forwarding had stopped (known issue, RUNBOOK §3.5). SonarQube's port 9000 had the same problem. |
| Fix | `docker restart petclinic-ci-nexus-1` (and `petclinic-ci-sonarqube-1` for the browser), check `localhost:8082/v2/` → 401 from the host and from the Docker-in-Docker daemon, rebuild `main` (#5) |
| Time to recover | about 6 minutes from the failure to a green `main` build |
| Lesson | the pipeline order did its job: a failure before **Push image** can never lead to a partial deployment. RUNBOOK §3.5 already described the fix. |

## Artifacts in Nexus after the release

| Repository | Versions |
|------------|----------|
| `maven-releases` | `4.0.0`, `4.1.0`, **`4.2.0`** |
| `docker-hosted` | `4.0.0`, `4.0.0-SNAPSHOT-2-8a2b3de`, `4.1.0`, `4.1.0-SNAPSHOT-3-b04b0d5`, **`4.2.0`**, **`4.2.0-SNAPSHOT-5-edd9894`** |

## Cluster after the release

| Check | Result |
|-------|--------|
| Image of the `petclinic` Deployment | `host.docker.internal:8082/spring-petclinic:4.2.0` |
| `kubectl rollout history` (last entries) | 10 `Jenkins spring-petclinic/main #5 - 4.2.0-SNAPSHOT-5-edd9894`, 11 `Jenkins spring-petclinic/v4.2.0 #1 - 4.2.0` |
| `/actuator/info` | version `4.2.0`, build number `1`, git commit `edd9894` |
| Pods | `mysql` Running (not restarted by the release, data kept), `petclinic` Running, 0 restarts |
| Prometheus | target `petclinic` `up = 1` on the new pod, no alert firing |

Revision 9 was the manual J4 monitoring test image; the release replaced it with images built by Jenkins.

## Secrets

Searched the console log of `v4.2.0` #1 for the actual values of the MySQL application and root
passwords, the Nexus deploy and pull passwords and the NVD API key: **0 occurrences** of each.

## Traceability chain

`v4.2.0` (Git tag) → commit `edd9894` → Jenkins `v4.2.0` #1 → jar `4.2.0` in `maven-releases` → image
`spring-petclinic:4.2.0` (digest above) → Kubernetes revision 11 (change cause names the build) →
`/actuator/info` of the running pod (version, build number, commit) → Prometheus target `up`.
