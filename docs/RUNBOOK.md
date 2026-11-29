# Runbook: operating spring-petclinic

This runbook covers requirement **E12** on the operations side: how to start and stop the environment,
diagnose a problem, back up and restore the database, roll back the application, and the known
limitations. Detailed guides per tool are linked; this page is the one to open when something is wrong.

All commands run from the repository root, in PowerShell or Git Bash. `kubectl` below means the admin
context of the cluster:

```powershell
minikube -p petclinic kubectl -- --context petclinic <arguments>
```

(or `kubectl --context petclinic <arguments>` if a standalone `kubectl` is installed). The CI account
`jenkins-deployer` cannot `exec` into pods or delete anything: backups and restores are admin tasks.

## 1. Environment at a glance

| Component | Where | URL / access |
|-----------|-------|--------------|
| Jenkins | `infra/docker-compose.yml` (project `petclinic-ci`) | http://localhost:8085 |
| SonarQube | same | http://localhost:9000 |
| Nexus (Maven + Docker registry) | same | http://localhost:8081, registry `localhost:8082` |
| smee relay (GitHub webhooks) | same | no UI |
| Minikube cluster | profile `petclinic`, node `172.28.1.10` | `minikube -p petclinic status` |
| Application | namespace `petclinic`, NodePort 30080 | `minikube -p petclinic service petclinic -n petclinic --url` |
| MySQL | namespace `petclinic`, ClusterIP only, PVC `mysql-data` | through `kubectl exec` (below) |
| Prometheus | namespace `monitoring`, ClusterIP only | `kubectl -n monitoring port-forward svc/prometheus 9090:9090` |
| Grafana | namespace `monitoring`, NodePort 30300 | `minikube -p petclinic service grafana -n monitoring --url` |

Credentials: `infra/.env` (local, git-ignored, template `infra/.env.example`) and Jenkins credentials.
Never paste them in a ticket, a log or a commit.

## 2. Start and stop

| Action | Command |
|--------|---------|
| Start the toolchain | `docker compose -f infra/docker-compose.yml up -d` |
| Start / repair the cluster (idempotent) | `bash infra/minikube/setup.sh` |
| Deploy monitoring (idempotent) | `bash infra/minikube/monitoring.sh` |
| Stop the cluster (data kept) | `minikube -p petclinic stop` |
| Stop the toolchain (data kept) | `docker compose -f infra/docker-compose.yml stop` |

After a PC or Docker Desktop restart: start Docker Desktop, then the toolchain, then `setup.sh`. The
application waits for MySQL (`wait-for-mysql` init container), so no manual ordering is needed in the
cluster.

## 3. Diagnostics

Start from the symptom, run the checks in order, stop at the first one that explains it.

### 3.1 The application does not answer

```powershell
minikube -p petclinic status
kubectl -n petclinic get pods -o wide
kubectl -n petclinic get events --sort-by=.lastTimestamp
kubectl -n petclinic describe deployment petclinic
kubectl -n petclinic logs deployment/petclinic --tail=100
kubectl -n petclinic logs deployment/petclinic --previous --tail=100   # after a restart
```

| What you see | Likely cause | Action |
|--------------|--------------|--------|
| `minikube status`: Stopped | cluster stopped (PC restart) | `bash infra/minikube/setup.sh` |
| Pod `Init:0/1` for minutes | MySQL not ready | check MySQL (3.2) |
| `ErrImagePull` / `ImagePullBackOff` | Nexus down, wrong tag, pull secret | `docker compose -f infra/docker-compose.yml ps nexus`; check the tag exists in Nexus `docker-hosted` |
| `CrashLoopBackOff` | application error at start | read `logs --previous`; roll back (section 5) |
| `OOMKilled` in `describe pod` | memory limit (768 Mi) reached | roll back; raise the limit in `k8s/app/deployment.yaml` through a PR |
| Pod `Running` but `0/1` ready | readiness fails (database) | `curl http://<url>/actuator/health/readiness`; check MySQL |
| Pods fine, browser cannot connect | port forwarding of Docker Desktop | `minikube -p petclinic service petclinic -n petclinic --url` gives a working URL |

Quick health checks (replace the URL with the one given by `minikube service`):

```powershell
curl.exe -s http://127.0.0.1:PORT/actuator/health
curl.exe -s http://127.0.0.1:PORT/actuator/health/readiness
curl.exe -s http://127.0.0.1:PORT/actuator/info      # deployed version and git commit
```

The same five checks as the pipeline, from the CI network (`<sha>` = deployed commit, from
`/actuator/info`):

```powershell
docker run --rm --network petclinic-ci -v "${PWD}/scripts:/s:ro" curlimages/curl:8.23.0 sh /s/smoke-test.sh http://petclinic:30080 <sha>
```

### 3.2 The database

