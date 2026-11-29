#!/usr/bin/env bash
# Deploy (or update) the monitoring stack on the petclinic Minikube profile (requirement E10).
# Idempotent. Run from the repository root by an administrator, after infra/minikube/setup.sh:
#
#   bash infra/minikube/monitoring.sh
#
#   - namespace "monitoring"
#   - Secret grafana-admin from GRAFANA_ADMIN_PASSWORD in infra/.env (never committed, never printed)
#   - Prometheus (config + alert rules) and Grafana (datasource + dashboard from
#     monitoring/grafana-dashboard.json)
#   - pods restarted only when their configuration changed (hash annotation)
set -euo pipefail

PROFILE=petclinic
NAMESPACE=monitoring
cd "$(dirname "$0")/../.."
k() { minikube -p "$PROFILE" kubectl -- --context "$PROFILE" --namespace "$NAMESPACE" "$@"; }

password="$(grep -E '^GRAFANA_ADMIN_PASSWORD=' infra/.env | cut -d= -f2- | tr -d '\r')"
[ -n "$password" ] || { echo "Set GRAFANA_ADMIN_PASSWORD in infra/.env"; exit 1; }

umask 077
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

echo "==> Namespace"
k apply -f k8s/monitoring/namespace.yaml

echo "==> Grafana admin Secret (value not shown)"
printf 'password=%s\n' "$password" > "$tmp/grafana.env"
unset password
k create secret generic grafana-admin --from-env-file="$tmp/grafana.env" --dry-run=client -o yaml | k apply -f -

echo "==> Dashboard ConfigMap from monitoring/grafana-dashboard.json"
k create configmap grafana-dashboards --from-file=petclinic.json=monitoring/grafana-dashboard.json \
  --dry-run=client -o yaml | k apply -f -

echo "==> Prometheus and Grafana"
hash="$(cat k8s/monitoring/prometheus-config.yaml k8s/monitoring/grafana.yaml monitoring/grafana-dashboard.json | sha256sum | cut -c1-16)"
k apply -f k8s/monitoring/prometheus-config.yaml
sed "s|__CONFIG_HASH__|$hash|" k8s/monitoring/prometheus.yaml | k apply -f -
sed "s|__CONFIG_HASH__|$hash|" k8s/monitoring/grafana.yaml | k apply -f -
k rollout status deployment/prometheus --timeout=300s
k rollout status deployment/grafana --timeout=300s

k get deployments,services,pods -o wide
echo "==> Grafana: minikube -p $PROFILE service grafana -n $NAMESPACE (user admin, password GRAFANA_ADMIN_PASSWORD)"
echo "==> Prometheus: kubectl --context $PROFILE -n $NAMESPACE port-forward svc/prometheus 9090:9090"
