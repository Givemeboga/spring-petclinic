# SonarQube: analysis after fixes

| | |
|---|---|
| Date | 2026-11-29 |
| Branch | `fix/sonar-findings` (on top of `feature/sonarqube`) |
| Jenkins | build `4.0.0-SNAPSHOT-2-4923a23`: `Quality gate is 'OK'`, pipeline **SUCCESS** |

Screenshots to capture: SonarQube project overview (gate passed), Measures, Jenkins stage view of the
green build. Compare with [sonar-01-before.md](sonar-01-before.md).

## Quality Gate: OK

| Condition | Threshold | Before | After |
|-----------|-----------|--------|-------|
| Coverage (overall) | ≥ 60 % | 94.6 % | **95.8 %** |
| Duplicated lines | ≤ 3 % | 0.0 % | 1.6 % |
| Reliability rating | A | A | A |
| **Security rating** | A | **D** | **A** |
| Coverage on new code | ≥ 80 % | — | 92.3 % |
| Issues on new code | 0 | — | **0** |
| **Gate** | | **ERROR** | **OK** |

## Before / after

| Metric | Before | After |
|--------|--------|-------|
| Vulnerabilities (security issues) | 10 | **0** |
| Blocker issues | 3 | **0** |
| High severity issues | 15 | **0** |
| Open issues (all) | 48 | 22 (medium/low/info maintainability only) |
| Coverage (unit + integration) | 94.6 % | 95.8 % |
| Unit tests | 94 | 95 |
| Integration tests | 6 | 7 |

## Fixes applied

| Finding | Fix | Proof |
|---------|-----|-------|
| `java:S4684` × 10 (Security, High): web forms bound directly to JPA entities | Requests are bound to `OwnerForm`, `PetForm` and `VisitForm`, which expose only the form fields. Controllers load the entities and copy the fields explicitly. The `Owner` shown on the pet/visit pages is never a bound parameter. Routes, field names, views and messages unchanged. | **Real vulnerability reproduced before the fix**: `PetAndVisitIT.addPetRequestCannotModifyTheOwner` sends a valid add-pet request with extra `firstName=Hacked` / `telephone` parameters. Before: the owner was renamed to "Hacked" in MySQL (test failed). After: the owner is unchanged (test passes). |
| `java:S2699` × 3 (Blocker): upstream tests without assertion | `findAll()` tests now assert that the seeded vets are returned, also from the cache | `MySqlIntegrationTests`, `PetClinicIntegrationTests`, `PostgresIntegrationTests` |
| `java:S1192` (High): repeated literals | Constants for view names, model keys, field names and messages | `OwnerController`, `PetController` |
| `java:S115` (High): constant naming | `PET_NAME`, `PET_TYPE_NAME`, `PET_BIRTH_DATE` | `PetValidatorTests` |
| `java:S8688` (new code): `LocalDate.now()` without zone | `LocalDate.now(ZoneId.systemDefault())`: the clinic's local date, made explicit | `PetController`, `VisitController`, `VisitForm`, `Visit` |
| `java:S5778` (new code): several throwing calls in a lambda | Arguments prepared before `assertThatThrownBy` | `PetControllerUnitTest` |

## Remaining issues (accepted)

22 maintainability issues of medium, low or info severity, all in upstream code (for example
`java:S1117` local variable hiding a field, `java:S5838` AssertJ style, `java:S5738` deprecated API in
tests). They do not affect security or reliability and do not fail the Quality Gate; fixing them would
mean rewriting upstream code outside the project scope. Any new issue fails the gate
(`Issues on new code > 0`).
