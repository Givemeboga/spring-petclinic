#!/usr/bin/env bash
# One-time setup of the Minikube cluster used by the pipeline (requirement E09). Idempotent.
# Run from the repository root, after the CI toolchain (infra/docker-compose.yml) is up:
#
#   bash infra/minikube/setup.sh
#
#   1. starts the "petclinic" Minikube profile if it is not running:
#      - Docker driver, attached to the petclinic-ci Docker network with the fixed address
#        172.28.1.10 (outside the toolchain range), so Jenkins reaches the API
#        server as https://petclinic:8443 and the node reaches the Nexus registry
#      - the Nexus registry host.docker.internal:8082 declared as an insecure (plain HTTP) registry
#      - --keep-context: your current kubectl context is not changed
#   2. creates the petclinic namespace and the jenkins-deployer service account (k8s/ci/)
#   3. builds a kubeconfig for jenkins-deployer only (token + cluster CA, namespace petclinic) and
#      writes it to the petclinic-ci_k8s-secrets volume, mounted read-only in Jenkins.
#      The kubeconfig is never written to the repository or printed.
set -euo pipefail

PROFILE=petclinic
NAMESPACE=petclinic
VOLUME=petclinic-ci_k8s-secrets
HELPER_IMAGE=curlimages/curl:8.23.0
# Reserved address on the petclinic-ci network, outside the range used by the toolchain containers
NODE_IP=172.28.1.10

cd "$(dirname "$0")/../.."
# "minikube kubectl" always matches the cluster version and does not depend on the kubectl in PATH
k() { minikube -p "$PROFILE" kubectl -- --context "$PROFILE" "$@"; }

if minikube -p "$PROFILE" status --format '{{.APIServer}}' 2>/dev/null | grep -q Running; then
  echo "==> Minikube profile $PROFILE already running"
else
  echo "==> Starting Minikube profile $PROFILE"
  minikube start -p "$PROFILE" --driver=docker --network=petclinic-ci --static-ip="$NODE_IP" \
    --cpus=4 --memory=6g --kubernetes-version=v1.37.0 \
    --insecure-registry=host.docker.internal:8082 \
    --apiserver-names="$PROFILE" --keep-context=true
fi

echo "==> Namespace and jenkins-deployer service account"
k apply -f k8s/namespace.yaml -f k8s/ci/jenkins-deployer.yaml

token=""
for _ in $(seq 1 30); do
  token="$(k -n "$NAMESPACE" get secret jenkins-deployer-token -o jsonpath='{.data.token}' 2>/dev/null | base64 -d || true)"
  [ -n "$token" ] && break
  sleep 2
done
[ -n "$token" ] || { echo "Token of jenkins-deployer not available"; exit 1; }
ca="$(k config view --raw --minify --flatten -o jsonpath='{.clusters[0].cluster.certificate-authority-data}')"

echo "==> Writing the jenkins-deployer kubeconfig to the $VOLUME volume"
docker volume create "$VOLUME" >/dev/null
cat <<EOF | MSYS_NO_PATHCONV=1 docker run --rm -i -u 0 --entrypoint sh -v "$VOLUME:/k8s" "$HELPER_IMAGE" \
  -c 'umask 077; cat > /k8s/kubeconfig; chown 1000:1000 /k8s/kubeconfig'
apiVersion: v1
kind: Config
clusters:
  - name: $PROFILE
    cluster:
      server: https://$PROFILE:8443
      certificate-authority-data: $ca
users:
  - name: jenkins-deployer
    user:
      token: $token
contexts:
  - name: $PROFILE
    context:
      cluster: $PROFILE
      user: jenkins-deployer
      namespace: $NAMESPACE
current-context: $PROFILE
EOF
unset token

echo "==> Done. Jenkins deploys with: KUBECONFIG=/run/secrets/k8s/kubeconfig"
