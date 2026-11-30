# Tasks

Task list for the project, split across the three team members.
Replace `Member A/B/C` with your names. Each task is done on its own `feature/*` branch
and merged into `develop` through a pull request (see [CONTRIBUTING.md](../CONTRIBUTING.md)).

Status: `todo` · `in progress` · `review` · `done`

| ID | Requirement | Milestone | Task | Owner | Status | Pull request |
|----|-------------|-----------|------|-------|--------|--------------|
| T01 | E01 | J1 | Tag `baseline-upstream`, remove upstream GitHub workflows and `k8s/` manifests | Member A | done | #1 |
| T02 | E01 | J1 | Git strategy: `main` / `develop` / `feature/*`, `CONTRIBUTING.md`, branch protection on GitHub | Member A | done | #1 |
| T03 | E02 | J1 | Declarative `Jenkinsfile` (Multibranch Pipeline), GitHub webhook | Member A | done | #3, #4 |
| T04 | E03 | J1 | Non-interactive build, version with build number and git short SHA | Member A | done | #3 |
| T05 | E04 | J1 | New unit tests (≥5 scenarios, ≥2 components, ≥1 error case, Mockito) | Member B | done | #2 |
| T06 | E05 | J1 | Failsafe integration tests `*IT` with Testcontainers MySQL (≥3 scenarios, ≥1 controlled failure) | Member B | done | #2 |
| T07 | E05 | J1 | Blocking failure demo (`demo/failing-test` branch) | Member B | done | #2 |
| T08 | E06 | J2 | SonarQube analysis, blocking Quality Gate, JaCoCo coverage | Member C | done | #5 |
| T09 | E06 | J2 | Fix major Sonar issues, record before/after in `docs/evidence/` | Member C | done | #6 |
| T10 | E07 | J2 | Nexus `distributionManagement`, `mvn deploy` from Jenkins, `settings.xml` from Jenkins | Member A | done | #7 |
| T11 | E08 | J2 | Multi-stage `Dockerfile`, `.dockerignore`, image tagged version + SHA, push to registry | Member C | done | #8 |
| T12 | E08 | J3 | `docker-compose.yml` (app + MySQL) with `.env.example` | Member C | done | #11 |
| T13 | E09 | J3 | Kubernetes manifests (namespace, MySQL, app, ConfigMap, Secret template, probes, resources) | Member A | done | #12 |
| T14 | E09 | J3 | Deploy stage to Minikube, `scripts/smoke-test.sh`, `scripts/rollback.sh` | Member A | done | #12 |
| T15 | — | J3.5 | UI redesign (`docs/DESIGN.md`, tokens, all screens) | Member B | done | #16 |
| T16 | E10 | J4 | Micrometer Prometheus endpoint, Prometheus + Grafana on Minikube | Member B | done | #17 |
| T17 | E10 | J4 | Grafana dashboard JSON, alert rule and trigger procedure | Member B | done | #17 |
| T18 | E11 | J4 | OWASP Dependency-Check (`failBuildOnCVSS=7`) and Trivy image scan, exception procedure | Member C | done | #19 |
| T19 | E12 | J4 | `README.md`, `docs/RUNBOOK.md` (diagnostics, MySQL backup/restore, rollback) | Member C | done | #20 |
| T20 | — | J4 | `docs/EVIDENCE.md`, `docs/report/`, `docs/DEMO.md`, `docs/WORK_SPLIT.md` | All | review | |
