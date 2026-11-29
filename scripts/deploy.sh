#!/usr/bin/env bash
# Deploy Spring PetClinic and MySQL to the petclinic namespace (requirement E09).
# Run by the "Deploy to Minikube" stage of the Jenkinsfile; can also be run by hand.
#
# Required environment:
#   IMAGE             image to deploy, e.g. host.docker.internal:8082/spring-petclinic:4.0.0
#   REGISTRY          registry of the image, e.g. host.docker.internal:8082
#   DB_USER, DB_PASSWORD, DB_ROOT_PASSWORD   database credentials (Jenkins credentials)
#   PULL_USER, PULL_PASSWORD                 read-only registry account (Jenkins credential)
# Optional:
#   CHANGE_CAUSE      text shown in "kubectl rollout history" (default: the image)
#   NAMESPACE         default petclinic
#   ROLLOUT_TIMEOUT   how long to wait for a rollout (default 300s)
#   KUBECONFIG        kubeconfig of the jenkins-deployer service account
#
# Secrets are written to temporary files (mode 600, deleted on exit), never passed on a command
# line, and never printed. If the application rollout fails, the previous version is restored.
set -euo pipefail

NAMESPACE="${NAMESPACE:-petclinic}"
ROLLOUT_TIMEOUT="${ROLLOUT_TIMEOUT:-300s}"
: "${IMAGE:?IMAGE is required}" "${REGISTRY:?REGISTRY is required}"
: "${DB_USER:?}" "${DB_PASSWORD:?}" "${DB_ROOT_PASSWORD:?}" "${PULL_USER:?}" "${PULL_PASSWORD:?}"
# Keep only safe characters: the value is inserted into the manifest with sed
CHANGE_CAUSE="$(printf '%s' "${CHANGE_CAUSE:-deploy $IMAGE}" | tr -cd 'A-Za-z0-9 .:#/_-')"

cd "$(dirname "$0")/.."
k() { kubectl --namespace "$NAMESPACE" "$@"; }

umask 077
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

echo "==> Secrets (values not shown)"
printf 'username=%s\npassword=%s\nroot-password=%s\n' "$DB_USER" "$DB_PASSWORD" "$DB_ROOT_PASSWORD" > "$tmp/db.env"
k create secret generic petclinic-db --from-env-file="$tmp/db.env" --dry-run=client -o yaml | k apply -f -

auth="$(printf '%s:%s' "$PULL_USER" "$PULL_PASSWORD" | base64 | tr -d '\n')"
printf '{"auths":{"%s":{"auth":"%s"}}}' "$REGISTRY" "$auth" > "$tmp/dockerconfig.json"
k create secret generic nexus-registry --type=kubernetes.io/dockerconfigjson \
  --from-file=.dockerconfigjson="$tmp/dockerconfig.json" --dry-run=client -o yaml | k apply -f -

echo "==> Database"
k apply -f k8s/mysql/
k rollout status deployment/mysql --timeout="$ROLLOUT_TIMEOUT"

echo "==> Application: $IMAGE"
k apply -f k8s/app/configmap.yaml -f k8s/app/service.yaml
sed -e "s|__IMAGE__|$IMAGE|" -e "s|__CHANGE_CAUSE__|$CHANGE_CAUSE|" k8s/app/deployment.yaml | k apply -f -

if ! k rollout status deployment/petclinic --timeout="$ROLLOUT_TIMEOUT"; then
  echo "!! Rollout of $IMAGE failed. Diagnostics:"
  k get pods -l app.kubernetes.io/name=petclinic -o wide || true
  # Warning events show the reason (image pull error, failing probe, crash loop...)
  k get events --field-selector type=Warning --sort-by=.lastTimestamp | tail -10 || true
  echo "!! Restoring the previous version"
  bash scripts/rollback.sh || echo "!! No previous version to restore (first deployment)"
  exit 1
fi

echo "==> Deployed"
k get deployments,services,pods,pvc -o wide
k rollout history deployment/petclinic | tail -5
