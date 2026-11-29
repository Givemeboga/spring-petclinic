# Security: dependency and image scans, exceptions, residual risk

This guide covers requirement **E11** (DevSecOps): OWASP Dependency-Check and Trivy in the pipeline with
justified blocking rules, an exception procedure, and the record of versions, base image, residual risk,
fixes and rescan results. It also summarizes the security measures taken across the project.

## Scans in the pipeline

| Stage | Tool | What is scanned | Blocks the build when | Report |
|-------|------|-----------------|-----------------------|--------|
| OWASP Dependency-Check | `dependency-check-maven` 13.0.0 (NVD data) | Runtime dependencies of the application (test scope excluded: not shipped) | a vulnerability with **CVSS ≥ 7** (HIGH or CRITICAL) | HTML (published in Jenkins) + JSON (archived) |
| Trivy image scan | Trivy 0.76.2 | The image just built: OS packages of the base image and every jar | a vulnerability of severity **HIGH or CRITICAL** (`--exit-code 1`) | table in the log + JSON with all severities (archived) |

Both stages run on **every** build (branches, pull requests, `main`, tags). Trivy runs after **Docker
build** and before **Push image**: a vulnerable image is never pushed or deployed.

### Why these thresholds

- **HIGH / CRITICAL (CVSS ≥ 7) blocks:** these are vulnerabilities that are usually remotely exploitable
  with a serious impact. Shipping one knowingly is not acceptable for a deployable artifact.
- **MEDIUM / LOW are reported, not blocking:** blocking on them would stop the pipeline for findings that
  often have no fix yet, or need conditions that do not apply here, and teams then learn to bypass the
  gate. They are reviewed as residual risk (below) and fixed when a fixed version exists.
- **Same threshold for both tools**, so the rule is simple to explain: nothing HIGH or CRITICAL ships.

### Configuration

| Setting | Where | Why |
|---------|-------|-----|
| `failBuildOnCVSS = 7` | `pom.xml` (plugin configuration) | blocking rule |
| NVD API key from `NVD_API_KEY` | Jenkins credential `nvd-api-key` → `withCredentials` | never on a command line, masked in the logs; without a key the NVD download takes hours |
| OSS Index analyzer disabled | `pom.xml` | it now requires a separate Sonatype account; NVD is the data source |
| Test scope skipped | `pom.xml` | test libraries (Testcontainers, JUnit…) are not in the jar or the image |
| Trivy `--scanners vuln`, `--timeout 20m` | `Jenkinsfile` | vulnerability scan only; the first run downloads the Trivy database |
| Dependency-Check database cache | Jenkins Maven repository (`~/.m2/repository/org/owasp/dependency-check-data`) | incremental updates instead of a full download on each build |
| Trivy binary | Jenkins image, official release, **SHA-256 verified** at build | supply-chain integrity of the scanner itself |

## Exception procedure

A finding that cannot be fixed now is accepted only through a reviewed exception:

1. **Analyse** the finding: affected component, whether the vulnerable code path is used, whether a fixed
   version exists, whether it is a false positive.
2. **Prefer a fix:** upgrade the dependency or the base image, then rescan.
3. If it cannot be fixed now, **add an entry** to the exception file of the tool, with:
   - the **reason** (analysis summary),
   - the **owner** (who follows it up),
   - an **expiry date**.
4. Open a **pull request**; another team member reviews and **approves** it (branch protection makes the
   approval mandatory). The approval is the sign-off.
5. At expiry the tool ignores the exception and the finding **fails the build again**: the exception must be
   re-analysed, never silently extended.

| Tool | Exception file | Expiry enforced by |
|------|----------------|--------------------|
| Dependency-Check | `dependency-check-suppressions.xml` | `until="YYYY-MM-DDZ"` attribute |
| Trivy | `.trivyignore.yaml` | `expired_at:` field |

### Current exceptions

| Tool | Finding | Component | Decision | Owner | Expiry |
|------|---------|-----------|----------|-------|--------|
| Dependency-Check | CVE-2022-31691 (CVSS 9.8) | `spring-boot-devtools` 4.2.0 | **False positive**: the CVE concerns the Spring Tools 4 IDE extensions (Eclipse, VS Code) that use SnakeYAML; it was matched only through the guessed CPE `spring_tools`. Moreover devtools is an optional development dependency excluded from the packaged jar (verified: 0 entries in the jar) and absent from the image. | Givemeboga | 2027-06-30 |
| Trivy | none | | | | |

## Results (2026-11-29)

### Dependency-Check

| Run | Result |
|-----|--------|
| First scan (129 dependencies) | ❌ 1 finding ≥ 7: CVE-2022-31691 on `spring-boot-devtools` → analysed: false positive, not shipped |
| After the reviewed exception | ✅ BUILD SUCCESS, no finding ≥ 7 |

### Trivy (image `spring-petclinic:4.1.0`, base `eclipse-temurin:17.0.21.1_2-jre-alpine`, Alpine 3.24.4)

