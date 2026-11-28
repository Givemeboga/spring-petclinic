# Testing strategy

This file covers requirements **E04 (unit tests)** and **E05 (integration tests)**, and how to show that
a failing test blocks the pipeline.

## Overview

| Level | Plugin | Naming | Runs in phase | Report | Database |
|-------|--------|--------|---------------|--------|----------|
| Unit | Surefire | `*Test`, `*Tests` | `test` | `target/surefire-reports/` | none (mocks) or H2 in memory |
| Integration | Failsafe | `*IT` | `integration-test` + `verify` | `target/failsafe-reports/` | MySQL in a Testcontainers container |
| Smoke | `scripts/smoke-test.sh` (J3) | — | after deployment | Jenkins console | MySQL on Minikube |

Commands:

```bash
./mvnw -B test                              # unit tests only
./mvnw -B verify                            # unit + integration tests (Docker required)
./mvnw -B verify -DskipITs                  # everything except integration tests
./mvnw -B verify -Dtest=none -Dsurefire.failIfNoSpecifiedTests=false -Dit.test=OwnerRegistrationIT   # one integration class only
```

The upstream test classes (`*Tests`, including `PetClinicIntegrationTests` and
`MySqlIntegrationTests`) are kept and still run with Surefire, except `PostgresIntegrationTests`,
which is excluded in `pom.xml`: the project targets MySQL only, and that test starts PostgreSQL with
Docker Compose on the fixed host port 5432, so it fails on any machine or Jenkins agent where the port
is already used. MySQL is tested with Testcontainers on a random port.

## Unit tests written by the team (E04)

Package `org.springframework.samples.petclinic.owner`. Pure unit tests: JUnit 5 + Mockito
(`@ExtendWith(MockitoExtension.class)`), no Spring context, repositories mocked. Each controller is
instantiated directly, so the tests run in milliseconds and check only the controller's logic.

| Class | Component under test | Scenario | Type |
|-------|----------------------|----------|------|
| `OwnerControllerUnitTest` | `OwnerController` | Valid new owner is saved, redirect to its page with a success message | success |
| | | Owner with validation errors is not saved, form shown again | **error** |
| | | Update whose form id does not match the URL id is rejected, nothing saved | **error** |
| | | Displaying an unknown owner fails with a clear message | **error** |
| | | Displaying an existing owner fills the details view | success |
| | | Search with exactly one match redirects to that owner (input is trimmed) | success |
| | | Search with no match shows the form with a `notFound` error | **error** |
| `PetControllerUnitTest` | `PetController` | Valid new pet is attached to the owner and saved | success |
| | | Pet born in the future is rejected, nothing saved | **error** |
| | | Duplicate name refused by the DB unique constraint becomes a form error | **error** |
| | | Any other DB integrity error is propagated, not hidden | **error** |
| `VisitControllerUnitTest` | `VisitController` | Visit form prepares a new visit attached to the right pet | success |
| | | Pet not belonging to the owner fails with a clear message | **error** |
| | | Visit booked for tomorrow is added and saved | success |
| | | Visit dated today or in the past is rejected, nothing saved | **error** |

Total: **15 scenarios, 3 components, 9 error cases**, all with Mockito mocks
(spec minimum: 5 scenarios, 2 components, 1 error case).

## Integration tests written by the team (E05)

Package `org.springframework.samples.petclinic.integration`, base class `AbstractMySqlIT`.

- The full application starts on a random port with the `mysql` profile.
- The database is a disposable **MySQL container** (Testcontainers, image `mysql:26.10`), shared by all
  `*IT` classes. It is created empty and initialised by the application's own
  `db/mysql/schema.sql` and `data.sql`, so **every run starts from the same seeded dataset**.
- Requests are real HTTP calls (form posts and page loads), so each test goes through
  controller → validation → JPA repository → MySQL, then checks both the database (repository) and
  the rendered page.
- Every test creates its own owner with a unique last name: tests are independent of each other
  and of their execution order.
- Docker is **required**. These tests are intentionally not skipped when Docker is missing: they
  fail, so the pipeline can never be green without running them.

| Class | Scenario | Type |
|-------|----------|------|
| `OwnerRegistrationIT` | Create owner → persisted in MySQL → shown on the owner details page | end-to-end |
| | Owner with an invalid telephone is rejected, validation message shown, **nothing persisted** | **controlled failure** |
| | Search by last name returns the seeded owners (Betty and Harold Davis) | end-to-end |
| `PetAndVisitIT` | Add a pet to an owner → persisted → visible on the owner page | end-to-end |
| | Book a visit for a pet → persisted → visible on the owner page | end-to-end |
| | Pet born in the future is rejected, **nothing persisted** | **controlled failure** |

Total: **6 scenarios, 2 controlled failures** (spec minimum: 3 scenarios, 1 controlled failure).

## Demonstrating a blocking failure

The branch `demo/failing-test` contains one extra commit that breaks a unit test on purpose
(`OwnerControllerUnitTest` expects a wrong success message). It is never merged.

To demonstrate:

1. Push the branch (or re-run its job in Jenkins):
   ```bash
   git push origin demo/failing-test
   ```
2. The Multibranch Pipeline builds it automatically.
3. Expected result: the **unit tests** stage fails (1 failure in `OwnerControllerUnitTest`), the build
   is marked failed, and **every later stage is skipped** (integration tests, SonarQube, package,
   Nexus, Docker, deployment). The JUnit report in Jenkins shows the failing test and the
   expected/actual message.
4. Capture: the stage view with the red stage and the skipped stages, and the test report.

Locally, the same failure is visible with:

```bash
git switch demo/failing-test
./mvnw -B test        # BUILD FAILURE, 1 test failed
git switch develop
```