```powershell
kubectl -n petclinic get pods,pvc -l app.kubernetes.io/name=mysql
kubectl -n petclinic logs deployment/mysql --tail=100
kubectl -n petclinic exec deploy/mysql -c mysql -- sh -c 'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" mysql -u root -N petclinic -e "select count(*) from owners"'
```

| What you see | Likely cause | Action |
|--------------|--------------|--------|
| PVC `Pending` | no default StorageClass | `minikube -p petclinic addons enable storage-provisioner default-storageclass` |
| Pod restarting, `InnoDB` errors in the logs | corrupted data files | restore the last backup (section 4) |
| Query works but data is wrong or missing | human error, bad change | restore the last backup (section 4) |

The root password is read **inside the pod** from its environment (`$MYSQL_ROOT_PASSWORD`, single
quotes): it is never typed or shown.

### 3.3 A pipeline fails

Open the build in Jenkins, the failed stage is red; its log ends with the reason.

| Stage | Typical reason | Where to look |
|-------|----------------|---------------|
| Unit / Integration tests | a test fails (expected: the build must stop) | test report in Jenkins, [TESTING.md](TESTING.md) |
| Integration tests, Docker build | Docker-in-Docker not running | `docker compose -f infra/docker-compose.yml ps docker` |
| Quality Gate | coverage, duplication, new issues | SonarQube project page, [SONARQUBE.md](SONARQUBE.md) |
| Quality Gate times out | SonarQube webhook not received | SonarQube → Administration → Webhooks, deliveries |
| OWASP Dependency-Check | vulnerability CVSS ≥ 7 (expected) or NVD key | HTML report in Jenkins, [SECURITY.md](SECURITY.md) |
| Trivy image scan | HIGH/CRITICAL in the image (expected) | `trivy-report.json` artifact, [SECURITY.md](SECURITY.md) |
| Publish to Nexus | version already released (409: releases are immutable) | bump the version, [NEXUS.md](NEXUS.md) |
| Deploy to Minikube | cluster stopped, image pull, rollout timeout (automatic rollback) | build log diagnostics, section 3.1 |
| Smoke tests | a check failed (automatic rollback) | build log, which check failed |
| No build after a push | smee relay or webhook | `docker compose -f infra/docker-compose.yml logs --tail=50 smee`, GitHub → Settings → Webhooks → Recent deliveries |

### 3.4 Monitoring

| Question | Where |
|----------|-------|
| Is the application up, how many errors, how slow? | Grafana dashboard "Spring PetClinic" |
| Which alerts are firing? | Prometheus → Alerts (`PetclinicDown`, `PetclinicHighErrorRate`, `PetclinicSlowResponses`) |
| Is Prometheus scraping the app? | Prometheus → Status → Targets, job `petclinic` must be `UP` |

Details and the alert trigger procedure: [MONITORING.md](MONITORING.md).

### 3.5 The toolchain itself

```powershell
docker compose -f infra/docker-compose.yml ps
docker compose -f infra/docker-compose.yml logs --tail=100 jenkins
docker stats --no-stream
```

| What you see | Likely cause | Action |
|--------------|--------------|--------|
| SonarQube exits at start, `max_map_count` | WSL setting lost | [SONARQUBE.md](SONARQUBE.md), prerequisite |
| Containers restart, Docker Desktop restarts | not enough memory for WSL | `%UserProfile%\.wslconfig` (`memory=16GB`), `wsl --shutdown`, restart Docker Desktop |
| `localhost:8085` unreachable but the container runs | Docker Desktop port forwarding after a WSL restart | `docker restart petclinic-ci-jenkins-1` (same for sonarqube, nexus) |
| `*-init` container exited with an error | wrong value in `infra/.env` | `docker compose -f infra/docker-compose.yml logs sonarqube-init nexus-init` |

## 4. MySQL backup and restore

Scripts: `scripts/backup-db.sh` and `scripts/restore-db.sh`. Backups go to `backups/`, which is
**git-ignored**: a dump contains personal data (owner names, addresses, phone numbers) and is never
committed. Copy important backups to a safe place outside the repository.

### 4.1 Back up

```powershell
$env:KUBECTL = "minikube -p petclinic kubectl -- --context petclinic"
bash scripts/backup-db.sh
```

- Writes `backups/petclinic-<UTC timestamp>.sql.gz`.
- `mysqldump --single-transaction`: consistent snapshot of the InnoDB tables **without stopping or
  locking** the application.
- `--set-gtid-purged=OFF`: the dump does not carry the GTID state of the server, so it can be restored
  into the same server or a new one.
- The dump is checked for the `-- Dump completed` marker; an incomplete dump is deleted and the script
  fails.

When: before every release, before any manual change in the database, and on a schedule if the data
matters (for example a Windows scheduled task running the command above daily).

### 4.2 Restore

```powershell
$env:KUBECTL = "minikube -p petclinic kubectl -- --context petclinic"
bash scripts/restore-db.sh backups/petclinic-20261129T205500Z.sql.gz --yes
```

