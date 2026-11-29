# Monitoring: Prometheus, Grafana and alerts

This guide covers requirement **E10**: Prometheus metrics exposed by the application, Prometheus and
Grafana on Minikube, availability / CPU / memory / HTTP latency / error rate, a dashboard exported as JSON,
custom alert rules with a tested trigger procedure, and restricted access to the admin UIs.

## Application metrics

| Setting (`application.properties`, `pom.xml`) | Effect |
|-----------------------------------------------|--------|
| `micrometer-registry-prometheus` (runtime) | Metrics in Prometheus format |
| `management.endpoints.web.exposure.include=health,info,prometheus` | `/actuator/prometheus` exposed; still no `env`, `heapdump`, … |
| `management.metrics.distribution.percentiles-histogram.http.server.requests=true` | Latency histograms, so Prometheus computes p50 / p95 / p99 |
| `management.metrics.tags.application=petclinic` | Every metric labelled `application="petclinic"` |

Main metrics used: `up` (from Prometheus), `process_uptime_seconds`, `process_cpu_usage`,
`system_cpu_usage`, `jvm_memory_used_bytes` / `jvm_memory_max_bytes`,
`http_server_requests_seconds_{count,bucket}` (by `uri`, `status`, `outcome`),
`hikaricp_connections_{active,idle,pending}`.

## Stack on Minikube (`k8s/monitoring/`, namespace `monitoring`)

| Component | Image | Exposure | Notes |
|-----------|-------|----------|-------|
| Prometheus | `prom/prometheus:v3.16.0` | **ClusterIP only** | No authentication in Prometheus: never exposed; use `port-forward`. Scrapes `petclinic.petclinic.svc:80/actuator/prometheus` every 15 s. Data in an `emptyDir`, 7 days retention. |
| Grafana | `grafana/grafana:12.4.16` | NodePort **30300**, login required | Datasource and dashboard provisioned, not editable in the UI. |

Both run as non-root with a read-only root filesystem, all capabilities dropped, `RuntimeDefault`
seccomp, no service account token, and memory/CPU limits (Prometheus 512 Mi, Grafana 384 Mi).

**Grafana version:** `13.3.2` (the latest at the time) crashes at startup with SIGSEGV (exit code 139,
before any log line) on the Minikube **containerd** runtime of this lab, even as a bare pod without any
restriction, while the same image runs under Docker Desktop. `12.4.16` (maintained 12.x line) was
verified on the cluster and is used.

Deployment (administrator, idempotent):

```powershell
bash infra/minikube/monitoring.sh
```

It creates the namespace, the `grafana-admin` Secret from `GRAFANA_ADMIN_PASSWORD` in `infra/.env`
(never committed, never printed), the dashboard ConfigMap from `monitoring/grafana-dashboard.json`, then
Prometheus and Grafana; pods restart only when their configuration changed (hash annotation).

## Access control

| Check (2026-11-29) | Result |
|--------------------|--------|
| Grafana anonymous API call | 401 |
| Grafana `admin` / `admin` | **401** (no default password) |
| Grafana `admin` / password from the Secret | 200 |
| Grafana sign-up (`POST /api/user/signup`) | 401 (sign-up disabled) |
| Prometheus reachable from outside the cluster | no (ClusterIP) |

Open Grafana: `minikube -p petclinic service grafana -n monitoring` (user `admin`, password
`GRAFANA_ADMIN_PASSWORD`). Open Prometheus:
`kubectl --context petclinic -n monitoring port-forward svc/prometheus 9090:9090`, then
<http://localhost:9090>.

## Dashboard (`monitoring/grafana-dashboard.json`)

| Panel | Query (simplified) |
|-------|-------------------|
| Availability (UP / DOWN) | `max(up{job="petclinic"})` |
| Uptime | `process_uptime_seconds` |
| Requests per second | `sum(rate(http_server_requests_seconds_count[1m]))` (actuator excluded) |
| 5xx error rate | 5xx requests / all requests over 2 min |
| p95 latency | `histogram_quantile(0.95, …bucket[5m])` |
| Alerts firing | `count(ALERTS{alertstate="firing"})` |
| Requests per second by status | by `status` |
| Response time percentiles | p50, p95, p99 |
| CPU usage | `process_cpu_usage`, `system_cpu_usage` |
| JVM memory | heap used / max, non-heap |
| Database connections | HikariCP active / idle / pending |

The JSON file is the single source: `monitoring.sh` loads it into Grafana, so the dashboard in Git and in
Grafana are always the same.

## Alert rules (`k8s/monitoring/prometheus-config.yaml`)

| Alert | Condition | For | Severity |
|-------|-----------|-----|----------|
| `PetclinicDown` | `up{job="petclinic"} == 0` | 1 min | critical |
| `PetclinicHighErrorRate` | 5xx ratio over 2 min > 5 % | 1 min | warning |
| `PetclinicSlowResponses` | p95 latency over 5 min > 1 s | 5 min | warning |

Alerts are visible in Prometheus (**Alerts** page, `/api/v1/alerts`) and on the Grafana dashboard
("Alerts firing"). No Alertmanager (notifications) in this local lab.

## Procedure to trigger the alerts (and capture proof)

### PetclinicDown

```powershell
kubectl --context petclinic -n petclinic scale deployment petclinic --replicas=0
# wait ~90 seconds: pending after the first failed scrape, firing after 1 minute
kubectl --context petclinic -n petclinic scale deployment petclinic --replicas=1
```

Capture: Prometheus Alerts page (PetclinicDown **FIRING**), Grafana dashboard (Availability **DOWN**,
Alerts firing ≥ 1), then the same after restoring (UP, resolved).

### PetclinicHighErrorRate

`/oups` deliberately throws an exception (HTTP 500). For about 3 minutes, from a machine that reaches the
application:

```bash
end=$(( $(date +%s) + 170 )); while [ $(date +%s) -lt $end ]; do
  curl -s -o /dev/null http://<app>/oups; curl -s -o /dev/null "http://<app>/owners?lastName=Davis"; sleep 1
done
```

Capture: Prometheus Alerts page (PetclinicHighErrorRate **FIRING**), dashboard "5xx error rate" in red.

## Verification (2026-11-29)

| Test | Result |
|------|--------|
| `/actuator/prometheus` on the cluster | ✅ 200, metrics with `application="petclinic"` |
| Prometheus targets `petclinic` and `prometheus` | ✅ `up = 1` |
| Alert rules loaded | ✅ 3 rules, health `ok` |
| Grafana datasource health | ✅ OK; dashboard "Spring PetClinic" provisioned |
| 330 requests in 170 s, half to `/oups` | ✅ **PetclinicHighErrorRate FIRING**, 5xx ratio 45 % |
| Deployment scaled to 0 | ✅ `up = 0`, **PetclinicDown FIRING** (active 18 s after scaling, firing after 1 min) |
| Deployment back to 1 replica | ✅ rollout complete |
| After recovery | ✅ both alerts **resolved** automatically, smoke tests pass |

## Limitations

- No Alertmanager: alerts are shown, not sent (mail, chat). Adding it is a configuration change only.
- Prometheus data is kept in an `emptyDir`: lost if the Prometheus pod is recreated (local lab).
- The application is scraped through its Service: with several replicas, metrics would be per request
  target; a pod-level scrape (Kubernetes service discovery) would then be preferable.
