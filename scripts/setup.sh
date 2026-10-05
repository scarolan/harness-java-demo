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

  # Default image repo using Harness Artifact Registry
  # ACCOUNT_ID_ORIG: original case (needed for gitprod4.harness.io URLs)
  # ACCOUNT_ID: lowercased (needed for Docker/OCI image paths — spec requires all-lowercase)
  ACCOUNT_ID_ORIG=$(harness get account --json 2>/dev/null | python3 -c "import json,sys; print(json.load(sys.stdin).get('identifier','ACCOUNT_ID'))" 2>/dev/null || echo "ACCOUNT_ID")
  ACCOUNT_ID=$(echo "$ACCOUNT_ID_ORIG" | tr '[:upper:]' '[:lower:]')
  DEFAULT_IMAGE_REPO="pkg.harness.io/${ACCOUNT_ID}/${ORG_ID}/${PROJECT_ID}/${REPO_NAME}"

  read -rp "Image repo [${DEFAULT_IMAGE_REPO}]: " IMAGE_REPO
  IMAGE_REPO="${IMAGE_REPO:-$DEFAULT_IMAGE_REPO}"

  # IMAGE_PATH is the relative path (no hostname) — used in service artifact imagePath
  # The connector already has https://pkg.harness.io as its URL, so imagePath is relative to that
  IMAGE_PATH="${ACCOUNT_ID}/${ORG_ID}/${PROJECT_ID}/${REPO_NAME}"

  cat > .env <<ENVEOF
# Harness identifiers
# ACCOUNT_ID: lowercase (for container image paths — Docker/OCI requires lowercase)
# ACCOUNT_ID_ORIG: original case (for gitprod4.harness.io URLs)
ACCOUNT_ID=${ACCOUNT_ID}
ACCOUNT_ID_ORIG=${ACCOUNT_ID_ORIG}
ORG_ID=${ORG_ID}
PROJECT_ID=${PROJECT_ID}

# Repo name (as it appears in Harness Code)
REPO_NAME=${REPO_NAME}

# Pipeline references
K8S_CONNECTOR=k8s_local
DOCKER_CONNECTOR=harness_artifact_registry
SERVICE_REF=demo_app
ENV_REF=dev
INFRA_DEF=${DEMO_NAMESPACE//-/_}

# Container image — Harness Artifact Registry
# IMAGE_REPO: full path with hostname (for BuildAndPush step)
# IMAGE_PATH: relative path without hostname (for service artifact imagePath)
# The connector has dockerRegistryUrl: https://pkg.harness.io so imagePath is relative to that
IMAGE_REPO=${IMAGE_REPO}
IMAGE_PATH=${IMAGE_PATH}

# Namespace for k8s deployments
DEMO_NAMESPACE=${DEMO_NAMESPACE}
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

NAMESPACE_PROD="${NAMESPACE}-prod"
if timeout 5 kubectl get namespace "$NAMESPACE_PROD" &>/dev/null 2>&1; then
  echo "  namespace $NAMESPACE_PROD exists ✓"
else
  kubectl create namespace "$NAMESPACE_PROD"
  echo "  namespace $NAMESPACE_PROD created ✓"
fi

# --- Create image pull secrets for Harness Artifact Registry ---
REGISTRY_USER=$(harness auth status --json 2>/dev/null | python3 -c "import json,sys; d=json.load(sys.stdin); print(d.get('CurrentUser',{}).get('data',{}).get('email',''))" 2>/dev/null || echo "")
REGISTRY_PAT=$(grep -A2 "^\[${HARNESS_PROFILE}\]" ~/.harness/credentials 2>/dev/null | grep 'pat_token' | sed 's/.*"\(.*\)"/\1/' || echo "")

if [ -n "$REGISTRY_USER" ] && [ -n "$REGISTRY_PAT" ]; then
  for NS in "$NAMESPACE" "$NAMESPACE_PROD"; do
    if kubectl get secret harness-registry -n "$NS" &>/dev/null 2>&1; then
      echo "  image pull secret in $NS exists ✓"
    else
      kubectl create secret docker-registry harness-registry \
        --docker-server=pkg.harness.io \
        --docker-username="$REGISTRY_USER" \
        --docker-password="$REGISTRY_PAT" \
        -n "$NS" &>/dev/null
      echo "  image pull secret in $NS created ✓"
    fi
  done
else
  echo "  WARNING: Could not create image pull secrets (missing credentials)"
  echo "  Pods won't be able to pull from pkg.harness.io without them."
  echo "  Fix: kubectl create secret docker-registry harness-registry --docker-server=pkg.harness.io --docker-username=<email> --docker-password=<pat> -n $NAMESPACE"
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
echo "  7. Execute the pipeline:       harness execute pipeline demo_deploy --org \$ORG_ID --project \$PROJECT_ID --input-file -"
echo "  8. View the deployed app:      ./scripts/port-forward.sh dev"
echo "  9. View both envs:             ./scripts/port-forward.sh both"
