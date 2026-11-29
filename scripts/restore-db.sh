#!/usr/bin/env bash
# Restore the petclinic MySQL database in Kubernetes from a backup made by scripts/backup-db.sh.
#
#   scripts/restore-db.sh backups/petclinic-20261129T120000Z.sql.gz --yes
#
# The current content of the database is REPLACED by the backup, hence the mandatory --yes.
# Steps: stop the application (0 replicas, no writes during the restore), load the dump, start the
# application again with its previous number of replicas and wait until it is ready.
# The root password is read inside the MySQL pod from its environment, never on a command line.
#
# Needs exec rights in the namespace (cluster admin context, not the CI jenkins-deployer account).
# Environment: NAMESPACE (default petclinic), DEPLOYMENT (default petclinic), KUBECTL, KUBECONFIG.
set -euo pipefail

NAMESPACE="${NAMESPACE:-petclinic}"
DEPLOYMENT="${DEPLOYMENT:-petclinic}"
KUBECTL="${KUBECTL:-kubectl}"
FILE="${1:-}"
CONFIRM="${2:-}"
k() { $KUBECTL --namespace "$NAMESPACE" "$@"; }

if [ -z "$FILE" ] || [ ! -f "$FILE" ]; then
  echo "usage: $0 <backup.sql.gz> --yes" >&2
  exit 2
fi
if [ "$CONFIRM" != "--yes" ]; then
  echo "This replaces the content of the petclinic database with $FILE. Re-run with --yes." >&2
  exit 2
fi
gzip -t "$FILE"
gzip -dc "$FILE" | tail -n 1 | grep -q '^-- Dump completed' || { echo "ERROR: incomplete dump: $FILE" >&2; exit 1; }

replicas="$(k get deployment "$DEPLOYMENT" -o jsonpath='{.spec.replicas}')"
restart_app() {
  echo "==> Starting the application again ($replicas replica(s))"
  k scale "deployment/$DEPLOYMENT" --replicas="$replicas"
  k rollout status "deployment/$DEPLOYMENT" --timeout=300s
}
trap restart_app EXIT

echo "==> Stopping the application (no writes during the restore)"
k scale "deployment/$DEPLOYMENT" --replicas=0
k wait --for=delete pod -l "app.kubernetes.io/name=$DEPLOYMENT" --timeout=120s || true

echo "==> Restoring $FILE into deploy/mysql"
gzip -dc "$FILE" | k exec -i deploy/mysql -c mysql -- sh -c \
  'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysql -u root'

echo "==> Restore done"
