#!/usr/bin/env bash
# Back up the petclinic MySQL database running in Kubernetes (see docs/RUNBOOK.md).
#
#   scripts/backup-db.sh                     # writes backups/petclinic-<UTC timestamp>.sql.gz
#   scripts/backup-db.sh my-backup.sql.gz    # explicit output file
#
# mysqldump runs inside the MySQL pod with --single-transaction (consistent snapshot of the InnoDB
# tables, no lock on the running application). The root password is read inside the pod from its
# own environment (Kubernetes Secret petclinic-db): it never appears on a command line or in a log.
# The backups/ folder is git-ignored: a dump contains personal data (owners) and is never committed.
#
# Needs exec rights in the namespace (cluster admin context, not the CI jenkins-deployer account).
# Environment: NAMESPACE (default petclinic), KUBECTL (default kubectl), KUBECONFIG.
set -euo pipefail

NAMESPACE="${NAMESPACE:-petclinic}"
KUBECTL="${KUBECTL:-kubectl}"
OUT="${1:-backups/petclinic-$(date -u +%Y%m%dT%H%M%SZ).sql.gz}"

mkdir -p "$(dirname "$OUT")"
tmp="$(mktemp "${OUT}.partial.XXXXXX")"
trap 'rm -f "$tmp"' EXIT

echo "==> Dumping database petclinic from deploy/mysql (namespace $NAMESPACE)"
$KUBECTL --namespace "$NAMESPACE" exec deploy/mysql -c mysql -- sh -c \
  'MYSQL_PWD="$MYSQL_ROOT_PASSWORD" exec mysqldump -u root --single-transaction --set-gtid-purged=OFF --routines --triggers --no-tablespaces --databases "$MYSQL_DATABASE"' \
  | gzip -9 > "$tmp"

# A dump that does not end with the completion marker is incomplete: never keep it
if ! gzip -dc "$tmp" | tail -n 1 | grep -q '^-- Dump completed'; then
  echo "ERROR: the dump is incomplete" >&2
  exit 1
fi

mv "$tmp" "$OUT"
trap - EXIT
echo "==> Backup written: $OUT ($(wc -c < "$OUT") bytes)"
