#!/usr/bin/env bash
# Roll the application back to a previous version (requirement E09).
#
#   scripts/rollback.sh              # back to the previous revision
#   scripts/rollback.sh 3            # back to revision 3 (see "kubectl rollout history")
#
# Kubernetes keeps the previous ReplicaSets (revisionHistoryLimit: 10): a rollback restores the
# previous pod template, i.e. the previous image tag and configuration. The database is not
# touched (its data lives on the PersistentVolumeClaim).
#
# Environment: NAMESPACE (default petclinic), DEPLOYMENT (default petclinic), KUBECTL (default
# kubectl), KUBECONFIG.
set -euo pipefail

NAMESPACE="${NAMESPACE:-petclinic}"
DEPLOYMENT="${DEPLOYMENT:-petclinic}"
REVISION="${1:-}"
KUBECTL="${KUBECTL:-kubectl}"
k() { $KUBECTL --namespace "$NAMESPACE" "$@"; }
image() { k get deployment "$DEPLOYMENT" -o jsonpath='{.spec.template.spec.containers[0].image}'; }

echo "==> Current image: $(image)"
k rollout history "deployment/$DEPLOYMENT"

if [ -n "$REVISION" ]; then
  echo "==> Rolling back to revision $REVISION"
  k rollout undo "deployment/$DEPLOYMENT" --to-revision="$REVISION"
else
  echo "==> Rolling back to the previous revision"
  k rollout undo "deployment/$DEPLOYMENT"
fi

k rollout status "deployment/$DEPLOYMENT" --timeout=300s
echo "==> Image after rollback: $(image)"
k get pods -l "app.kubernetes.io/name=$DEPLOYMENT" -o wide
