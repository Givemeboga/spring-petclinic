# SonarQube: code quality and Quality Gate

This guide covers requirement **E06**: analysis on every integration, blocking Quality Gate, JaCoCo
coverage sent to SonarQube, and the record of the first analysis and the fixes.

## Services

Added to `infra/docker-compose.yml`, configured as code like Jenkins:

| Service | Image | Role |
|---------|-------|------|
| `sonarqube` | `sonarqube:26.11.0.134175-community` | Analysis server, UI on <http://localhost:9000> |
| `sonarqube-db` | `postgres:17.12-alpine3.24` | SonarQube database (internal network only) |
| `sonarqube-init` | `curlimages/curl:8.23.0` | One-shot job run at each start (`infra/sonarqube/init.sh`) |

`sonarqube-init` is idempotent and does, in order:

1. waits until SonarQube is `UP`;
2. replaces the default **admin/admin** password with `SONAR_ADMIN_PASSWORD` from `infra/.env`;
3. creates the **petclinic-gate** Quality Gate and sets it as default;
4. creates the webhook **SonarQube → Jenkins** (`/sonarqube-webhook/`), signed with `SONAR_WEBHOOK_SECRET`;
5. generates a **global analysis token** for Jenkins and writes it to a Docker volume shared read-only
   with Jenkins. Jenkins loads it as the `sonar-token` credential (Configuration as Code). The token never
   appears in Git, in `infra/.env` or in the logs, and is regenerated if it becomes invalid.

Jenkins starts only after `sonarqube-init` has completed successfully.

### Prerequisite: `vm.max_map_count`

SonarQube embeds Elasticsearch, which requires `vm.max_map_count >= 262144` in the Linux VM of
Docker Desktop. For the current session:

```powershell
wsl -d docker-desktop sysctl -w vm.max_map_count=262144
```

To make it permanent, add to `%UserProfile%\.wslconfig` and restart WSL (`wsl --shutdown`):

```ini
[wsl2]
kernelCommandLine = "sysctl.vm.max_map_count=262144"
```

Without it, the `sonarqube` container stops at startup with a `max virtual memory areas` error.

## Quality Gate `petclinic-gate`

| Condition | Scope | Fails when | Why |
|-----------|-------|------------|-----|
| Coverage | overall code | < 60 % | Spec target: ≥ 60 % on testable business logic |
| Reliability rating | overall code | worse than A | No open bug |
| Security rating | overall code | worse than A | No open vulnerability |
| Duplicated lines | overall code | > 3 % | Keep duplication low |
| Coverage on new code | new code | < 80 % | New code must come with tests |
| Issues on new code | new code | > 0 | No new issue enters `develop`/`main` |

Conditions on **overall code** apply from the first analysis; conditions on **new code** apply to
changes compared with the previous version.

## In the pipeline

| Stage | What happens |
|-------|--------------|
| Unit tests | JaCoCo agent records coverage in `target/jacoco.exec` |
| Integration tests | `jacoco:prepare-agent-integration` records coverage in `target/jacoco-it.exec` |
| SonarQube analysis | `jacoco:report` + `jacoco:report-integration` (XML + HTML), then `sonar:sonar` inside `withSonarQubeEnv('sonarqube')`, with `sonar.projectVersion` = build version |
| Quality Gate | `waitForQualityGate abortPipeline: true`: SonarQube calls Jenkins back through the webhook; a failed gate **stops the pipeline** |

The JaCoCo HTML reports are published on each build (**Coverage - unit tests**, **Coverage - integration
tests**).

Analysis settings (in `pom.xml`):

| Property | Value | Justification |
|----------|-------|---------------|
| `sonar.projectKey` | `spring-petclinic` | |
| `sonar.coverage.jacoco.xmlReportPaths` | unit + integration XML reports | Coverage of both test levels |
| `sonar.exclusions` | `petclinic.css` | Generated from `src/main/scss` with Bootstrap included; the SCSS sources are analysed |
| `sonar.coverage.exclusions` | `PetClinicApplication`, `PetClinicRuntimeHints` | Entry point and GraalVM native hints: no business logic to test |

## Running an analysis locally

With the toolchain running:

```powershell
./mvnw -B verify org.sonarsource.scanner.maven:sonar-maven-plugin:sonar "-Dsonar.host.url=http://localhost:9000" "-Dsonar.token=<a token you create in SonarQube>"
```

## Results

| Analysis | Quality Gate | Record |
|----------|--------------|--------|
| First analysis, before fixes | **ERROR** (security rating D, 10 issues `java:S4684`) | [evidence/sonar-01-before.md](evidence/sonar-01-before.md) |
| After fixes | **OK** (security A, 0 vulnerabilities, 0 new issues, coverage 95.8 %) | [evidence/sonar-02-after.md](evidence/sonar-02-after.md) |

## Security choices and limitations

- **Admin password**: the default `admin/admin` is replaced at the first start. SonarQube enforces its
  own policy: at least 12 characters with upper case, lower case, a digit and a special character.
- **Webhook URL validation disabled** (`sonar.validateWebhooks=false`): SonarQube refuses webhooks to
  private addresses to prevent SSRF. Jenkins is reachable only on the private Docker network, so the
  check is disabled on this local instance. Only the admin can create webhooks, and the webhook is
  signed with a secret that Jenkins verifies.
- **Community Build**: one analysis per project, no branch or pull request analysis. Every branch
  builds into the same `spring-petclinic` project, and the Quality Gate is evaluated for each analysis,
  so it still blocks any branch whose code fails it.
