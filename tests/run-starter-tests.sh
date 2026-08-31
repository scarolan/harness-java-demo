#!/usr/bin/env bash
set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
FAILED=0
PASSED=0
SKIPPED=0

run_go() {
  if ! command -v go >/dev/null 2>&1; then
    echo "[SKIP] go runtime not found"
    ((SKIPPED++)) || true
    return
  fi
  echo "==> Running Go tests..."
  if (cd "$REPO_ROOT/starters/go" && go test ./...); then
    echo "[PASS] Go"
    ((PASSED++)) || true
  else
    echo "[FAIL] Go"
    ((FAILED++)) || true
  fi
}

run_python() {
  if ! command -v python3 >/dev/null 2>&1; then
    echo "[SKIP] python3 runtime not found"
    ((SKIPPED++)) || true
    return
  fi
  echo "==> Running Python tests..."
  local venv_dir
  venv_dir="$(mktemp -d)"
  if (
    python3 -m venv "$venv_dir" &&
    "$venv_dir/bin/pip" install -q flask pytest &&
    cd "$REPO_ROOT/starters/python" &&
    "$venv_dir/bin/pytest" test_app.py -q
  ); then
    echo "[PASS] Python"
    ((PASSED++)) || true
  else
    echo "[FAIL] Python"
    ((FAILED++)) || true
  fi
  rm -rf "$venv_dir"
}

run_nodejs() {
  if ! command -v node >/dev/null 2>&1 || ! command -v npm >/dev/null 2>&1; then
    echo "[SKIP] node/npm runtime not found"
    ((SKIPPED++)) || true
    return
  fi
  echo "==> Running Node.js tests..."
  if (cd "$REPO_ROOT/starters/nodejs" && npm install --silent && node --test test_app.js); then
    echo "[PASS] Node.js"
    ((PASSED++)) || true
  else
    echo "[FAIL] Node.js"
    ((FAILED++)) || true
  fi
}

run_dotnet() {
  if ! command -v dotnet >/dev/null 2>&1; then
    echo "[SKIP] dotnet runtime not found"
    ((SKIPPED++)) || true
    return
  fi
  echo "==> Running .NET tests..."
  if (cd "$REPO_ROOT/starters/dotnet" && dotnet test Tests/DemoApp.Tests.csproj --verbosity quiet); then
    echo "[PASS] .NET"
    ((PASSED++)) || true
  else
    echo "[FAIL] .NET"
    ((FAILED++)) || true
  fi
}

run_java() {
  if ! command -v mvn >/dev/null 2>&1; then
    echo "[SKIP] mvn (Maven) not found"
    ((SKIPPED++)) || true
    return
  fi
  echo "==> Running Java tests..."
  if (cd "$REPO_ROOT/starters/java" && mvn test -q); then
    echo "[PASS] Java"
    ((PASSED++)) || true
  else
    echo "[FAIL] Java"
    ((FAILED++)) || true
  fi
}

echo "=== Starter Unit Tests ==="
echo ""
run_go
echo ""
run_python
echo ""
run_nodejs
echo ""
run_dotnet
echo ""
run_java
echo ""
echo "=== Summary: $PASSED passed, $FAILED failed, $SKIPPED skipped ==="
[ "$FAILED" -eq 0 ]
