#!/usr/bin/env bash
set -euo pipefail

# Harness CLI profile in ~/.harness (scdemo = current account). Override with HARNESS_PROFILE=<name>.
export HARNESS_PROFILE="${HARNESS_PROFILE:-scdemo}"

echo "=== Harness Demo Teardown ==="
echo ""

# Load config if it exists
if [ -f ".env" ]; then
  set -a
  source .env
  set +a
fi

ORG="${ORG_ID:-acme_corp}"
PROJECT="${PROJECT_ID:-}"
NAMESPACE="${DEMO_NAMESPACE:-demo}"
RELEASE_NAME="${RELEASE_NAME:-demo-app}"

if [ -z "$PROJECT" ]; then
  echo "ERROR: PROJECT_ID not set. Set it in .env or export it."
  echo "This is needed to know which Harness project to clean up."
  exit 1
fi

NAMESPACE_PROD="${PROD_NAMESPACE:-${NAMESPACE}-prod}"
MANIFEST=".harness/teardown-manifest.yaml"

echo "  Org:       $ORG"
echo "  Project:   $PROJECT"
echo ""
echo "This will delete:"
echo "  k8s namespaces: $NAMESPACE, $NAMESPACE_PROD"
if [ -f "$MANIFEST" ]; then
  echo "  Harness entities listed in $MANIFEST:"
  grep -v -E '^\s*(#|$)' "$MANIFEST" | sed 's/^/    /'
  if grep -q -E '^environments?:' "$MANIFEST"; then
    echo "  (except environments: those are shared and always skipped)"
  fi
fi
echo ""
if [ "${1:-}" != "--yes" ]; then
  read -rp "Type 'yes' to continue: " CONFIRM || CONFIRM=""
  if [ "$CONFIRM" != "yes" ]; then
    echo "Aborted, nothing deleted."
    exit 1
  fi
fi
echo ""

# --- Kubernetes teardown ---
echo "--- Kubernetes ---"

if command -v kubectl &>/dev/null && timeout 5 kubectl cluster-info &>/dev/null 2>&1; then
  for NS in "$NAMESPACE" "$NAMESPACE_PROD"; do
    if timeout 5 helm list -n "$NS" 2>/dev/null | grep -q "$RELEASE_NAME"; then
      echo "Removing helm release $RELEASE_NAME from $NS..."
      helm uninstall "$RELEASE_NAME" -n "$NS"
    fi

    if timeout 5 kubectl get namespace "$NS" &>/dev/null 2>&1; then
      echo "Deleting namespace $NS..."
      kubectl delete namespace "$NS"
    else
      echo "Namespace '$NS' not found, skipping."
    fi
  done
else
  echo "Kubernetes not reachable, skipping k8s teardown."
fi

echo ""

# --- Harness teardown ---
echo "--- Harness ---"

ACCOUNT="${ACCOUNT_ID_ORIG:-}"
TOKEN=""

# No forceDelete: Harness then refuses to delete anything another entity still references
harness_delete_api() {
  local resource="$1"
  local id="$2"
  local extra_params="${3:-}"

  if [ -z "$TOKEN" ]; then
    TOKEN=$(harness --profile "$HARNESS_PROFILE" auth token 2>/dev/null || echo "")
  fi
  if [ -z "$TOKEN" ] || [ -z "$ACCOUNT" ]; then
    return 1
  fi

  local api_path=""
  case "$resource" in
    service)        api_path="servicesV2/$id" ;;
    connector)      api_path="connectors/$id" ;;
    infrastructure) api_path="infrastructures/$id" ;;
    pipeline)       api_path="pipelines/$id" ;;
    *)              return 1 ;;
  esac

  local url="https://scdemo.harness.io/ng/api/${api_path}?accountIdentifier=${ACCOUNT}&orgIdentifier=${ORG}&projectIdentifier=${PROJECT}${extra_params}"
  local resp
  resp=$(curl -s -X DELETE "$url" -H "x-api-key: ${TOKEN}" 2>/dev/null)
  if echo "$resp" | grep -q '"status":"SUCCESS"'; then
    return 0
  fi
  return 1
}

