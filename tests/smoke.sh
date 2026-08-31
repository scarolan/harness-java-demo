#!/usr/bin/env bash
set -euo pipefail

NAMESPACE="${DEMO_NAMESPACE:-demo}"
RELEASE_NAME="${RELEASE_NAME:-demo-app}"
RETRIES=10
DELAY=3

echo "=== Smoke Tests ==="

echo "Checking pods are running..."
READY=$(kubectl get pods -n "$NAMESPACE" -l "app=$RELEASE_NAME" -o jsonpath='{.items[*].status.conditions[?(@.type=="Ready")].status}')
if [[ "$READY" != *"True"* ]]; then
  echo "FAIL: No ready pods found"
  kubectl get pods -n "$NAMESPACE" -l "app=$RELEASE_NAME"
  exit 1
fi
echo "PASS: Pods are running"

echo "Starting port-forward..."
kubectl port-forward -n "$NAMESPACE" "svc/$RELEASE_NAME" 9090:80 &
PF_PID=$!
trap "kill $PF_PID 2>/dev/null || true" EXIT
sleep 2

echo "Testing /health endpoint..."
for i in $(seq 1 $RETRIES); do
  if curl -sf http://localhost:9090/health | grep -q '"status":"healthy"'; then
    echo "PASS: /health returns healthy"
    break
  fi
  if [ "$i" -eq "$RETRIES" ]; then
    echo "FAIL: /health did not return healthy after $RETRIES attempts"
    exit 1
  fi
  sleep $DELAY
done

echo "Testing /version endpoint..."
if curl -sf http://localhost:9090/version | grep -q '"version"'; then
  echo "PASS: /version returns version info"
else
  echo "FAIL: /version did not return expected response"
  exit 1
fi

echo ""
echo "=== All smoke tests passed ==="
