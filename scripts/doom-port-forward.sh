#!/usr/bin/env bash
set -euo pipefail

# Forward the ClusterIP DOOM service to the browser URL used by DOOM_URL.
# Usage: ./scripts/doom-port-forward.sh [namespace]  (default: java-demo-dev)
# Production: ./scripts/doom-port-forward.sh java-demo-prod

NAMESPACE="${1:-java-demo-dev}"

echo "DOOM → http://localhost:30666 (namespace: ${NAMESPACE}; Ctrl+C to stop)"
exec kubectl port-forward -n "$NAMESPACE" svc/demo-app-doom 30666:80
