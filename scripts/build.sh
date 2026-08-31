#!/usr/bin/env bash
set -euo pipefail

APP_DIR="${1:-app}"
IMAGE_NAME="${IMAGE_NAME:-demo-app}"
IMAGE_TAG="${IMAGE_TAG:-latest}"

if [ ! -f "$APP_DIR/Dockerfile" ]; then
  echo "ERROR: No Dockerfile found in $APP_DIR/"
  echo "Did you copy a starter?  cp -r starters/go/. app/"
  exit 1
fi

echo "Building $IMAGE_NAME:$IMAGE_TAG from $APP_DIR..."
docker build -t "$IMAGE_NAME:$IMAGE_TAG" "$APP_DIR"

echo "Done. Image: $IMAGE_NAME:$IMAGE_TAG"
