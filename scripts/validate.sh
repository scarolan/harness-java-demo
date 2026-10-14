#!/usr/bin/env bash
set -euo pipefail

# Validate Harness entity YAML and pipeline artifacts before applying.
# Run this AFTER generating/modifying YAML but BEFORE harness create commands.
# Exit code 0 = all checks pass, non-zero = failures found.

ERRORS=0
WARNINGS=0

red()    { printf "\033[31m%s\033[0m\n" "$1"; }
yellow() { printf "\033[33m%s\033[0m\n" "$1"; }
green()  { printf "\033[32m%s\033[0m\n" "$1"; }

fail() { red "  FAIL: $1"; ERRORS=$((ERRORS + 1)); }
warn() { yellow "  WARN: $1"; WARNINGS=$((WARNINGS + 1)); }
pass() { green "  OK: $1"; }

echo "=== Harness Demo Validation ==="
echo ""

# --- Load .env if present ---
if [ -f ".env" ]; then
  set -a; source .env; set +a
else
  fail ".env file not found — run scripts/setup.sh first"
  echo ""
  echo "Results: $ERRORS error(s), $WARNINGS warning(s)"
  exit 1
fi

# ============================================================
# 1. SERVICE YAML CHECKS
# ============================================================
echo "--- Service YAML ---"
SERVICE_YAML=".harness/service/k8s-helm.yaml"
if [ -f "$SERVICE_YAML" ]; then
  RENDERED=$(envsubst < "$SERVICE_YAML" 2>/dev/null || cat "$SERVICE_YAML")

  if echo "$RENDERED" | grep -qi "chartName"; then
    fail "Service contains 'chartName' — not allowed with HarnessCode store type"
  else
    pass "No chartName field"
  fi

  if echo "$RENDERED" | grep -qi "subChartName"; then
    fail "Service contains 'subChartName' — not allowed with HarnessCode store type"
  else
    pass "No subChartName field"
  fi

  if echo "$RENDERED" | grep -qi "chartVersion"; then
    fail "Service contains 'chartVersion' — not allowed with HarnessCode store type"
  else
    pass "No chartVersion field"
  fi

  if echo "$RENDERED" | grep -q "store:" && echo "$RENDERED" | grep -q "HarnessCode"; then
    if echo "$RENDERED" | grep -q "folderPath:"; then
      pass "Uses folderPath (correct for HarnessCode)"
    elif echo "$RENDERED" | grep -q "paths:"; then
      fail "Uses 'paths' instead of 'folderPath' — HarnessCode requires folderPath"
    fi
  fi

  if echo "$RENDERED" | grep -q "imagePath:" && echo "$RENDERED" | grep -q "tag:"; then
    pass "Artifact source has both imagePath and tag"
    # Check imagePath doesn't include the registry hostname (connector already has it)
    IMG_PATH=$(echo "$RENDERED" | grep "imagePath:" | head -1 | awk '{print $2}')
    if echo "$IMG_PATH" | grep -qE "^[^/]+\.[^/]+/"; then
      fail "Service imagePath includes a registry hostname — must be relative to the connector URL. Use \${IMAGE_PATH} not \${IMAGE_REPO}"
    else
      pass "Service imagePath is relative (no hostname)"
    fi
  else
    fail "Artifact source missing imagePath or tag — deploy will fail"
  fi
else
  warn "Service template not found at $SERVICE_YAML"
fi
echo ""

