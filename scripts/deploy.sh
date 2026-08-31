#!/usr/bin/env bash
set -euo pipefail

# Load .env if present
if [ -f ".env" ]; then
  set -a; source .env; set +a
fi

NAMESPACE="${DEMO_NAMESPACE:-demo}"
RELEASE_NAME="${RELEASE_NAME:-demo-app}"
CHART_PATH="${CHART_PATH:-app/helm/demo-app}"
IMAGE_NAME="${IMAGE_REPO:-demo-app}"
IMAGE_TAG="${IMAGE_TAG:-latest}"

if [ ! -d "$CHART_PATH" ]; then
  echo "ERROR: Helm chart not found at $CHART_PATH"
  exit 1
fi

echo "Deploying $RELEASE_NAME to namespace $NAMESPACE..."
helm upgrade --install "$RELEASE_NAME" "$CHART_PATH" \
  --namespace "$NAMESPACE" \
  --create-namespace \
  --set image.repository="$IMAGE_NAME" \
  --set image.tag="$IMAGE_TAG" \
  --wait --timeout 60s

echo ""
echo "Deployment complete. Verify:"
echo "  kubectl get pods -n $NAMESPACE"
echo "  kubectl port-forward -n $NAMESPACE svc/$RELEASE_NAME 8080:80"