harness_delete() {
  local resource="$1"
  local id="$2"
  shift 2
  if harness --profile "$HARNESS_PROFILE" delete "$resource" "$id" --org "$ORG" --project "$PROJECT" --force "$@" &>/dev/null 2>&1; then
    echo "  Deleted $resource: $id"
  elif harness_delete_api "$resource" "$id" ""; then
    echo "  Deleted $resource: $id (via API)"
  else
    echo "  Could not delete $resource '$id' (not found, or still referenced by something else), skipping."
  fi
}

if [ -f "$MANIFEST" ]; then
  echo "Reading teardown manifest: $MANIFEST"
  echo ""

  if grep -q -E '^environments?:' "$MANIFEST"; then
    echo "  Skipping environments: harness-account-bootstrap manages them and every demo in the project uses them."
  fi

  # Delete in reverse dependency order: triggers → pipelines → infra → services → connectors → secrets
  for resource in trigger pipeline infrastructure service connector secret; do
    # Parse identifiers from the manifest (simple grep-based, one per line under each resource header)
    ids=$(sed -n "/^${resource}s\\?:/,/^[a-z]/p" "$MANIFEST" | grep '^ *- ' | sed 's/^ *- //' || true)
    for id in $ids; do
      if [ "$resource" = "infrastructure" ]; then
        # Infrastructure requires --env flag — parse from manifest
        env_id=$(sed -n "/^${resource}s\\?:/,/^[a-z]/p" "$MANIFEST" | grep -A1 "^ *- $id" | grep 'env:' | sed 's/.*env: *//' || true)
        env_id="${env_id:-dev}"
        if ! harness --profile "$HARNESS_PROFILE" delete "$resource" "$id" --org "$ORG" --project "$PROJECT" --env "$env_id" --force &>/dev/null 2>&1; then
          if harness_delete_api "$resource" "$id" "&environmentIdentifier=${env_id}"; then
            echo "  Deleted $resource: $id (via API)"
          else
            echo "  Could not delete $resource '$id' (not found, or still referenced by something else), skipping."
          fi
        else
          echo "  Deleted $resource: $id"
        fi
      elif [ "$resource" = "trigger" ]; then
        # Trigger uses pipeline/trigger_id format
        pipeline_id=$(sed -n "/^${resource}s\\?:/,/^[a-z]/p" "$MANIFEST" | grep -A1 "^ *- $id" | grep 'pipeline:' | sed 's/.*pipeline: *//' || true)
        pipeline_id="${pipeline_id:-demo_deploy}"
        harness_delete "$resource" "${pipeline_id}/${id}"
      else
        harness_delete "$resource" "$id"
      fi
    done
  done
else
  echo "No teardown manifest found at $MANIFEST"
  echo ""
  echo "To enable Harness teardown, create $MANIFEST listing entities to delete."
  echo "Example:"
  echo ""
  echo "  triggers:"
  echo "    - on_push_main"
  echo "      pipeline: demo_deploy"
  echo "  pipelines:"
  echo "    - demo_deploy"
  echo "  infrastructures:"
  echo "    - local_k8s"
  echo "      env: dev"
  echo "  services:"
  echo "    - demo_app"
  echo ""
  echo "Only list entities this demo owns. Never list environments or org-level resources."
  echo ""
fi

echo ""

# --- Cloud infra teardown ---
echo "--- Cloud Infrastructure ---"

if [ -d "infra" ] && [ -f "infra/.terraform.lock.hcl" ]; then
  echo "Destroying OpenTofu resources..."
  cd infra
  tofu destroy -auto-approve
  cd ..
else
  echo "No OpenTofu state found, skipping."
fi

echo ""

# --- Repo teardown (optional) ---
echo "--- Repository ---"

REPO_NAME="${REPO_NAME:-$(basename "$(pwd)")}"
echo "To also delete the Harness Code repo:"
echo "  harness --profile $HARNESS_PROFILE delete repository $REPO_NAME --org $ORG --project $PROJECT"
echo ""
echo "=== Teardown complete ==="
