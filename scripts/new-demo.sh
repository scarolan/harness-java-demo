#!/usr/bin/env bash
set -euo pipefail

# Creates a new demo repo from this template.
# Usage: ./scripts/new-demo.sh <demo-name> [--org acme_corp --project <project>]

# Harness CLI profile in ~/.harness (scdemo = current account). Override with HARNESS_PROFILE=<name>.
export HARNESS_PROFILE="${HARNESS_PROFILE:-scdemo}"

# demo-builder is shared with other SEs and lives in the SE sandbox
TEMPLATE_REPO="https://git.harness.io/EeRjnXTnS4GrLG5VNNJZUw/sandbox/harness_demo_seanc/demo-builder.git"

usage() {
  cat <<EOF
Usage: $0 <demo-name> [options]

Creates a new Harness Code repo from the demo-builder template.

Arguments:
  demo-name       Name for your new demo repo (e.g. acme-k8s-canary)

Options:
  --org           Harness org identifier (default: acme_corp)
  --project       Harness project identifier (default: prompt)
  --dir           Local directory to clone into (default: sibling of this repo)
  --help          Show this help

Prerequisites:
  - Harness CLI authenticated (harness command works)
  - Git configured with credentials for gitprod4.harness.io

Example:
  $0 acme-k8s-canary --project web_apps
EOF
  exit 0
}

# Resolve repo root so DIR is never accidentally inside this repo
REPO_ROOT="$(cd "$(dirname "$0")/.." && pwd)"

# Defaults
ORG="acme_corp"
PROJECT=""
DIR=""
NAME=""

# Parse args
while [[ $# -gt 0 ]]; do
  case $1 in
    --org) ORG="$2"; shift 2;;
    --project) PROJECT="$2"; shift 2;;
    --dir) DIR="$2"; shift 2;;
    --help) usage;;
    -*) echo "Unknown option: $1"; usage;;
    *) NAME="$1"; shift;;
  esac
done

if [ -z "$NAME" ]; then
  echo "ERROR: demo-name is required"
  echo ""
  usage
fi

if [ -z "$PROJECT" ]; then
  echo -n "Harness project identifier: "
  read -r PROJECT
fi

DIR="${DIR:-$(dirname "$REPO_ROOT")/$NAME}"

# Guard: don't create inside the template repo
case "$(cd "$DIR" 2>/dev/null && pwd || echo "$DIR")" in
  "$REPO_ROOT"*) echo "ERROR: target directory ($DIR) is inside the template repo. Use --dir to specify a different location."; exit 1;;
esac

echo "=== Creating new demo: $NAME ==="
echo "  Org:     $ORG"
echo "  Project: $PROJECT"
echo "  Local:   $DIR"
echo ""

# Step 1: Create the repo in Harness Code
echo "Creating repo in Harness Code..."
harness --profile "$HARNESS_PROFILE" create repo "$NAME" --org "$ORG" --project "$PROJECT"

# Step 2: Clone the template locally
echo "Cloning template..."
git clone "$TEMPLATE_REPO" "$DIR"
cd "$DIR"

# Step 3: Reset git history (clean start)
rm -rf .git
git init -b main
git add -A
git commit -m "Initialize demo from demo-builder template"

# Step 4: Point at the new repo and push
NEW_REMOTE="https://gitprod4.harness.io/MmFlOTM0MmQtYTIxOC00Nz/$ORG/$PROJECT/$NAME.git"
git remote add origin "$NEW_REMOTE"
git push -u origin main

echo ""
echo "=== Done ==="
echo ""
echo "Your new demo repo is ready:"
echo "  Local:  $DIR"
echo "  Remote: $NEW_REMOTE"
echo ""
echo "Next steps:"
echo "  cd $DIR"
echo "  # Open Claude Code and start building your demo"
echo "  claude"
