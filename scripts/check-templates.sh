#!/usr/bin/env bash
set -euo pipefail

# Verifies that required org-level stage templates exist.
# This is a READ-ONLY check — it does NOT create or modify templates.
# If templates are missing, apply harness-account-bootstrap: it owns all org-level templates.

if [ ! -f ".env" ]; then
  echo "ERROR: .env not found — run scripts/setup.sh first"
  exit 1
fi

set -a; source .env; set +a

# Harness CLI profile in ~/.harness (scdemo = current account). Override with HARNESS_PROFILE=<name>.
export HARNESS_PROFILE="${HARNESS_PROFILE:-scdemo}"
PAT=$(grep -A2 "^\[${HARNESS_PROFILE}\]" ~/.harness/credentials 2>/dev/null | grep 'pat_token' | sed 's/.*"\(.*\)"/\1/' || echo "")
if [ -z "$PAT" ]; then
  echo "ERROR: Cannot read PAT for profile '${HARNESS_PROFILE}' from ~/.harness/credentials"
  exit 1
fi

# The versions pipelines/java-demo.yaml uses
REQUIRED_TEMPLATES=(
  "demo_build_and_test:v3"
  "demo_security_scan:v1"
  "demo_ai_security_analyst:v1"
  "demo_deploy_k8s:v1"
  "demo_approval:v1"
)

MISSING=0

echo "Checking org-level stage templates..."
echo ""

for ENTRY in "${REQUIRED_TEMPLATES[@]}"; do
  TMPL="${ENTRY%%:*}"
  VERSION="${ENTRY##*:}"

  STATUS=$(curl -s -o /dev/null -w "%{http_code}" \
    "https://scdemo.harness.io/template/api/templates/$TMPL?accountIdentifier=$ACCOUNT_ID_ORIG&orgIdentifier=$ORG_ID&versionLabel=$VERSION" \
    -H @<(printf 'x-api-key: %s\n' "$PAT"))

  if [ "$STATUS" = "200" ]; then
    printf "  ✓ %s (%s)\n" "$TMPL" "$VERSION"
  else
    printf "  ✗ %s (%s) — NOT FOUND\n" "$TMPL" "$VERSION"
    MISSING=$((MISSING + 1))
  fi
done

echo ""

if [ $MISSING -gt 0 ]; then
  echo "ERROR: $MISSING required template(s) missing from org '$ORG_ID'."
  echo ""
  echo "These templates must exist at the org level before demo-builder can work."
  echo "They are defined in harness-account-bootstrap (modules/organization/main.tf). Apply it:"
  echo ""
  echo "  cd ../harness-account-bootstrap && terraform plan && terraform apply"
  exit 1
fi

echo "All required templates present."
