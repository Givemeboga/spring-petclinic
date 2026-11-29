# Nexus: artifact repository

This guide covers requirement **E07**: `distributionManagement` with `maven-releases` and
`maven-snapshots`, automatic `mvn deploy` from Jenkins, Maven credentials injected by Jenkins and
never committed, traceable `groupId:artifactId:version`. Nexus also hosts the Docker registry used
for the application image (E08).

## Services

Added to `infra/docker-compose.yml`, configured as code:

| Service | Image | Role | Access |
|---------|-------|------|--------|
| `nexus` | `sonatype/nexus3:3.98.3` | Maven repositories and Docker registry | UI <http://localhost:8081>, registry `localhost:8082` |
| `nexus-init` | `curlimages/curl:8.23.0` | One-shot configuration job (`infra/nexus/init.sh`) | |

Heap and direct memory are limited to 1 GB each (`INSTALL4J_ADD_VM_PARAMS`).

`nexus-init` is idempotent and does, in order:

1. waits until Nexus is writable;
2. replaces the random admin password generated at first start with `NEXUS_ADMIN_PASSWORD`;
3. accepts the Community Edition EULA **only if** `NEXUS_ACCEPT_EULA=true` (see below);
4. **disables anonymous access** and enables the Docker bearer token realm;
5. creates the **docker-hosted** Docker repository (connector on port 8082, write policy *allow once*);
6. creates the **ci-deployer** role and the **jenkins-deployer** user with `NEXUS_DEPLOY_PASSWORD`.

Jenkins starts only after `nexus-init` has completed successfully.

### Licence (EULA): explicit opt-in

Nexus Community Edition refuses every upload (HTTP 403) until its End User License Agreement is
accepted. Accepting a licence is a human decision, so `nexus-init` never does it on its own:

1. read the EULA: <https://links.sonatype.com/products/nxrm/ce-eula>;
2. set `NEXUS_ACCEPT_EULA=true` in your own `infra/.env` (the template ships with `false`);
3. `docker compose -f infra/docker-compose.yml up nexus-init`.

With `false`, the job logs a warning and Nexus stays read-only for publishing.

## Repositories

| Repository | Format | Content | Write policy |
|------------|--------|---------|--------------|
| `maven-snapshots` | Maven 2 | `-SNAPSHOT` versions, published from `main` | allow redeploy (Nexus default for snapshots) |
| `maven-releases` | Maven 2 | Release versions, published from Git tags `vX.Y.Z` | **allow once**: a released version can never be overwritten |
| `docker-hosted` | Docker | Application images | **allow once**: an image tag is immutable |

## Least privilege

`jenkins-deployer` has only the `ci-deployer` role:

| Privilege | maven-releases | maven-snapshots | docker-hosted |
|-----------|:-:|:-:|:-:|
| browse, read | ✓ | ✓ | ✓ |
| add, edit (publish) | ✓ | ✓ | ✓ |
| delete | | | |
| administration | | | |

It cannot delete artifacts, change the configuration or read other repositories.

## Credentials: never in Git

| Where | What |
|-------|------|
| `infra/.env` (git-ignored) | `NEXUS_ADMIN_PASSWORD`, `NEXUS_DEPLOY_PASSWORD` |
| Jenkins credential `nexus-deployer` (JCasC) | username `jenkins-deployer` + password |
| Jenkins managed file `maven-settings-nexus` (Config File Provider, JCasC) | `settings.xml` with `<server>` ids `nexus-releases` and `nexus-snapshots`, **no password in it**: the plugin injects the `nexus-deployer` credential at run time |
| `pom.xml` | Repository ids and URLs only |

In the pipeline, the settings file exists only during the `configFileProvider` step, in a temporary
file outside the workspace, and the password is masked in the console.

## Publishing in the pipeline

| Build | Maven version | Repository |
|-------|---------------|------------|
| Branch `main` | `4.0.0-SNAPSHOT` (Nexus adds a timestamp and build number) | `maven-snapshots` |
| Tag `v4.0.0` | `4.0.0` (set from the tag with `versions:set`, in the build workspace only) | `maven-releases` |
| Other branches, pull requests | | not published |

Stages:

- **Package**: `./mvnw package -DskipTests` (tests already ran), jar archived and fingerprinted in Jenkins.
- **Publish to Nexus** (`main` and tags only): `./mvnw -s $MAVEN_SETTINGS deploy -DskipTests -DskipITs -Dnexus.url=http://nexus:8081`.
  `-DskipITs` is required: `deploy` goes through the `verify` phase and Failsafe does not honour
  `-DskipTests` in this build. All tests already ran in their own stages.

Traceability: `org.springframework.samples:spring-petclinic:<version>`. The jar manifest carries
`Build-Number` and `Git-Commit`, so any artifact downloaded from Nexus can be traced back to its
Jenkins build and commit.

## Release procedure

1. Merge `develop` into `main` through a pull request.
2. Tag the merge commit and push the tag:
   ```powershell
   git tag -a v4.0.0 -m "Release 4.0.0"
   git push origin v4.0.0
   ```
3. Jenkins builds the tag and publishes `4.0.0` to `maven-releases`.
4. A second build of the same tag fails at **Publish to Nexus**: the version already exists. This is
   intended; a release is immutable. Fix forward with a new tag (`v4.0.1`).

## Verification (2026-11-29)

Run as `jenkins-deployer`, with the same `deploy` command as the pipeline, from a container on the
CI network:

| Test | Expected | Result |
|------|----------|--------|
| Deploy `4.0.0-SNAPSHOT` | Stored in `maven-snapshots` | ✅ `4.0.0-20261129.013931-1` |
| Deploy release `0.0.0-citest` | Stored in `maven-releases` | ✅ |
| Deploy the same release again | Refused | ✅ **HTTP 409 Conflict** |
| `jenkins-deployer` deletes a component | Refused | ✅ **HTTP 403** |
| Upload before the EULA is accepted | Refused | ✅ HTTP 403 |

The test components were then deleted by the admin. The first real artifacts are published by the
pipeline from `main` and from release tags.

## Useful commands

```powershell
docker compose -f infra/docker-compose.yml logs nexus-init
```

Browse artifacts: <http://localhost:8081> → sign in as `admin` (password in `infra/.env`) → Browse →
`maven-snapshots` / `maven-releases`.
