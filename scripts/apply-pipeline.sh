#!/usr/bin/env bash
set -euo pipefail

# Substitutes variables in pipeline YAML from .env and applies to Harness via CLI.
# Usage: ./scripts/apply-pipeline.sh [pipelines/deploy.yaml]

# Harness CLI profile in ~/.harness (scdemo = current account). Override with HARNESS_PROFILE=<name>.
export HARNESS_PROFILE="${HARNESS_PROFILE:-scdemo}"

PIPELINE_FILE="${1:-pipelines/deploy.yaml}"

if [ ! -f "$PIPELINE_FILE" ]; then
  echo "ERROR: Pipeline file not found: $PIPELINE_FILE"
  exit 1
fi

if [ ! -f ".env" ]; then
  echo "ERROR: .env file not found. Copy .env.example to .env and fill in your values."
  exit 1
fi

# Load variables
set -a
source .env
set +a

# Check for envsubst
if ! command -v envsubst &>/dev/null; then
  echo "ERROR: envsubst not found. Install gettext:"
  echo "  brew install gettext    # macOS"
  echo "  apt install gettext     # Ubuntu/Debian"
  exit 1
fi

# Substitute and write to a temp file
RENDERED=$(mktemp)
trap "rm -f $RENDERED" EXIT
envsubst '${ACCOUNT_ID} ${ACCOUNT_ID_ORIG} ${ORG_ID} ${PROJECT_ID} ${REPO_NAME} ${K8S_CONNECTOR} ${DOCKER_CONNECTOR} ${DEMO_NAMESPACE} ${ENV_REF} ${SERVICE_REF} ${INFRA_DEF} ${INFRA_DEF_PROD} ${PROD_NAMESPACE} ${IMAGE_REPO} ${IMAGE_PATH} ${RELEASE_NAME}' < "$PIPELINE_FILE" > "$RENDERED"

# Check for unsubstituted variables
REMAINING=$(grep -oP '\$\{[A-Z_]+\}' "$RENDERED" || true)
if [ -n "$REMAINING" ]; then
  echo "WARNING: Unsubstituted variables found in rendered pipeline:"
  echo "$REMAINING"
  echo ""
  echo "Add these to your .env file."
  exit 1
fi

# Check for uppercase in image repo paths (Docker/OCI requires lowercase)
if [[ "${IMAGE_REPO:-}${IMAGE_PATH:-}" =~ [A-Z] ]]; then
  echo "ERROR: IMAGE_REPO or IMAGE_PATH in .env contains uppercase characters."
  echo "  Docker/OCI spec requires all-lowercase repo paths."
  exit 1
fi

echo "Applying pipeline from $PIPELINE_FILE..."
echo "  Org:     ${ORG_ID:-acme_corp}"
echo "  Project: ${PROJECT_ID}"
echo ""

# Extract pipeline identifier from the YAML
PIPELINE_ID=$(grep '^\s*identifier:' "$RENDERED" | head -1 | awk '{print $2}')

if harness --profile "$HARNESS_PROFILE" get pipeline "$PIPELINE_ID" --org "${ORG_ID:-acme_corp}" --project "${PROJECT_ID}" &>/dev/null 2>&1; then
  echo "Pipeline '$PIPELINE_ID' exists, updating..."
  harness --profile "$HARNESS_PROFILE" update pipeline "$PIPELINE_ID" --org "${ORG_ID:-acme_corp}" --project "${PROJECT_ID}" -f "$RENDERED"
else
  echo "Creating pipeline '$PIPELINE_ID'..."
  harness --profile "$HARNESS_PROFILE" create pipeline --org "${ORG_ID:-acme_corp}" --project "${PROJECT_ID}" -f "$RENDERED"
fi

echo ""
echo "Pipeline applied. Check the Harness UI to verify."
