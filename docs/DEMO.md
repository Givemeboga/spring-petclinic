# Defense demo script (15 minutes)

| Part | Time | Speaker | Shows |
|------|------|---------|-------|
| 1. Presentation | 3 min | TODO | context, architecture, Git strategy |
| 2. CI & tests, blocking failure | 4 min | TODO | pipeline, tests, red build stopping everything |
| 3. Quality & delivery | 3 min | TODO | Quality Gate, Nexus artifact, Docker image, scan results |
| 4. Deployment | 3 min | TODO | pods/services, working app, smoke tests, rollback |
| 5. Monitoring & conclusion | 2 min | TODO | Grafana dashboard, triggered alert, conclusion |

Rule for the whole demo: **never wait live** for something that takes more than ~20 seconds. Long
builds were run before the defense; we show their results and start only short actions live.

## Before the defense (T − 30 min)

1. Close other applications (the stack needs ~12 GB of RAM). Start Docker Desktop.
2. `docker compose -f infra/docker-compose.yml up -d`, then `bash infra/minikube/setup.sh` and
   `bash infra/minikube/monitoring.sh`.
3. Check: Jenkins, SonarQube, Nexus open; `minikube -p petclinic kubectl -- --context petclinic get pods -A`
   all `Running`; smoke tests pass (RUNBOOK §3.1).
4. In Jenkins, have recent builds ready:
   - a **green** build of `main` or the last tag (all 14 stages),
   - a **red** build of `demo/failing-test` (re-run it with *Build Now* about 10 minutes before: it fails
     in about a minute at the Unit tests stage).
5. Open the tabs in this order: GitHub repo (branches, PR list) · Jenkins stage view (green) · Jenkins
   `demo/failing-test` · SonarQube project · Nexus `maven-releases` and `docker-hosted` · Jenkins
   Dependency-Check report · application (`minikube -p petclinic service petclinic -n petclinic --url`) ·
   Grafana dashboard · Prometheus alerts (`kubectl -n monitoring port-forward svc/prometheus 9090:9090`).
6. Open a terminal at the repository root with `$env:KUBECTL = "minikube -p petclinic kubectl -- --context petclinic"`.
7. Open the backup folder (screenshots and video) in case anything fails.

## 1. Presentation (3 min)

- The problem: an application with no CI, no quality control, no repeatable deployment.
- Architecture diagram (README): GitHub → webhook → Jenkins → SonarQube / Nexus / Docker → Minikube →
  Prometheus / Grafana.
- Git strategy: `main` / `develop` / `feature/*`, PR + review mandatory (show the ruleset and the PR list),
  conventional commits, tag `baseline-upstream` vs our work.

## 2. CI & tests, including a blocking failure (4 min)

1. Jenkinsfile: scroll the 14 stages, point at `when { anyOf { branch 'main'; buildingTag() } }` and at
   the comments.
2. Green build stage view: version `X.Y.Z-<build>-<sha>`, duration per stage.
3. Test reports: Unit tests (95, 100 % pass), Integration tests (7, Testcontainers MySQL), separate reports.
   Open one of our test classes (`OwnerControllerUnitTest`) for 15 seconds.
4. **Blocking failure:** `demo/failing-test` build: Unit tests red, every later stage skipped (grey). Open
   the failed test: expected vs actual message. Message: *nothing is analysed, packaged, published or
   deployed from a red build.*
5. Optional live (15 s): `git diff develop demo/failing-test` shows the one-line change.

## 3. Quality & delivery (3 min)

1. SonarQube: Quality Gate **Passed**, coverage 95.8 %, security rating A; the gate conditions. Mention the
   before/after record (gate ERROR → OK, mass assignment fixed).
2. Nexus: `maven-releases` → `spring-petclinic` `4.1.0` (GAV traceable, redeploy refused); `docker-hosted`
   → image tags (version + sha, never only `latest`).
3. Security scans: Dependency-Check HTML report (CVSS ≥ 7 blocks; the one reviewed exception with owner and
   expiry), Trivy table in the log (0 HIGH/CRITICAL). One sentence on residual risk (4 MEDIUM, fixed in
   the next base image).

