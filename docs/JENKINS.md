# Jenkins: setup and pipeline

This guide covers requirements **E02 (Pipeline as Code)** and **E03 (build and versioning)**:
how to start the local CI toolchain, connect it to GitHub, and what the pipeline does.

## Architecture

Everything runs locally on Docker Desktop. The specification only requires a local environment
(§1, §2), so no VM is used: one Compose file starts the whole toolchain the same way on every
team member's machine.

```mermaid
flowchart LR
    dev[Developer] -- git push / PR --> gh[GitHub<br/>Givemeboga/spring-petclinic]
    gh -- webhook --> smeeio[smee.io channel]
    subgraph local["Docker Desktop (infra/docker-compose.yml)"]
        smee[smee client] -- POST /github-webhook/ --> jenkins[Jenkins LTS<br/>JCasC, JDK 17]
        jenkins -- DOCKER_HOST tcp://docker:2376 TLS --> dind[Docker-in-Docker]
        dind --> mysql[(MySQL Testcontainers)]
    end
    smeeio --> smee
    jenkins -- API scan, commit status --> gh
```

| Service | Image | Role | Access |
|---------|-------|------|--------|
| `jenkins` | `petclinic-ci/jenkins` built from `infra/jenkins/` on `jenkins/jenkins:2.580.3-lts-jdk21` | Controller, runs the pipeline | <http://localhost:8085> |
| `docker` | `docker:29.10.1-dind` | Docker daemon used by builds (Testcontainers, later image builds) | internal, TLS only |
| `smee` | `petclinic-ci/smee` (`smee-client@5.0.0`) | Forwards GitHub webhooks to Jenkins | internal |

Design choices:

- **Configuration as Code**: users, security, JDK tool, credentials and the Multibranch job are defined
  in `infra/jenkins/casc/`. A fresh Jenkins is ready to build without any manual click, and the
  configuration is reviewed like code.
- **No default admin/admin**: the only account comes from `infra/.env`; anonymous users have no access
  and sign-up is disabled.
- **JDK 17 for builds**: current Jenkins LTS runs on Java 21, but the project targets Java 17, so a
  Temurin 17 JDK is installed as the `jdk17` tool used by the `Jenkinsfile`.
- **Docker-in-Docker instead of mounting the host Docker socket**: builds cannot see or touch the
  other containers on the host, and the daemon is only reachable with TLS from the CI network.
  It needs `privileged: true`, which is acceptable for a local lab and documented as a limit.
- **smee.io relay**: GitHub cannot reach `localhost`. GitHub sends real webhooks to a smee.io channel
  and the smee client forwards them to Jenkins, with their signature, which Jenkins checks with the
  webhook secret. The Jenkins UI itself is never exposed to the internet.
- **Versions pinned** for all base images; plugins are resolved by `jenkins-plugin-cli` at image build.

## First start

Prerequisites: Docker Desktop running, about 4 GB of free RAM for Jenkins and its builds.

1. **Create the secrets file** (git-ignored, never commit it):

   ```powershell
   Copy-Item infra/.env.example infra/.env
   ```

   Then edit `infra/.env`:

   | Variable | Value |
   |----------|-------|
   | `JENKINS_ADMIN_ID` / `JENKINS_ADMIN_PASSWORD` | Admin login. Use a long random password. |
   | `JENKINS_URL` | `http://localhost:8085/` |
   | `GITHUB_USER` / `GITHUB_TOKEN` | Your GitHub login and a fine-grained token (step 2) |
   | `GITHUB_WEBHOOK_SECRET` | Any long random string, also used in the GitHub webhook (step 4) |
   | `SMEE_URL` | Your smee.io channel URL (step 3) |

2. **GitHub token**: GitHub → Settings → Developer settings → Fine-grained tokens → Generate new token.
   - Repository access: *Only select repositories* → `spring-petclinic`.
   - Permissions: **Contents: Read-only**, **Commit statuses: Read and write**,
     **Pull requests: Read-only** (Metadata is added automatically).
   - Expiration: the end of the project. Paste it into `GITHUB_TOKEN`.

3. **smee channel**: open <https://smee.io/new> and copy the URL of the channel it creates into `SMEE_URL`.

