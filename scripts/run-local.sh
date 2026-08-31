#!/usr/bin/env bash
set -euo pipefail

APP_DIR="${1:-app}"

if [ ! -f "$APP_DIR/cmd/server/main.go" ] && [ ! -f "$APP_DIR/main.go" ]; then
  echo "ERROR: No app found in $APP_DIR/"
  echo "Did you copy a starter?  cp -r starters/go/. app/"
  exit 1
fi

echo "Running app from $APP_DIR (http://localhost:8080)..."
cd "$APP_DIR"

if [ -f "cmd/server/main.go" ]; then
  go run ./cmd/server
elif [ -f "main.go" ]; then
  go run .
fi