## 4. Deployment (3 min)

**Start the alert now**, so it fires during part 5. The error-rate alert keeps the application
running (scaling to 0 for `PetclinicDown` would stop it during this part). In a second terminal, with
`$URL` = the application URL:

```powershell
1..300 | ForEach-Object { curl.exe -s -o NUL "$URL/oups"; curl.exe -s -o NUL "$URL/"; Start-Sleep -Milliseconds 500 }
```

(`/oups` is the upstream demo error page and returns 500: about half of the requests fail, above the 5 %
threshold; the alert is pending at once and firing after 1 minute.)

Then:

1. `minikube -p petclinic kubectl -- --context petclinic -n petclinic get all,pvc` → app + MySQL, PVC
   Bound, NodePort service.
2. `... rollout history deployment/petclinic` → each revision = a Jenkins build and version.
3. Browser: the application (find owner "Davis", vets page), `/actuator/info` → deployed commit.
4. Smoke tests: the Smoke tests stage log of the green build (5 PASS), or live (10 s):
   `docker run --rm --network petclinic-ci -v "${PWD}/scripts:/s:ro" curlimages/curl:8.23.0 sh /s/smoke-test.sh http://petclinic:30080 <sha>`
5. Rollback: explain the two automatic rollbacks (failed rollout, failed smoke tests) and show the tested
   result in `docs/KUBERNETES.md` (bad image → automatic rollback, HTTP 200 the whole time). Database
   backup/restore tested: `docs/RUNBOOK.md` §4.3.

## 5. Monitoring & conclusion (2 min)

1. Grafana "Spring PetClinic": availability, request rate, the **5xx error rate rising** from part 4,
   latency percentiles, CPU, JVM memory.
2. Prometheus → Alerts: **PetclinicHighErrorRate** pending → firing. (If not yet firing: show the
   recorded screenshot.)
3. Conclusion (30 s): every requirement E01–E12 has a proof (`docs/EVIDENCE.md`); limits and next steps
   (Helm/GitOps, Alertmanager, separate agents).

## Backup plan

If a tool or the machine fails, switch to the recorded material without apologizing at length.

### Screenshots and logs to capture (timestamped, in `docs/evidence/screenshots/`)

| # | File name | What |
|---|-----------|------|
| 1 | `01-github-branches-<date>.png` | branches and network graph |
| 2 | `02-github-ruleset-<date>.png` | protection rules main / develop |
| 3 | `03-jenkins-green-stage-view-<date>.png` | 14 green stages on a tag build |
| 4 | `04-jenkins-junit-<date>.png` | unit and integration test reports |
| 5 | `05-jenkins-blocking-failure-<date>.png` | `demo/failing-test` red + skipped stages |
| 6 | `06-sonar-gate-passed-<date>.png` | Quality Gate passed, coverage |
| 7 | `07-nexus-releases-<date>.png` | `maven-releases` with versions |
| 8 | `08-nexus-docker-tags-<date>.png` | image tags |
| 9 | `09-dependency-check-<date>.png` | HTML report summary |
| 10 | `10-trivy-log-<date>.png` | Trivy table, 0 HIGH/CRITICAL |
| 11 | `11-kubectl-get-all-<date>.png` | pods, services, PVC |
| 12 | `12-app-owners-<date>.png` | application, owner search |
| 13 | `13-smoke-tests-<date>.png` | smoke tests 5 PASS |
| 14 | `14-rollback-<date>.png` | rollout history + rollback output |
| 15 | `15-grafana-dashboard-<date>.png` | dashboard with traffic and errors |
| 16 | `16-alert-firing-<date>.png` | Prometheus alert firing |
| 17 | `17-restore-test-<date>.png` | backup / restore output |

Logs to export (Jenkins → build → *Console Output* → save as text): the green tag build and the
`demo/failing-test` build.

### Proof video (3–4 minutes, no sound needed)

Record once, the day before, at 1080p: push a small commit to a PR branch → build starts automatically →
stages turn green → merge/tag build deploys → smoke tests pass → app in the browser → Grafana. Cut the
waiting parts (speed up ×8). Keep it on the laptop **and** on a USB key.
