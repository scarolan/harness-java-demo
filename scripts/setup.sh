#!/usr/bin/env bash
set -euo pipefail

# Harness CLI profile in ~/.harness (scdemo = current account). Override with HARNESS_PROFILE=<name>.
export HARNESS_PROFILE="${HARNESS_PROFILE:-scdemo}"

echo "=== Harness Demo Setup ==="
echo ""

# --- Preflight ---
echo "Running preflight checks..."
if ! ./scripts/preflight.sh; then
  echo ""
  echo "Fix the issues above before continuing."
  exit 1
fi

echo ""

# --- Generate .env if it doesn't exist ---
if [ ! -f ".env" ]; then
  echo "--- Environment Configuration ---"
  echo ""
  echo "No .env file found. Let's create one."
  echo ""

  # Detect repo name from git remote
  REPO_NAME=$(basename "$(git remote get-url origin 2>/dev/null)" .git 2>/dev/null || echo "")

  # Prompt for required values
  read -rp "Harness org identifier [acme_corp]: " ORG_ID
  ORG_ID="${ORG_ID:-acme_corp}"

  read -rp "Harness project identifier: " PROJECT_ID
  while [ -z "$PROJECT_ID" ]; do
    read -rp "  (required) Project identifier: " PROJECT_ID
  done

  read -rp "Repo name [${REPO_NAME}]: " INPUT_REPO
  REPO_NAME="${INPUT_REPO:-$REPO_NAME}"

  read -rp "Demo namespace [demo-${USER:-demo}]: " DEMO_NAMESPACE
  DEMO_NAMESPACE="${DEMO_NAMESPACE:-demo-${USER:-demo}}"

  # ACCOUNT_ID_ORIG: original case (needed for gitprod4.harness.io URLs)
  # ACCOUNT_ID: lowercased copy for templates that need a Docker/OCI-safe account ID
  ACCOUNT_ID_ORIG=$(harness --profile "$HARNESS_PROFILE" get account --json 2>/dev/null | python3 -c "import json,sys; print(json.load(sys.stdin).get('identifier','ACCOUNT_ID'))" 2>/dev/null || echo "ACCOUNT_ID")
  ACCOUNT_ID=$(echo "$ACCOUNT_ID_ORIG" | tr '[:upper:]' '[:lower:]')

  # Images go to the org-level "docker" registry in Harness Artifact Registry. Its Docker host is the
  # account's own host with "oci" in the path; pkg.harness.io rejects this account.
  REGISTRY_HOST=$(harness --profile "$HARNESS_PROFILE" auth status --json 2>/dev/null | python3 -c "import json,sys,urllib.parse; print(urllib.parse.urlparse(json.load(sys.stdin)['APIUrl']).hostname)" 2>/dev/null || echo "scdemo.harness.io")
  DEFAULT_IMAGE_REPO="${REGISTRY_HOST}/oci/docker/${REPO_NAME}"

  read -rp "Image repo [${DEFAULT_IMAGE_REPO}]: " IMAGE_REPO
  IMAGE_REPO="${IMAGE_REPO:-$DEFAULT_IMAGE_REPO}"

  # The service artifact's imagePath is relative to the connector URL, so it drops the host
  IMAGE_PATH="${IMAGE_REPO#*/}"

  cat > .env <<ENVEOF
# Harness identifiers
# ACCOUNT_ID: lowercase copy (Docker/OCI-safe)
# ACCOUNT_ID_ORIG: original case (for gitprod4.harness.io URLs)
ACCOUNT_ID=${ACCOUNT_ID}
ACCOUNT_ID_ORIG=${ACCOUNT_ID_ORIG}
ORG_ID=${ORG_ID}
PROJECT_ID=${PROJECT_ID}

# Repo name (as it appears in Harness Code)
REPO_NAME=${REPO_NAME}

# Pipeline references
K8S_CONNECTOR=org.k8s_local
DOCKER_CONNECTOR=org.harness_artifact_registry
SERVICE_REF=demo_app
ENV_REF=dev
INFRA_DEF=${DEMO_NAMESPACE//-/_}
INFRA_DEF_PROD=${DEMO_NAMESPACE//-/_}_prod

# Container image — Harness Artifact Registry
# IMAGE_REPO: full path with hostname (for BuildAndPush step)
# IMAGE_PATH: relative path without hostname (for service artifact imagePath)
# org.harness_artifact_registry points at https://${REGISTRY_HOST}, so imagePath is relative to that
IMAGE_REPO=${IMAGE_REPO}
IMAGE_PATH=${IMAGE_PATH}

# Namespace for k8s deployments
DEMO_NAMESPACE=${DEMO_NAMESPACE}
PROD_NAMESPACE=${DEMO_NAMESPACE}-prod
RELEASE_NAME=demo-app
ENVEOF

  echo ""
  echo "  .env created ✓"
  echo ""
else
  echo "  .env exists ✓"
fi

# Load env
set -a
source .env
set +a

# --- Create namespaces ---
NAMESPACE="${DEMO_NAMESPACE:-demo}"
if timeout 5 kubectl get namespace "$NAMESPACE" &>/dev/null 2>&1; then
  echo "  namespace $NAMESPACE exists ✓"
else
  kubectl create namespace "$NAMESPACE"
  echo "  namespace $NAMESPACE created ✓"
fi

NAMESPACE_PROD="${PROD_NAMESPACE:-${NAMESPACE}-prod}"
if timeout 5 kubectl get namespace "$NAMESPACE_PROD" &>/dev/null 2>&1; then
  echo "  namespace $NAMESPACE_PROD exists ✓"
else
  kubectl create namespace "$NAMESPACE_PROD"
  echo "  namespace $NAMESPACE_PROD created ✓"
fi

echo ""
echo "=== Ready to build ==="
echo ""
echo "Next steps:"
echo "  1. Copy the starter app:       cp -r starters/go/. app/"
echo "  2. Verify tests pass:          cd app && go test ./..."
echo "  3. Commit and push:            git add -A && git commit -m 'Add demo app' && git push origin main"
echo "  4. Run validation:             ./scripts/validate.sh"
echo "  5. Create Harness entities:    see .harness/README.md for envsubst commands"
echo "  6. Apply the pipeline:         ./scripts/apply-pipeline.sh"
echo "  7. Execute the pipeline:       harness --profile $HARNESS_PROFILE execute pipeline demo_deploy --org \$ORG_ID --project \$PROJECT_ID --input-file -"
echo "  8. View the deployed app:      ./scripts/port-forward.sh dev"
echo "  9. View both envs:             ./scripts/port-forward.sh both"
