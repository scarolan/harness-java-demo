#!/usr/bin/env bash
set -euo pipefail

# Preflight check — run this before building a demo to verify the environment is ready.
# Exit codes: 0 = all good, 1 = blocking issues found.

# Harness CLI profile in ~/.harness (scdemo = current account). Override with HARNESS_PROFILE=<name>.
export HARNESS_PROFILE="${HARNESS_PROFILE:-scdemo}"

RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[0;33m'
NC='\033[0m'

PASS=0
WARN=0
FAIL=0

pass() { echo -e "  ${GREEN}✓${NC} $1"; PASS=$((PASS + 1)); }
warn() { echo -e "  ${YELLOW}!${NC} $1"; WARN=$((WARN + 1)); }
fail() { echo -e "  ${RED}✗${NC} $1"; FAIL=$((FAIL + 1)); }

echo "=== Demo Builder Preflight Check ==="
echo ""

# --- Required tools ---
echo "Tools:"

for tool in kubectl docker helm harness git; do
  if command -v "$tool" &>/dev/null; then
    pass "$tool"
  else
    fail "$tool not found in PATH"
  fi
done

GO_BIN=$(command -v go 2>/dev/null || echo "${HOME}/.local/go/bin/go")
if [ -x "$GO_BIN" ]; then
  pass "go ($($GO_BIN version | awk '{print $3}'))"
else
  warn "go not installed — needed if using the Go starter"
fi

if command -v tofu &>/dev/null; then
  pass "tofu"
else
  warn "tofu (OpenTofu) not installed — needed only for cloud infra demos"
fi

echo ""

# --- Kubernetes ---
echo "Kubernetes:"

if ! command -v kubectl &>/dev/null; then
  fail "kubectl not installed, skipping cluster checks"
else
  if timeout 5 kubectl cluster-info &>/dev/null 2>&1; then
    pass "cluster reachable"

    # Check for delegate
    DELEGATE_PODS=$(timeout 5 kubectl get pods -n harness-delegate --no-headers 2>/dev/null | grep -c Running || true)
    if [ "$DELEGATE_PODS" -gt 0 ]; then
      pass "harness delegate running ($DELEGATE_PODS pod(s))"
    else
      fail "no running delegate pods in harness-delegate namespace"
    fi

    # Check if we can create resources
    if timeout 5 kubectl auth can-i create deployments --namespace=default &>/dev/null 2>&1; then
      pass "can create deployments"
    else
      fail "insufficient permissions to create deployments"
    fi
  else
    fail "cannot connect to Kubernetes cluster (timed out or refused)"
    echo ""
    echo -e "    ${YELLOW}Is Rancher Desktop running?${NC}"
    echo "    - Check the tray icon / app status"
    echo "    - Verify k3s is enabled in Rancher Desktop settings"
    echo ""
  fi
fi

echo ""

# --- Docker ---
echo "Container runtime:"

if ! command -v docker &>/dev/null; then
  fail "docker not installed, skipping runtime checks"
else
  if timeout 5 docker info &>/dev/null 2>&1; then
    pass "docker daemon running"
  else
    fail "docker command exists but daemon is not responding (timed out or refused)"
    echo ""
    echo -e "    ${YELLOW}Is Rancher Desktop running?${NC}"
    echo "    - Check the app is started"
    echo "    - The docker socket is provided by Rancher Desktop (moby)"
    echo ""
  fi
fi

echo ""

# --- Harness CLI ---
echo "Harness CLI:"

if ! command -v harness &>/dev/null; then
  fail "harness CLI not installed, skipping auth checks"
else
  # Check if authenticated by trying a simple list command
  if timeout 10 harness --profile "$HARNESS_PROFILE" list project --org acme_corp --json &>/dev/null 2>&1; then
    pass "authenticated and can list projects"
  else
    fail "harness CLI not authenticated or cannot reach Harness SaaS"
    echo ""
    echo -e "    ${YELLOW}Try:${NC} harness login"
    echo ""
  fi

  # Check for harness_code_pat secret (needed for connectors)
  if [ -f ".env" ]; then
    set -a; source .env; set +a
    PROJECT="${PROJECT_ID:-}"
    ORG="${ORG_ID:-acme_corp}"
    if [ -n "$PROJECT" ]; then
      if timeout 10 harness --profile "$HARNESS_PROFILE" get secret harness_code_pat --org "$ORG" --project "$PROJECT" &>/dev/null 2>&1; then
        pass "harness_code_pat secret exists"
      else
        warn "harness_code_pat secret not found in $ORG/$PROJECT — needed for connectors"
      fi
    fi
  fi

  # Check org-level stage templates
  if [ -f ".env" ] && [ -f "scripts/check-templates.sh" ]; then
    if ./scripts/check-templates.sh &>/dev/null 2>&1; then
      pass "org-level stage templates present"
    else
      fail "required stage templates missing from org — they come from harness-account-bootstrap (terraform apply there)"
    fi
  fi
fi

echo ""

# --- Summary ---
echo "=== Results ==="
echo -e "  ${GREEN}Pass: $PASS${NC}  ${YELLOW}Warn: $WARN${NC}  ${RED}Fail: $FAIL${NC}"
echo ""

if [ "$FAIL" -gt 0 ]; then
  echo -e "${RED}Blocking issues found.${NC} Fix the failures above before building a demo."
  exit 1
else
  if [ "$WARN" -gt 0 ]; then
    echo -e "${YELLOW}Ready with warnings.${NC} You can proceed but some features may not work."
  else
    echo -e "${GREEN}All clear. Ready to build a demo.${NC}"
  fi
  exit 0
fi
