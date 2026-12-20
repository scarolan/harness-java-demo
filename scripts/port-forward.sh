#!/usr/bin/env bash
set -euo pipefail

# Port-forward to the deployed demo app.
# Usage:
#   ./scripts/port-forward.sh          # dev on :8080
#   ./scripts/port-forward.sh prod     # prod on :8081
#   ./scripts/port-forward.sh both     # dev on :8080 + prod on :8081

if [ ! -f ".env" ]; then
  echo "ERROR: .env not found. Run ./scripts/setup.sh first."
  exit 1
fi

source .env

ENV="${1:-dev}"
PORT="${2:-}"

DEV_PORT="${PORT:-8080}"
PROD_PORT="${PORT:-8081}"

# kubectl port-forward pins one pod behind the service and exits when that pod goes
# away, which every canary promotion and rolling update does. Reconnect until Ctrl+C,
# so an open workbench page keeps polling through a deploy.
keep_forwarding() {
  local ns="$1" port="$2"
  while true; do
    kubectl port-forward -n "$ns" svc/demo-app "$port":80 || true
    echo "Port-forward to $ns dropped (pod replaced?); reconnecting in 2s..."
    sleep 2
  done
}

forward_dev() {
  echo "Dev  → http://localhost:${DEV_PORT}/workbench  (namespace: ${DEMO_NAMESPACE})"
  keep_forwarding "$DEMO_NAMESPACE" "$DEV_PORT"
}

forward_prod() {
  echo "Prod → http://localhost:${PROD_PORT}/workbench  (namespace: ${DEMO_NAMESPACE%-dev}-prod)"
  keep_forwarding "${DEMO_NAMESPACE%-dev}-prod" "$PROD_PORT"
}

case "$ENV" in
  dev)
    forward_dev
    ;;
  prod)
    forward_prod
    ;;
  both)
    echo "Starting port-forwards (Ctrl+C to stop both)..."
    echo ""
    trap 'trap - INT TERM; kill 0 2>/dev/null; exit' INT TERM
    forward_dev &
    sleep 1
    forward_prod &
    wait
    ;;
  *)
    echo "Usage: $0 [dev|prod|both]"
    exit 1
    ;;
esac
