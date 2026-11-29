# Kubernetes: deployment on Minikube

This guide covers requirement **E09**: application and database deployed on Minikube, externalized
configuration, Secret template, probes, resources, persistent storage, smoke tests and a documented,
demonstrable rollback.

## Cluster

| Item | Value |
|------|-------|
| Minikube profile | `petclinic` (Docker driver, containerd runtime, Kubernetes v1.37.0, 4 CPU / 6 GB max) |
| Node address | `172.28.1.10` on the `petclinic-ci` Docker network (reserved, outside the toolchain range `172.28.0.0/24`) |
| API server for Jenkins | `https://petclinic:8443` (extra certificate name `--apiserver-names=petclinic`) |
| Image registry | `host.docker.internal:8082` (Nexus `docker-hosted`), declared insecure (plain HTTP, local only) |
| Namespace | `petclinic` (Pod Security Admission `restricted` in warn/audit mode) |

Setup, once, from the repository root (idempotent, safe to rerun):

```powershell
bash infra/minikube/setup.sh
```

It starts the profile if needed, creates the namespace and the `jenkins-deployer` service account, and
writes a kubeconfig **for that service account only** to the `petclinic-ci_k8s-secrets` Docker volume,
mounted read-only in Jenkins at `/run/secrets/k8s/kubeconfig`. Your own kubectl context is not changed
(`--keep-context`).

## Manifests (`k8s/`)

| File | Kind | Highlights |
|------|------|------------|
| `namespace.yaml` | Namespace | Pod Security `restricted` warnings |
| `ci/jenkins-deployer.yaml` | ServiceAccount, Role, RoleBinding, token Secret | Least privilege for Jenkins (below) |
| `secret.example.yaml` | Secret (**template**) | Placeholders only; the real Secret is created at deploy time |
| `mysql/pvc.yaml` | PersistentVolumeClaim | 1 Gi, `ReadWriteOnce`, default StorageClass |
| `mysql/deployment.yaml` | Deployment | `Recreate` strategy (one RWO volume), uid 999, readiness `mysqladmin ping`, liveness TCP, requests 250m/512Mi, limits 1 CPU/1 Gi |
| `mysql/service.yaml` | Service `ClusterIP` | Database reachable only inside the cluster |
| `app/configmap.yaml` | ConfigMap | Profile `mysql`, JDBC URL, probe groups, graceful shutdown |
| `app/deployment.yaml` | Deployment | `wait-for-mysql` init container, probes, resources, non-root, read-only root filesystem, rolling update with zero unavailable pods, 10 revisions kept |
| `app/service.yaml` | Service `NodePort` 30080 | Smoke tests and access from the host |

### Application Deployment

| Setting | Value | Why |
|---------|-------|-----|
| Image | `__IMAGE__` replaced by `scripts/deploy.sh` with the exact version just pushed | Never `latest`: every revision points to an identifiable image |
| Change cause | `Jenkins <job> #<build> - <version>` | Shown by `kubectl rollout history`, used to choose a rollback target |
| `startupProbe` | `/actuator/health/liveness`, up to 3 min | Slow first start (JVM + schema) without liveness killing the pod |
| `livenessProbe` | `/actuator/health/liveness` | Restart a stuck JVM; never depends on the database |
| `readinessProbe` | `/actuator/health/readiness` (includes `db`) | No traffic while the database is unreachable |
| Resources | requests 250m / 512 Mi, limits 1 CPU / 768 Mi | JVM heap = 75 % of the limit (image `MaxRAMPercentage`) |
| Rolling update | `maxSurge: 1`, `maxUnavailable: 0` | The new pod must be ready before the old one stops |
| Security | uid 10001, `runAsNonRoot`, `readOnlyRootFilesystem`, all capabilities dropped, no privilege escalation, `RuntimeDefault` seccomp, no service account token | Restricted pod security profile |
| Pull secret | `nexus-registry` | Read-only Nexus account `k8s-puller` |

## Configuration and secrets

| What | Where |
|------|-------|
| Non-secret settings | ConfigMap `petclinic-config` (in Git) |
| Database credentials | Secret `petclinic-db`, created by `scripts/deploy.sh` from the Jenkins credentials `petclinic-db` and `petclinic-db-root` |
| Registry credentials | Secret `nexus-registry` (type `dockerconfigjson`), created from the Jenkins credential `nexus-puller` |
| Template in Git | `k8s/secret.example.yaml`, placeholders only |

`deploy.sh` writes secret values to temporary files (mode 600, deleted on exit) and pipes them to
`kubectl apply`: they never appear on a command line or in the build log.

## Least privilege for Jenkins

`jenkins-deployer` (namespace `petclinic` only):

| Resources | Verbs |
|-----------|-------|
| deployments | get, list, watch, create, update, patch |
| replicasets | get, list, watch |
| services, configmaps, secrets, persistentvolumeclaims | get, list, watch, create, update, patch |
| pods, pods/log, events | get, list, watch |

