# Release 4.1.0: first deployment to Kubernetes through the pipeline (J3)

| | |
|---|---|
| Date | 2026-11-29 |
| Version bump | PR #13: `develop` → `4.1.0-SNAPSHOT` (4.0.0 already released) |
| Release PR | #14 `develop` → `main`, merge commit `b04b0d5` |
| Tag | `v4.1.0` (annotated) on `b04b0d5` |
| Content | J3: Docker Compose (#11), Kubernetes deployment, smoke tests, rollback (#12) |

Screenshots to capture: Jenkins stage views of `main` #3 and `v4.1.0` #1 (every stage green except the
two J4 stages, skipped); `kubectl rollout history`; the application opened through
`minikube -p petclinic service petclinic -n petclinic`; Nexus Browse of the three repositories.

## Builds

| Jenkins build | Trigger | Result | What it proves |
|---------------|---------|--------|----------------|
| `PR-13` #1 `4.1.0-SNAPSHOT-1-5c7c8c1` | version bump PR | ✅ | |
| `develop` #11 `4.1.0-SNAPSHOT-11-f492d05` | merge of #13 | ✅ | Release PR built only after `develop` was green |
| `PR-14` #1 `4.1.0-SNAPSHOT-1-aceeb75` | release PR | ✅ | 95 unit + 7 integration tests, Quality Gate OK, image built; no deployment from a PR |
| `main` #3 `4.1.0-SNAPSHOT-3-b04b0d5` | merge into `main` | ✅ | **First Deploy to Minikube and Smoke tests run by Jenkins**: snapshot published, image pushed, rollout complete, smoke tests 5/5 |
| `v4.1.0` #1 `4.1.0` | tag push (webhook) | ✅ | Release `4.1.0` published, image `:4.1.0` pushed, **deployed and smoke-tested** |

Smoke tests of `v4.1.0` #1:

```
PASS  health is UP
PASS  readiness is UP (database reachable)
PASS  owner search returns the seeded owners
PASS  veterinarians page lists the seeded veterinarians
PASS  deployed version is commit b04b0d5
All smoke tests passed
```

Stages skipped by design: OWASP Dependency-Check and Trivy image scan (milestone J4).

## Artifacts in Nexus after the release

| Repository | Versions |
|------------|----------|
| `maven-releases` | `4.0.0`, **`4.1.0`** |
| `maven-snapshots` | `4.0.0-20261129.022209-1`, **`4.1.0-20261129.152525-1`** |
| `docker-hosted` | `4.0.0`, `4.0.0-SNAPSHOT-2-8a2b3de`, **`4.1.0`** (`sha256:5796aad20691957a6b9079b31f7d53e3c07ed29790574e737911a52bafabec36`), **`4.1.0-SNAPSHOT-3-b04b0d5`** (`sha256:23351657f1bf2372ffb9c7948352270c6baa91a6341123a359d7659a7f033b50`) |

## Cluster after the release

| Check | Result |
|-------|--------|
| Image of the `petclinic` Deployment | `host.docker.internal:8082/spring-petclinic:4.1.0` |
| `kubectl rollout history` (last entries) | 7 `Jenkins spring-petclinic/main #3 - 4.1.0-SNAPSHOT-3-b04b0d5`, 8 `Jenkins spring-petclinic/v4.1.0 #1 - 4.1.0` |
| `/actuator/info` | version `4.1.0`, build number `1`, git commit `b04b0d5` |
| Pods | `mysql` Running (unchanged), `petclinic` Running, 0 restarts |
| Data | the owner created during the J3 rollback test is still present after both Jenkins deployments (volume untouched) |

Earlier revisions (1 to 6) are the manual verification runs of `docs/KUBERNETES.md`.

## Secrets

Searched the console logs of `main` #3 and `v4.1.0` #1 for the actual values of the Nexus deploy
password, the Nexus pull password, the MySQL application password and the MySQL root password:
**0 occurrences** of each. Jenkins reports "Masking supported pattern matches of $NEXUS_PASSWORD" and
"… $DB_PASSWORD or $DB_ROOT_PASSWORD or $PULL_PASSWORD" for the push and deploy steps.

## Traceability chain

`v4.1.0` (Git tag) → commit `b04b0d5` → Jenkins `v4.1.0` #1 → jar `4.1.0` in `maven-releases` → image
`spring-petclinic:4.1.0` (digest above) → Kubernetes revision 8 (change cause names the build) →
`/actuator/info` of the running pod (version, build number, commit).

## Environment note

Free RAM was about 4 GB during the release and the WSL memory limit was still 24 GB of 32 GB (the cause
of three Docker Desktop restarts during the day, see `docs/KUBERNETES.md`). Builds were run one at a
time; no restart happened during this release.
