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

forward_dev() {
  echo "Dev  → http://localhost:${DEV_PORT}  (namespace: ${DEMO_NAMESPACE})"
  kubectl port-forward -n "$DEMO_NAMESPACE" svc/demo-app "$DEV_PORT":80
}

forward_prod() {
  echo "Prod → http://localhost:${PROD_PORT}  (namespace: ${DEMO_NAMESPACE%-dev}-prod)"
  kubectl port-forward -n "${DEMO_NAMESPACE%-dev}-prod" svc/demo-app "$PROD_PORT":80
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
    forward_dev &
    DEV_PID=$!
    sleep 1
    forward_prod &
    PROD_PID=$!
    trap "kill $DEV_PID $PROD_PID 2>/dev/null; exit" INT TERM
    wait
    ;;
  *)
    echo "Usage: $0 [dev|prod|both]"
    exit 1
    ;;
esac