No cluster-wide rights, no other namespaces, no delete, no `exec`, no RBAC changes. The namespace and
the service account are created by an administrator (`setup.sh`), not by the pipeline.

## Pipeline

| Stage | Runs on | What happens |
|-------|---------|--------------|
| Deploy to Minikube | `main`, tags | `scripts/deploy.sh`: Secrets, MySQL (wait for rollout), ConfigMap, Service, application with the new image, wait for the rollout (5 min). A failed rollout prints diagnostics, **rolls back** and fails the build. |
| Smoke tests | `main`, tags | `scripts/smoke-test.sh http://petclinic:30080 <git sha>`. On failure, **rollback** to the previous version. |

## Smoke tests (`scripts/smoke-test.sh`)

| # | Check | Pass criterion |
|---|-------|----------------|
| 1 | `/actuator/health` | `UP` (waits up to 2 min) |
| 2 | `/actuator/health/readiness` | `UP` (database reachable) |
| 3 | Owner search `/owners?lastName=Davis` | contains the seeded owners Betty Davis and Harold Davis |
| 4 | Veterinarians `/vets.html` | contains the seeded veterinarian James Carter |
| 5 | `/actuator/info` | git commit = the commit just built |

Any failure → exit code 1 → the stage fails.

## Rollback (`scripts/rollback.sh`)

```powershell
bash scripts/rollback.sh        # previous revision
bash scripts/rollback.sh 3      # a given revision (see rollout history)
```

Kubernetes keeps the last 10 ReplicaSets. A rollback restores the previous pod template (image tag and
configuration) with a rolling update, so the application stays available. The database is not touched.

Automatic rollbacks: a failed rollout (`deploy.sh`) and failed smoke tests (Jenkins stage) both restore
the previous version. Rolling forward again = redeploy the wanted tag, or `rollback.sh <revision>`.

## Evidence commands

```powershell
kubectl --context petclinic -n petclinic get all,pvc,configmap,secret
kubectl --context petclinic -n petclinic describe deployment petclinic
kubectl --context petclinic -n petclinic logs deployment/petclinic --tail=50
kubectl --context petclinic -n petclinic rollout history deployment/petclinic
kubectl --context petclinic -n petclinic get events --sort-by=.lastTimestamp
minikube -p petclinic service petclinic -n petclinic --url
```

## Verification (2026-11-29)

All commands below ran **inside the Jenkins container**, with the `jenkins-deployer` kubeconfig and the
same scripts and credentials as the pipeline.

### Access and least privilege

| `kubectl auth can-i …` (namespace `petclinic`) | Result |
|-----------------------------------------------|--------|
| create / patch deployments, create secrets, get pods/log | ✅ yes |
| delete deployments, delete persistentvolumeclaims | ✅ no |
| create pods/exec, create roles, create namespaces, list nodes | ✅ no |
| get pods in `kube-system` | ✅ no |

### Deployment, smoke tests, rollback

| Test | Result |
|------|--------|
| `deploy.sh` with release `4.0.0` | ✅ MySQL rolled out, PVC `mysql-data` **Bound**, app pulled from Nexus with the `k8s-puller` pull secret, rollout complete |
| `smoke-test.sh http://petclinic:30080 8a2b3de` | ✅ 5/5 PASS, exit 0 |
| Same with a wrong expected commit | ✅ check 5 FAIL, **exit 1** |
| Owner "Rollback Witness" created through the app on 4.0.0 | ✅ HTTP 302 (saved) |
| `deploy.sh` with a second version (`4.0.0-SNAPSHOT-2-8a2b3de`) | ✅ revision 2 |
| `rollback.sh` | ✅ back to **4.0.0** (revision 3), rolling update |
| Data after upgrade + rollback | ✅ "Rollback Witness" still present (MySQL pod and volume untouched) |
| `deploy.sh` with a non-existent image (`9.9.9-does-not-exist`, `ROLLOUT_TIMEOUT=60s`) | ✅ `ErrImagePull`, diagnostics printed, **automatic rollback to 4.0.0**, exit 1 |
| Availability during the failed rollout | ✅ HTTP 200 the whole time (`maxUnavailable: 0`: the old pod keeps serving) |
| Cold start of the cluster (`minikube stop` + `setup.sh`), e.g. after a PC restart | ✅ the `wait-for-mysql` init container waits for MySQL, the application starts without crash-looping, smoke tests pass. Without it, the application crash-looped 3 times until MySQL was up (observed after a Docker Desktop restart). |

`kubectl rollout undo` warns that it does not update the `last-applied-configuration` annotation. This
is harmless here: every deployment re-applies the complete manifest with `kubectl apply`.

The **Deploy to Minikube** and **Smoke tests** stages of the Jenkinsfile run the same scripts on `main`
and tags; their first run is the next release.

## Known limitations

- Single node, single replica of each component: no high availability (a local lab).
- MySQL as a Deployment with one RWO volume (simple and sufficient here); a StatefulSet would be the
  choice for replication.
- The registry is plain HTTP on the local machine (insecure registry), still with authentication.