4. **GitHub webhook**: repository → Settings → Webhooks → Add webhook.
   - Payload URL: the `SMEE_URL` value.
   - Content type: `application/json`.
   - Secret: the `GITHUB_WEBHOOK_SECRET` value.
   - Events: *Let me select individual events* → **Pushes** and **Pull requests**.

5. **Start the toolchain**:

   ```powershell
   docker compose -f infra/docker-compose.yml up -d --build
   ```

   Open <http://localhost:8085> and sign in. The job **spring-petclinic** already exists; Jenkins
   scans the repository and builds every branch and pull request that has a `Jenkinsfile`.

Useful commands:

```powershell
docker compose -f infra/docker-compose.yml ps
docker compose -f infra/docker-compose.yml logs -f jenkins
docker compose -f infra/docker-compose.yml logs -f smee      # shows each webhook received
docker compose -f infra/docker-compose.yml down              # stop (data kept in volumes)
```

Changing anything in `infra/jenkins/` (plugins, JCasC, job) requires a rebuild:
`docker compose -f infra/docker-compose.yml up -d --build jenkins`.

## Triggers

| Event on GitHub | What Jenkins builds |
|-----------------|---------------------|
| Push to any branch with a `Jenkinsfile` | That branch |
| Pull request opened or updated | The PR merged with its target branch (`PR-<n>`), result reported on the PR |
| Tag pushed (`vX.Y.Z`) | That tag (release build) |

A daily repository scan is kept as a safety net in case a webhook is lost.

## Pipeline

Defined in the [`Jenkinsfile`](../Jenkinsfile) (declarative, commented). Stage order is the one
required by the specification:

| # | Stage | Status | Runs on |
|---|-------|--------|---------|
| 1 | Checkout | active (J1) | all |
| 2 | Build | active (J1) | all |
| 3 | Unit tests | active (J1) | all |
| 4 | Integration tests | active (J1) | all |
| 5 | SonarQube analysis | J2 | all |
| 6 | Quality Gate (`abortPipeline: true`) | J2 | all |
| 7 | OWASP Dependency-Check | J4 | all |
| 8 | Package | J2 | all |
| 9 | Publish to Nexus | J2 | `main`, tags |
| 10 | Docker build | J2 | all |
| 11 | Trivy image scan | J4 | all |
| 12 | Push image | J2 | `main`, tags |
| 13 | Deploy to Minikube | J3 | `main`, tags |
| 14 | Smoke tests | J3 | `main`, tags |

- **Blocking**: a failing stage fails the build and every later stage is skipped.
- **Reports**: Surefire and Failsafe JUnit reports are published per stage (test trend and
  details in Jenkins) and archived with the build.
- **Hygiene**: timestamps, 45-minute timeout, no concurrent builds of the same branch, last 20 builds
  kept, workspace cleaned after each build.

## Versioning (E03)

| Item | Value | Example |
|------|-------|---------|
| Maven version | `pom.xml` | `4.0.0-SNAPSHOT` |
| Build version | `<pom version>-<build number>-<git short SHA>` | `4.0.0-SNAPSHOT-42-a1b2c3d` |
| Jenkins build name | `#<n> <build version>` | `#42 4.0.0-SNAPSHOT-42-a1b2c3d` |
| Jar manifest | `Implementation-Version`, `Build-Number`, `Git-Commit` | |
| `/actuator/info` | `build.version`, `build.number`, `git.commit.id` | |
| Docker image tag (J2) | build version, never only `latest` | `petclinic:4.0.0-SNAPSHOT-42-a1b2c3d` |

Builds are non-interactive (`./mvnw -B -ntp`), use the Maven wrapper (fixed Maven version) and pinned
dependency and plugin versions from the Spring Boot parent and `pom.xml`.

## Demonstrating a blocking failure

See [TESTING.md](TESTING.md#demonstrating-a-blocking-failure): push `demo/failing-test`, the
**Unit tests** stage fails and all later stages are skipped.

## Known limitations

- Builds run on the controller (2 executors) instead of separate agents: acceptable for a local lab.
- Docker-in-Docker runs privileged.
- The smee.io channel is a public relay: anyone with the URL can read the webhook payloads (repository
  events of a public repository). Signatures prevent forged builds; keep the URL out of the repository.
- Plugin versions are resolved at image build time, not pinned one by one.