1. Refuses to run without `--yes` (the current data is **replaced**) and checks the file (gzip
   integrity, completion marker).
2. Scales the application to 0 replicas: no writes during the restore.
3. Loads the dump with `mysql` inside the MySQL pod.
4. Scales the application back to its previous number of replicas and waits for the rollout, **also if
   the restore fails** (shell trap), so the application never stays stopped.

Then verify: smoke tests (section 3.1) and row counts (section 3.2).

Downtime: about 25 seconds on the lab (application stopped while the dump loads).

### 4.3 Restore test (2026-11-29)

Run on the Minikube cluster with the commands above.

| Step | Result |
|------|--------|
| State before | 11 owners, 13 pets, 4 visits |
| `backup-db.sh` | ✅ 2,154-byte dump in **1.8 s**, completion marker present, no GTID statement |
| Simulated data loss: `delete from visits; delete from pets; delete from owners` | 0 owners |
| `restore-db.sh` without `--yes` | ✅ refused, exit 2, nothing changed |
| `restore-db.sh … --yes` | ✅ application stopped, dump loaded, application ready again, **23.5 s** in total |
| State after | ✅ 11 owners, 13 pets, 4 visits: identical to the state before |
| Smoke tests after the restore | ✅ 5/5 PASS (health, readiness, owners, vets, deployed commit) |

The first test, with an earlier version of the script, found a real problem: the dump contained
`SET @@GLOBAL.GTID_PURGED=…` and the restore into the same server failed with `ERROR 3546 … must not
overlap with @@GLOBAL.GTID_EXECUTED`. The failure happened before any table was touched, and the trap
started the application again. Fix: `--set-gtid-purged=OFF` in `backup-db.sh`. An older dump that
contains that line can still be restored after removing it:

```powershell
bash -c "gzip -dc old.sql.gz | sed '/GTID_PURGED/d' | gzip -9 > old-nogtid.sql.gz"
```

### 4.4 Losing the whole volume

If the PVC `mysql-data` is deleted, the next deployment creates an empty one and MySQL initializes a
new empty database (the application then recreates the schema and the demo data). Restore the last
backup with `restore-db.sh` to get the real data back. Recovery point = time of the last backup.

## 5. Rolling back the application

The pipeline already rolls back on its own when a rollout fails (`deploy.sh`) or when the smoke tests
fail (Smoke tests stage). Manual rollback:

```powershell
$env:KUBECTL = "minikube -p petclinic kubectl -- --context petclinic"
kubectl -n petclinic rollout history deployment/petclinic     # change cause = Jenkins job, build, version
bash scripts/rollback.sh        # previous revision
bash scripts/rollback.sh 3      # a given revision
```

- Restores the previous image and configuration with a rolling update: no downtime (`maxUnavailable: 0`).
- The database is **not** rolled back. If the faulty version changed data, restore a backup taken before
  the release (section 4).
- Rolling forward again: redeploy the wanted tag through Jenkins, or `rollback.sh <revision>`.

Details and test results: [KUBERNETES.md](KUBERNETES.md).

## 6. Release checklist

1. `develop` green in Jenkins (all stages).
2. Backup of the database (section 4.1).
3. Release PR `develop` → `main`, reviewed and merged; tag `vX.Y.Z` on `main`
   ([NEXUS.md](NEXUS.md), release procedure).
4. The tag build publishes the jar and the image, deploys, runs the smoke tests.
5. Check the Grafana dashboard for errors and latency for a few minutes.
6. Problem → rollback (section 5), and restore if data was changed (section 4.2).

## 7. Known limitations

| Area | Limitation | Why acceptable here / next step |
|------|------------|---------------------------------|
| Availability | One node, one replica of the application and of MySQL | Local lab; production would use several replicas and nodes |
| Database | MySQL as a Deployment with one `ReadWriteOnce` volume | A StatefulSet with replication for production |
| Backups | Manual or scheduled on the PC, stored locally, not encrypted | Copy to remote, encrypted storage; managed database snapshots in a cloud |
| Restore | ~25 s downtime (application stopped during the restore) | Acceptable for a demo database of a few KB |
| CI | Builds on the Jenkins controller, Docker-in-Docker privileged | Separate agents in a shared Jenkins |
| Webhooks | Public smee.io relay (payloads readable with the URL, signatures verified) | A public Jenkins endpoint or GitHub App |
| Registry | Plain HTTP on the local machine (authentication still required) | TLS on the registry |
| Monitoring | No Alertmanager (alerts shown, not sent), Prometheus data in `emptyDir` | Add Alertmanager and a persistent volume |
| Images | 4 MEDIUM CVEs in the Alpine base image (fixed versions exist) | Bump the base image, see [SECURITY.md](SECURITY.md) |
| Resources | The full stack needs ~12 GB of RAM in WSL; low host memory can crash Maven test forks | Close other applications; `.wslconfig` limits |