# ============================================================
# 2. CONNECTOR YAML CHECKS
# ============================================================
echo "--- Connector YAML ---"
for CONN_FILE in .harness/connectors/*.yaml; do
  [ -f "$CONN_FILE" ] || continue
  CONN_NAME=$(basename "$CONN_FILE")
  RENDERED=$(envsubst < "$CONN_FILE" 2>/dev/null || cat "$CONN_FILE")

  # No connector: wrapper
  if echo "$RENDERED" | head -1 | grep -q "^connector:"; then
    fail "$CONN_NAME: has 'connector:' wrapper — CLI requires flat format"
  else
    pass "$CONN_NAME: flat format"
  fi

  # Must have org and project identifiers
  if echo "$RENDERED" | grep -q "orgIdentifier:" && echo "$RENDERED" | grep -q "projectIdentifier:"; then
    pass "$CONN_NAME: has org/project identifiers"
  else
    fail "$CONN_NAME: missing orgIdentifier or projectIdentifier — will be created at account level"
  fi
done

# Check harness-code connector URL uses original-case account ID
HCODE_YAML=".harness/connectors/harness-code.yaml"
if [ -f "$HCODE_YAML" ]; then
  RENDERED=$(envsubst < "$HCODE_YAML" 2>/dev/null || cat "$HCODE_YAML")
  if echo "$RENDERED" | grep -q "gitprod4.harness.io"; then
    URL_LINE=$(echo "$RENDERED" | grep "gitprod4.harness.io")
    # Check if URL contains the lowercase account ID (wrong) vs original
    if [ -n "${ACCOUNT_ID_ORIG:-}" ] && [ -n "${ACCOUNT_ID:-}" ] && [ "$ACCOUNT_ID_ORIG" != "$ACCOUNT_ID" ]; then
      if echo "$URL_LINE" | grep -q "$ACCOUNT_ID_ORIG"; then
        pass "harness-code: URL uses original-case account ID"
      elif echo "$URL_LINE" | grep -q "$ACCOUNT_ID"; then
        fail "harness-code: URL uses lowercase account ID — gitprod4.harness.io is case-sensitive, use ACCOUNT_ID_ORIG"
      fi
    fi
  fi
fi
echo ""

# ============================================================
# 3. PIPELINE YAML CHECKS
# ============================================================
echo "--- Pipeline YAML ---"
# Check the templated pipeline first, fall back to monolithic
if [ -f "pipelines/deploy-templated.yaml" ]; then
  PIPELINE_YAML="pipelines/deploy-templated.yaml"
elif [ -f "pipelines/deploy.yaml" ]; then
  PIPELINE_YAML="pipelines/deploy.yaml"
else
  PIPELINE_YAML=""
fi
if [ -n "$PIPELINE_YAML" ] && [ -f "$PIPELINE_YAML" ]; then
  pass "Using pipeline: $PIPELINE_YAML"
  RENDERED=$(envsubst < "$PIPELINE_YAML" 2>/dev/null || cat "$PIPELINE_YAML")

  # No codebase.shortCommitSha in tags
  if echo "$RENDERED" | grep -q "codebase.shortCommitSha"; then
    fail "Pipeline uses <+codebase.shortCommitSha> for tags — resolves to null on manual runs. Use <+pipeline.sequenceId>"
  else
    pass "No codebase.shortCommitSha in tags"
  fi

  # Run steps have connectorRef
  RUN_STEP_COUNT=$(echo "$RENDERED" | grep -c "type: Run" || true)
  if [ "$RUN_STEP_COUNT" -gt 0 ]; then
    # For each Run step, check the spec block has connectorRef
    RUN_MISSING=false
    STAGE_STARTS=$(echo "$RENDERED" | grep -n -- "- stage:" | cut -d: -f1)
    while IFS= read -r line_num; do
      # Harness Cloud stages run steps on a hosted VM, so no image or connectorRef is needed
      STAGE_START=$(echo "$STAGE_STARTS" | awk -v n="$line_num" '$1 <= n' | tail -1)
      STAGE_END=$(echo "$STAGE_STARTS" | awk -v n="$line_num" '$1 > n' | head -1)
      STAGE_BLOCK=$(echo "$RENDERED" | sed -n "${STAGE_START},${STAGE_END:-\$}p")
      if echo "$STAGE_BLOCK" | grep -A1 "runtime:" | grep -q "type: Cloud"; then
        continue
      fi
      # Check the 10 lines after "type: Run" for connectorRef
      BLOCK=$(echo "$RENDERED" | tail -n +"$line_num" | head -10)
      if ! echo "$BLOCK" | grep -q "connectorRef:"; then
        RUN_MISSING=true
      fi
    done <<< "$(echo "$RENDERED" | grep -n "type: Run" | cut -d: -f1)"
    if $RUN_MISSING; then
      fail "Run step missing connectorRef — required on K8s infrastructure"
    else
      pass "Run steps have connectorRef"
    fi
  else
    pass "No Run steps to check"
  fi

  # BuildAndPush timeout
  if echo "$RENDERED" | grep -q "org\.demo_build_and_test"; then
    pass "BuildAndPush timeout is 15m (from org template)"
  elif echo "$RENDERED" | grep -A 20 "BuildAndPush" | grep -q "timeout: 15m"; then
    pass "BuildAndPush timeout is 15m"
  elif echo "$RENDERED" | grep -q "BuildAndPush"; then
    TIMEOUT=$(echo "$RENDERED" | grep -A 20 "BuildAndPush" | grep "timeout:" | head -1 | awk '{print $2}' || true)
    if [ -z "$TIMEOUT" ]; then
      warn "BuildAndPush has no explicit timeout in pipeline (defaults to template or 10m)"
    else
      warn "BuildAndPush timeout is $TIMEOUT — recommend 15m for cold cache builds"
    fi
  fi

  # Image path lowercase check
  if [[ "${IMAGE_REPO:-}${IMAGE_PATH:-}" =~ [A-Z] ]]; then
    fail "Image repo path contains uppercase characters — Docker/OCI spec requires all lowercase"
  else
    pass "Image paths are lowercase"
  fi

  # Check Run steps don't use account.harnessImage
  if echo "$RENDERED" | grep -q "account\.harnessImage"; then
    fail "Pipeline uses account.harnessImage — only mirrors Harness images, not golang/node. Use docker_hub_public"
  else
    pass "No account.harnessImage references"
  fi

  # Check Run steps don't use harness_artifact_registry for pulls
  RUN_SECTIONS=$(echo "$RENDERED" | grep -A4 "type: Run" | grep "connectorRef:" | awk '{print $2}' || true)
  if [ -n "$RUN_SECTIONS" ] && echo "$RUN_SECTIONS" | grep -q "harness_artifact_registry"; then
    fail "Run step uses harness_artifact_registry — that's for pushing only. Use docker_hub_public for pulling"
  else
    pass "Run steps use correct connector for pulling"
  fi

  RESOLVED_YAML="pipelines/java-demo.yaml"
  if [ "$PIPELINE_YAML" = "pipelines/deploy-templated.yaml" ] && [ -f "$RESOLVED_YAML" ]; then
    # Only ${UPPER_CASE} vars: plain envsubst would also blank shell vars like $SVC_URL in scripts
    TEMPLATE_VARS=$(grep -oE '\$\{[A-Z0-9_]+\}' "$PIPELINE_YAML" | sort -u | tr '\n' ' ')
    SYNC_DIFF=$(diff <(envsubst "$TEMPLATE_VARS" < "$PIPELINE_YAML" | sed '/^\s*$/d') <(sed '/^\s*$/d' "$RESOLVED_YAML") || true)
    if [ -z "$SYNC_DIFF" ]; then
      pass "$RESOLVED_YAML matches $PIPELINE_YAML rendered with .env"
    else
      fail "$RESOLVED_YAML has drifted from $PIPELINE_YAML rendered with .env (< templated, > resolved):"
      echo "$SYNC_DIFF" | sed 's/^/        /'
    fi
  fi
else
  fail "No pipeline YAML found (checked pipelines/deploy-templated.yaml and pipelines/deploy.yaml)"
fi
echo ""

# ============================================================
# 4. INFRASTRUCTURE YAML CHECKS
# ============================================================
echo "--- Infrastructure YAML ---"
INFRA_YAML=".harness/infrastructure/k8s-demo.yaml"
if [ -f "$INFRA_YAML" ]; then
  RENDERED=$(envsubst < "$INFRA_YAML" 2>/dev/null || cat "$INFRA_YAML")

  # Must have infrastructureDefinition: wrapper
  if echo "$RENDERED" | head -1 | grep -q "^infrastructureDefinition:"; then
    pass "Infrastructure has correct wrapper"
  else
    fail "Infrastructure YAML missing 'infrastructureDefinition:' wrapper"
  fi

  # Must have namespace
  if echo "$RENDERED" | grep -q "namespace:"; then
    NS=$(echo "$RENDERED" | grep "namespace:" | head -1 | awk '{print $2}')
    if [ "$NS" = "default" ] || [ "$NS" = "harness-delegate" ] || [ "$NS" = "harness-delegate-ng" ]; then
      fail "Infrastructure uses shared namespace '$NS' — each demo needs its own namespace"
    else
      pass "Infrastructure uses dedicated namespace: $NS"
    fi
  fi
else
  warn "Infrastructure template not found at $INFRA_YAML"
fi
echo ""

# ============================================================
# 5. TRIGGER YAML CHECKS
# ============================================================
echo "--- Trigger YAML ---"
TRIGGER_YAML=".harness/trigger/on-push-main.yaml"
if [ -f "$TRIGGER_YAML" ]; then
  RENDERED=$(envsubst < "$TRIGGER_YAML" 2>/dev/null || cat "$TRIGGER_YAML")

  # Must use type: Harness (not HarnessCode)
  if echo "$RENDERED" | grep -q "type: HarnessCode"; then
    fail "Trigger uses 'type: HarnessCode' — must be 'type: Harness'"
  elif echo "$RENDERED" | grep "spec:" -A2 | grep -q "type: Harness"; then
    pass "Trigger type is Harness (correct)"
  fi

  # Must have payloadConditions
  if echo "$RENDERED" | grep -q "payloadConditions:"; then
    pass "Trigger has payloadConditions"
  else
    fail "Trigger missing payloadConditions — will register but never fire"
  fi
else
  warn "Trigger template not found at $TRIGGER_YAML"
fi
echo ""

# ============================================================
# 6. SCOPE AND IDENTIFIER CHECKS
# ============================================================
echo "--- Scope & Identifier Checks ---"

# Environment identifiers must be exactly 'dev' and 'prod'
ENV_DEV=".harness/environment/dev.yaml"
ENV_PROD=".harness/environment/prod.yaml"
if [ -f "$ENV_DEV" ]; then
  DEV_ID=$(grep "identifier:" "$ENV_DEV" | awk '{print $2}')
  if [ "$DEV_ID" = "dev" ]; then
    pass "Dev environment identifier is 'dev'"
  else
    fail "Dev environment identifier is '$DEV_ID' — must be exactly 'dev'"
  fi
else
  fail "Missing .harness/environment/dev.yaml"
fi
if [ -f "$ENV_PROD" ]; then
  PROD_ID=$(grep "identifier:" "$ENV_PROD" | awk '{print $2}')
  if [ "$PROD_ID" = "prod" ]; then
    pass "Prod environment identifier is 'prod'"
  else
    fail "Prod environment identifier is '$PROD_ID' — must be exactly 'prod' (not 'production', not 'prd')"
  fi
else
  fail "Missing .harness/environment/prod.yaml"
fi

# All entity templates must include orgIdentifier and projectIdentifier
for ENTITY_FILE in .harness/connectors/*.yaml .harness/service/*.yaml .harness/environment/*.yaml .harness/infrastructure/*.yaml .harness/trigger/*.yaml; do
  [ -f "$ENTITY_FILE" ] || continue
  ENAME=$(echo "$ENTITY_FILE" | sed 's|.harness/||')
  if grep -q "orgIdentifier:" "$ENTITY_FILE" && grep -q "projectIdentifier:" "$ENTITY_FILE"; then
    pass "$ENAME: has org/project scope fields"
  else
    fail "$ENAME: missing orgIdentifier or projectIdentifier — entity will be created at WRONG scope"
  fi
done
echo ""

# ============================================================
# 7. PRE-EXECUTION CHECKS
# ============================================================
echo "--- Pre-execution Checks ---"

# App code exists
if [ -d "app" ] && [ "$(ls -A app/ 2>/dev/null | grep -v '.gitkeep')" ]; then
  pass "app/ directory has content"
else
  fail "app/ is empty — copy a starter first (cp -r starters/go/. app/)"
fi

# Helm chart exists
if [ -f "app/helm/demo-app/Chart.yaml" ]; then
  pass "Helm chart exists at app/helm/demo-app/"
else
  fail "Helm chart not found at app/helm/demo-app/Chart.yaml — deploy will fail"
fi

# Code pushed to remote
if git log --oneline origin/main 2>/dev/null | grep -qi "app\|demo\|initial" ; then
  pass "Code appears to be pushed to origin/main"
else
  warn "Cannot verify code is pushed — run 'git push origin main' before executing pipeline"
fi

# Check .env has both account ID variants
if [ -n "${ACCOUNT_ID_ORIG:-}" ] && [ -n "${ACCOUNT_ID:-}" ]; then
  if [ "$ACCOUNT_ID_ORIG" != "$ACCOUNT_ID" ]; then
    pass "Both ACCOUNT_ID (lowercase) and ACCOUNT_ID_ORIG (original) are set"
  else
    warn "ACCOUNT_ID and ACCOUNT_ID_ORIG are identical — if account has uppercase chars, git URLs will break"
  fi
else
  fail "Missing ACCOUNT_ID or ACCOUNT_ID_ORIG in .env"
fi

echo ""

# ============================================================
# RESULTS
# ============================================================
echo "=== Results ==="
if [ $ERRORS -eq 0 ]; then
  green "All checks passed! ($WARNINGS warning(s))"
  echo "Safe to run: harness create commands and execute pipeline."
  exit 0
else
  red "$ERRORS error(s), $WARNINGS warning(s)"
  echo ""
  echo "Fix the errors above before applying to Harness."
  echo "Each error above has caused pipeline failures in past rounds."
  exit 1
fi
