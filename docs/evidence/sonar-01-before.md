# SonarQube: first analysis (before fixes)

| | |
|---|---|
| Date | 2026-11-29 |
| Commit analysed | `feature/sonarqube` (application code identical to `develop` at `0361013`) |
| SonarQube | Community Build 26.11, Quality Gate `petclinic-gate` |
| Jenkins | Quality Gate stage: `Quality gate is 'ERROR'` → pipeline aborted, all later stages skipped |

Screenshots to capture: SonarQube project overview (gate failed), Issues tab filtered on Security,
Jenkins stage view of the blocked build.

## Quality Gate: ERROR

| Condition | Threshold | Actual | Status |
|-----------|-----------|--------|--------|
| Coverage (overall) | ≥ 60 % | **94.6 %** | OK |
| Duplicated lines (overall) | ≤ 3 % | 0.0 % | OK |
| Reliability rating | A | A | OK |
| **Security rating** | A | **D** | **ERROR** |

## Measures

| Metric | Value |
|--------|-------|
| Lines of code | 1 381 |
| Coverage (unit + integration) | 94.6 % |
| Open issues | 48 |
| Security issues | 10 |
| Reliability issues | 5 |
| Maintainability issues | 38 |
| Security hotspots | 0 |
| Duplication | 0.0 % |

Issues by severity: Blocker 3, High 15, Medium 17, Low 7, Info 6.

## Main findings

| Rule | Severity | Count | Where | Meaning |
|------|----------|-------|-------|---------|
| `java:S4684` | Security, High | 10 | `OwnerController`, `PetController`, `VisitController` | Web forms are bound directly onto JPA entities (`Owner`, `Pet`, `Visit`): mass-assignment risk, a crafted request can set fields the form does not show. Upstream only blocks `id` with `setDisallowedFields`. |
| `java:S2699` | Maintainability, Blocker | 3 | `MySqlIntegrationTests`, `PetClinicIntegrationTests`, `PostgresIntegrationTests` | Upstream tests without any assertion |
| `java:S1192` | Maintainability, High | 3 | `OwnerController`, `PetController` | Same string literal repeated (view names, error messages) |
| `java:S115` | Maintainability, High | 2 | `PetValidatorTests` | Constant names not in UPPER_CASE |

The fixes and the second analysis are recorded in `sonar-02-after.md`.
