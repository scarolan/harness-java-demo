#!/usr/bin/env bash
# Local Grafana in front of the in-cluster Prometheus, for demo visuals only.
# Harness never reads it: canaries are verified by AI Verify and a direct Prometheus check.
#
#   scripts/grafana.sh install    install or upgrade Grafana and its dashboard
#   scripts/grafana.sh open       port-forward to http://localhost:3000 and open the dashboard
#   scripts/grafana.sh password   copy the admin password to the clipboard (viewing needs no login)
#   scripts/grafana.sh status     show the release and pod
#   scripts/grafana.sh uninstall  remove Grafana and its namespace
set -euo pipefail

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
NS="${GRAFANA_NAMESPACE:-grafana}"
PORT="${GRAFANA_PORT:-3000}"
CHART_VERSION="15.5.0" # grafana-community/grafana, Grafana 13.4
DASHBOARD="$ROOT/observability/grafana/dashboards/java-demo-canary.json"
URL="http://localhost:$PORT/d/java-demo-canary/java-demo-canary?refresh=10s"

need() { command -v "$1" >/dev/null || { echo "grafana.sh: $1 is required" >&2; exit 1; }; }
need kubectl
need helm

install() {
  kubectl get svc -n prometheus prometheus-server >/dev/null 2>&1 || {
    echo "Prometheus isn't installed (svc prometheus-server in namespace prometheus)." >&2
    echo "Install it first: see the Prometheus section of the README." >&2
    exit 1
  }
  helm repo list 2>/dev/null | grep '^grafana-community' >/dev/null ||
    helm repo add grafana-community https://grafana-community.github.io/helm-charts >/dev/null
  helm repo update grafana-community >/dev/null

  kubectl create namespace "$NS" --dry-run=client -o yaml | kubectl apply -f - >/dev/null

  # The admin password is random and lives only in the cluster. It's never printed.
  if ! kubectl get secret -n "$NS" grafana-admin >/dev/null 2>&1; then
    umask 077
    tmp="$(mktemp -d)"
    trap 'rm -rf "$tmp"' EXIT
    printf admin >"$tmp/admin-user"
    openssl rand -hex 16 | tr -d '\n' >"$tmp/admin-password"
    kubectl create secret generic grafana-admin -n "$NS" \
      --from-file=admin-user="$tmp/admin-user" --from-file=admin-password="$tmp/admin-password" >/dev/null
  fi

  kubectl create configmap grafana-java-demo-dashboards -n "$NS" \
    --from-file=java-demo-canary.json="$DASHBOARD" --dry-run=client -o yaml | kubectl apply -f - >/dev/null

  helm upgrade --install grafana grafana-community/grafana --version "$CHART_VERSION" \
    -n "$NS" -f "$ROOT/observability/grafana/values.yaml" --wait --timeout 5m >/dev/null
  # A changed dashboard ConfigMap needs a restart to be picked up.
  kubectl rollout restart deployment/grafana -n "$NS" >/dev/null
  kubectl rollout status deployment/grafana -n "$NS" --timeout 3m >/dev/null
  echo "Grafana is ready. Run: scripts/grafana.sh open"
}

open_ui() {
  if lsof -nP -iTCP:"$PORT" -sTCP:LISTEN >/dev/null 2>&1; then
    echo "Port $PORT is in use. Set GRAFANA_PORT to another port." >&2
    exit 1
  fi
  echo "Grafana: $URL  (Ctrl-C to stop)"
  ( sleep 2 && command -v open >/dev/null && open "$URL" ) &
  kubectl port-forward -n "$NS" svc/grafana "$PORT:80"
}

password() {
  need pbcopy
  kubectl get secret -n "$NS" grafana-admin -o jsonpath='{.data.admin-password}' | base64 -d | pbcopy
  echo "Admin password copied to the clipboard (user: admin)."
}

case "${1:-}" in
  install) install ;;
  open) open_ui ;;
  password) password ;;
  status) helm status grafana -n "$NS" | head -6; kubectl get pods -n "$NS" ;;
  uninstall) helm uninstall grafana -n "$NS" || true; kubectl delete namespace "$NS" --ignore-not-found ;;
  *) sed -n '2,10p' "$0" | sed 's/^# \{0,1\}//'; exit 1 ;;
esac
