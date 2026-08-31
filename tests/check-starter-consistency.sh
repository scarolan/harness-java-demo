#!/usr/bin/env bash
set -euo pipefail

# Verify all starter apps serve identical web content (same HTML structure,
# same JSON endpoint shapes). Starts each starter locally and compares responses.

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
PIDS=()
TMP_DIR=$(mktemp -d)
FAILED=0

cleanup() {
  for pid in "${PIDS[@]}"; do
    kill "$pid" 2>/dev/null || true
    wait "$pid" 2>/dev/null || true
  done
  rm -rf "$TMP_DIR"
}
trap cleanup EXIT

pass() { echo "  PASS: $1"; }
fail() { echo "  FAIL: $1"; FAILED=1; }

for tool in curl jq; do
  if ! command -v "$tool" &>/dev/null; then
    echo "ERROR: $tool required but not found"; exit 1
  fi
done

wait_for_health() {
  local port=$1
  for i in $(seq 1 10); do
    if curl -sf "http://localhost:${port}/health" >/dev/null 2>&1; then return 0; fi
    sleep 1
  done
  return 1
}

strip_dynamic() {
  sed -E \
    -e 's|<span class="badge">[^<]*</span>|<span class="badge">VERSION</span>|g' \
    -e 's|<div class="value">[^<]*</div>|<div class="value">DYNAMIC</div>|g'
}

echo "=== Starter Consistency Check ==="
echo ""

# Define starters: name, port, start command
NAMES=()
PORTS=()

if command -v go &>/dev/null && [ -d "$REPO_ROOT/starters/go" ]; then
  NAMES+=(go); PORTS+=(8081)
  (cd "$REPO_ROOT/starters/go" && PORT=8081 go run ./cmd/server) >/dev/null 2>&1 &
  PIDS+=($!)
else
  echo "  SKIP: go (runtime or starters/go/ not found)"
fi

if command -v python3 &>/dev/null && [ -d "$REPO_ROOT/starters/python" ]; then
  NAMES+=(python); PORTS+=(8082)
  (cd "$REPO_ROOT/starters/python" && PORT=8082 python3 -c 'from app import app; app.run(host="127.0.0.1", port=8082)') >/dev/null 2>&1 &
  PIDS+=($!)
else
  echo "  SKIP: python (runtime or starters/python/ not found)"
fi

if command -v node &>/dev/null && [ -d "$REPO_ROOT/starters/nodejs" ]; then
  NAMES+=(nodejs); PORTS+=(8083)
  (cd "$REPO_ROOT/starters/nodejs" && PORT=8083 node app.js) >/dev/null 2>&1 &
  PIDS+=($!)
else
  echo "  SKIP: nodejs (runtime or starters/nodejs/ not found)"
fi

if command -v dotnet &>/dev/null && [ -d "$REPO_ROOT/starters/dotnet" ]; then
  NAMES+=(dotnet); PORTS+=(8084)
  (cd "$REPO_ROOT/starters/dotnet" && ASPNETCORE_URLS="http://0.0.0.0:8084" dotnet run --no-launch-profile) >/dev/null 2>&1 &
  PIDS+=($!)
else
  echo "  SKIP: dotnet (runtime or starters/dotnet/ not found)"
fi

if command -v mvn &>/dev/null && [ -d "$REPO_ROOT/starters/java" ]; then
  NAMES+=(java); PORTS+=(8085)
  (cd "$REPO_ROOT/starters/java" && mvn -q package -DskipTests 2>/dev/null && PORT=8085 java -jar target/demo-app-1.0.0.jar) >/dev/null 2>&1 &
  PIDS+=($!)
else
  echo "  SKIP: java (mvn or starters/java/ not found)"
fi

if [ ${#NAMES[@]} -lt 2 ]; then
  echo "Need at least 2 starters to compare. Found: ${#NAMES[@]}"
  exit 0
fi

echo "Starting: ${NAMES[*]}"
echo ""

# Wait for all to be healthy
for i in "${!NAMES[@]}"; do
  if ! wait_for_health "${PORTS[$i]}"; then
    fail "${NAMES[$i]} failed to start on port ${PORTS[$i]}"
    exit 1
  fi
done

# Use first starter as baseline
BASE="${NAMES[0]}"
BASE_PORT="${PORTS[0]}"

curl -sf "http://localhost:${BASE_PORT}/" | strip_dynamic > "$TMP_DIR/base_index.html"
curl -sf "http://localhost:${BASE_PORT}/health" | jq -S 'keys' > "$TMP_DIR/base_health_keys.json"
curl -sf "http://localhost:${BASE_PORT}/version" | jq -S 'keys' > "$TMP_DIR/base_version_keys.json"

echo "--- HTML consistency (GET /) ---"
for i in "${!NAMES[@]}"; do
  [ "$i" -eq 0 ] && continue
  NAME="${NAMES[$i]}"
  PORT="${PORTS[$i]}"

  curl -sf "http://localhost:${PORT}/" | strip_dynamic > "$TMP_DIR/${NAME}_index.html"

  if diff -u "$TMP_DIR/base_index.html" "$TMP_DIR/${NAME}_index.html" > "$TMP_DIR/diff_${NAME}.txt" 2>&1; then
    pass "$BASE vs $NAME — identical HTML structure"
  else
    fail "$BASE vs $NAME — HTML differs:"
    head -20 "$TMP_DIR/diff_${NAME}.txt" | sed 's/^/    /'
  fi
done

echo ""
echo "--- /health JSON shape ---"
for i in "${!NAMES[@]}"; do
  [ "$i" -eq 0 ] && continue
  NAME="${NAMES[$i]}"
  PORT="${PORTS[$i]}"

  curl -sf "http://localhost:${PORT}/health" | jq -S 'keys' > "$TMP_DIR/${NAME}_health_keys.json"

  if diff -q "$TMP_DIR/base_health_keys.json" "$TMP_DIR/${NAME}_health_keys.json" >/dev/null; then
    pass "$BASE vs $NAME — same /health keys"
  else
    fail "$BASE vs $NAME — /health keys differ"
  fi
done

echo ""
echo "--- /version JSON shape ---"
for i in "${!NAMES[@]}"; do
  [ "$i" -eq 0 ] && continue
  NAME="${NAMES[$i]}"
  PORT="${PORTS[$i]}"

  curl -sf "http://localhost:${PORT}/version" | jq -S 'keys' > "$TMP_DIR/${NAME}_version_keys.json"

  if diff -q "$TMP_DIR/base_version_keys.json" "$TMP_DIR/${NAME}_version_keys.json" >/dev/null; then
    pass "$BASE vs $NAME — same /version keys"
  else
    fail "$BASE vs $NAME — /version keys differ"
  fi
done

echo ""
echo "=== Result ==="
if [ "$FAILED" -eq 0 ]; then
  echo "All starters are consistent."
  exit 0
else
  echo "Inconsistencies found — fix before committing."
  exit 1
fi
