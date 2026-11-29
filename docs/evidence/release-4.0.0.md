# Release 4.0.0: first delivery through the full pipeline (J1 + J2)

| | |
|---|---|
| Date | 2026-11-29 |
| Release PR | #9 `develop` → `main`, merge commit `8a2b3de` |
| Tag | `v4.0.0` (annotated) on `8a2b3de` |
| Content | J1 (CI, tests) and J2 (SonarQube, Nexus, Docker): PRs #1 to #8 |

Screenshots to capture: Jenkins stage views of `main` #2, `v4.0.0` #1 (green) and `v4.0.0` #2 (red at
Publish to Nexus); Nexus Browse of `maven-releases`, `maven-snapshots` and `docker-hosted`.

## Builds

| Jenkins build | Trigger | Result | What it proves |
|---------------|---------|--------|----------------|
| `PR-9` #2 `4.0.0-SNAPSHOT-2-3c39d3d` | release PR | ✅ SUCCESS | 95 unit + 7 integration tests, Quality Gate OK, image built; nothing published from a PR |
| `main` #2 `4.0.0-SNAPSHOT-2-8a2b3de` | merge into `main` | ✅ SUCCESS | **Publish to Nexus** (snapshot) and **Push image** run for the first time |
| `v4.0.0` #1 `4.0.0` | tag push (webhook) | ✅ SUCCESS | Version `4.0.0` set from the tag, release jar published, image `:4.0.0` pushed |
| `v4.0.0` #2 `4.0.0` | rebuild of the same tag | ❌ FAILURE (expected) | **Publish to Nexus refused with HTTP 409**: a release cannot be overwritten; Docker build and push skipped |

`PR-9` #1 and `main` #1 did not count:
- `PR-9` #1 was interrupted by a Docker Desktop restart.
- `main` #1 failed because of a file-permission problem in the Jenkins Maven cache, left by a manual test run as root. It was fixed (files given back to the `jenkins` user) and `main` was rebuilt as #2.

## Artifacts in Nexus

| Repository | Artifact |
|------------|----------|
| `maven-releases` | `org.springframework.samples:spring-petclinic:4.0.0` (jar + pom) |
| `maven-snapshots` | `org.springframework.samples:spring-petclinic:4.0.0-20261129.022209-1` |
| `docker-hosted` | `spring-petclinic:4.0.0`, digest `sha256:c7fa1ad233e61b5259af47cc6691d51f63270ee3bed070bded0b908751b20516` |
| `docker-hosted` | `spring-petclinic:4.0.0-SNAPSHOT-2-8a2b3de`, digest `sha256:17b0543d618f33e28cc4dabea597f505871ba644f87b4e2989ab0e7fa5c73c31` |

## Secrets

The `jenkins-deployer` password appears **0 times** in the console logs of `main` #2 and `v4.0.0` #1
(checked by searching the logs for the actual value). Maven gets it from the managed settings file and
Docker from a temporary config directory deleted after the push.

## Traceability chain for the release

`v4.0.0` (Git tag) → commit `8a2b3de` → Jenkins build `v4.0.0` #1 → jar `4.0.0` in `maven-releases`
(manifest: `Build-Number`, `Git-Commit`) → image `spring-petclinic:4.0.0` (OCI labels `version=4.0.0`,
`revision=8a2b3de`) → `/actuator/info` of the running application.

## Follow-ups noted

- `mvn deploy` also runs the `install` phase into the Jenkins Maven cache; it is not needed in CI and
  could be skipped (`-Dmaven.install.skip=true`).
- Maven 3.9 warns that the server credentials have no `<repositoryOrigins>`; binding them to
  `http://nexus:8081` would restrict where the credentials can be sent.
