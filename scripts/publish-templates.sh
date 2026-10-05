#!/usr/bin/env bash
set -euo pipefail

# ADMIN ONLY — publishes stage templates to the org.
# This creates or updates org-level stage templates that demo-builder pipelines reference.
# Only senior SEs / admins should run this. Regular demo setup uses check-templates.sh.

echo "=== Publish Demo Builder Stage Templates ==="
echo ""
echo "This will create/update stage templates at ORG level (shared across all projects)."
echo ""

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

API_BASE="https://scdemo.harness.io/template/api/templates"

publish_template() {
  local FILE="$1"
  local IDENTIFIER="$2"
  local VERSION="$3"

  # Check if it already exists
  STATUS=$(curl -s -o /dev/null -w "%{http_code}" \
    "$API_BASE/$IDENTIFIER?accountIdentifier=$ACCOUNT_ID_ORIG&orgIdentifier=$ORG_ID&versionLabel=$VERSION" \
    -H "x-api-key: $PAT")

  if [ "$STATUS" = "200" ]; then
    # Update existing
    RESPONSE=$(curl -s -X PUT \
      "$API_BASE/update/$IDENTIFIER/$VERSION?accountIdentifier=$ACCOUNT_ID_ORIG&orgIdentifier=$ORG_ID" \
      -H "x-api-key: $PAT" \
      -H "Content-Type: application/yaml" \
      --data-binary "@$FILE")
    RESULT_STATUS=$(echo "$RESPONSE" | python3 -c "import json,sys; print(json.load(sys.stdin).get('status','?'))" 2>/dev/null || echo "ERROR")
    if [ "$RESULT_STATUS" = "SUCCESS" ]; then
      printf "  ↻ %s (v%s) — updated\n" "$IDENTIFIER" "$VERSION"
    else
      printf "  ✗ %s (v%s) — update failed: %s\n" "$IDENTIFIER" "$VERSION" "$(echo "$RESPONSE" | python3 -c "import json,sys; print(json.load(sys.stdin).get('message','?')[:100])" 2>/dev/null)"
      return 1
    fi
  else
    # Create new
    RESPONSE=$(curl -s -X POST \
      "$API_BASE?accountIdentifier=$ACCOUNT_ID_ORIG&orgIdentifier=$ORG_ID" \
      -H "x-api-key: $PAT" \
      -H "Content-Type: application/yaml" \
      --data-binary "@$FILE")
    RESULT_STATUS=$(echo "$RESPONSE" | python3 -c "import json,sys; print(json.load(sys.stdin).get('status','?'))" 2>/dev/null || echo "ERROR")
    if [ "$RESULT_STATUS" = "SUCCESS" ]; then
      printf "  ✓ %s (v%s) — created\n" "$IDENTIFIER" "$VERSION"
    else
      printf "  ✗ %s (v%s) — create failed: %s\n" "$IDENTIFIER" "$VERSION" "$(echo "$RESPONSE" | python3 -c "import json,sys; print(json.load(sys.stdin).get('message','?')[:100])" 2>/dev/null)"
      return 1
    fi
  fi
}

ERRORS=0

for STAGE_DIR in .harness/stages/*/; do
  [ -f "$STAGE_DIR/template.yaml" ] || continue

  IDENTIFIER=$(basename "$STAGE_DIR")
  VERSION=$(grep "versionLabel:" "$STAGE_DIR/template.yaml" | head -1 | awk '{print $2}')

  if ! publish_template "$STAGE_DIR/template.yaml" "$IDENTIFIER" "$VERSION"; then
    ERRORS=$((ERRORS + 1))
  fi
done

echo ""
if [ $ERRORS -eq 0 ]; then
  echo "All templates published successfully."
else
  echo "ERROR: $ERRORS template(s) failed to publish."
  exit 1
fi