| Severity | Base image (Alpine packages) | Application jars |
|----------|------------------------------|------------------|
| CRITICAL | 0 | 0 |
| HIGH | 0 | 0 |
| MEDIUM | 4 | 0 |
| LOW | 0 | 0 |

### Residual risk (accepted, not blocking)

| CVE | Package | Installed | Fixed in | Assessment |
|-----|---------|-----------|----------|------------|
| CVE-2026-124317 | libexpat | 2.10.0-r0 | 2.11.0-r0 | Out-of-bounds read in the XML parser library of the OS. The JVM parses XML with its own implementation, not libexpat. |
| CVE-2026-128241 | libexpat | 2.10.0-r0 | 2.11.0-r0 | Concerns the `xmlwf` command-line tool, not present in the image. |
| CVE-2026-134703 | libexpat | 2.10.0-r0 | 2.11.0-r0 | Unicode handling in libexpat; not used by the application. |
| CVE-2026-4738 | zlib | 1.3.2-r1 | 1.4-r0 | Buffer handling in the compression library, which the JVM may use for zip/gzip. Exploitation needs crafted compressed input; the application does not decompress data received from users. Low exposure. |

Fixed versions exist: they arrive with the next Temurin 17 Alpine image. **Action:** move the pinned base
image to the next `17.x-jre-alpine` release (update the tag and digest in the `Dockerfile`), then rescan.

## Versions (current)

| Component | Version | Notes |
|-----------|---------|-------|
| Java | 17 (Temurin 17.0.21.1) | build JDK and runtime JRE |
| Spring Boot | 4.2.0 | dependency versions managed by its BOM |
| Base image | `eclipse-temurin:17.0.21.1_2-jre-alpine`, pinned by digest | JRE only, ~67 MB |
| MySQL | 26.10 | Compose, Kubernetes and integration tests |
| Dependency-Check | 13.0.0 | |
| Trivy | 0.76.2 | |

## Other security measures in the project (summary)

| Area | Measure | Where |
|------|---------|-------|
| Application | Forms bound to DTOs, not JPA entities (mass assignment fixed, proven by an integration test) | `docs/evidence/sonar-02-after.md` |
| Application | Only `health`, `info`, `prometheus` actuator endpoints exposed (no `env`, `heapdump`) | `application.properties` |
| Code quality | SonarQube Quality Gate: security rating A required, no new issue | `docs/SONARQUBE.md` |
| Secrets | Never in Git: `.env` files git-ignored, templates with placeholders, Jenkins credentials (masked), Kubernetes Secrets created at deploy time from temporary files; 0 occurrences of any password in build logs | `docs/evidence/release-4.1.0.md` |
| Least privilege | Nexus `jenkins-deployer` (publish only) and `k8s-puller` (read only); Kubernetes `jenkins-deployer` limited to one namespace, no delete/exec | `docs/NEXUS.md`, `docs/KUBERNETES.md` |
| Containers | Non-root users, read-only root filesystems, all capabilities dropped, `RuntimeDefault` seccomp, resource limits | `Dockerfile`, `k8s/` |
| Artifacts | Released versions and image tags immutable in Nexus (409 / "redeploy is not allowed") | `docs/NEXUS.md`, `docs/DOCKER.md` |
| Admin UIs | No default passwords (Jenkins, SonarQube, Nexus, Grafana); Prometheus not exposed | `docs/MONITORING.md` |
| Supply chain | Pinned versions and digests; kubectl and Trivy verified by SHA-256 at image build | `infra/jenkins/Dockerfile` |

## Pipeline verification (2026-11-29)

Full pipeline of `feature/devsecops` in Jenkins (`4.1.0-SNAPSHOT-1-eaa7e29`): **SUCCESS**.

| Stage | Result |
|-------|--------|
| Unit / integration tests, SonarQube Quality Gate | ✅ 95 + 7 tests, gate OK |
| OWASP Dependency-Check | ✅ no finding ≥ 7 (the reviewed exception applies); analysis 3 s with the cached database; HTML report published |
| Docker build | ✅ image built from the tested jar |
| Trivy image scan | ✅ 0 HIGH / CRITICAL (Alpine 3.24.4, 73 packages, and every jar); JSON report archived |
| Publish, push, deploy, smoke tests | skipped on a feature branch (run on `main` and tags) |

Performance notes: the **first** Trivy run in Jenkins downloads its vulnerability and Java databases
(about 17 minutes); they are then cached in the Jenkins home and the blocking scan takes about 1 second.
The Dependency-Check database was copied once into the Jenkins Maven repository to avoid the same full
NVD download on the first pipeline run.

### Blocking behaviour

The very first Dependency-Check scan **failed the build** on CVE-2022-31691 (CVSS 9.8) before the
exception existed (`One or more dependencies were identified with vulnerabilities that have a CVSS
score greater than or equal to '7.0'`). To demonstrate it again: comment out the `<suppress>` entry in
`dependency-check-suppressions.xml` on a throwaway branch and push it; the **OWASP Dependency-Check**
stage fails and every later stage is skipped.
