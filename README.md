# Harness CI/CD Demo Builder

Ready-to-run Harness pipeline demos with approval gates, smoke tests, and automatic rollback. Pick a starter app (Go, Java, Node.js, Python, .NET), run setup, demo it.

## Start a new demo

```bash
./scripts/new-demo.sh my-demo-acme
cd my-demo-acme
./scripts/preflight.sh
./scripts/setup.sh
```

That gives you a new repo on Harness Code with your chosen app, pipeline, and all templates. Run `setup.sh` to wire up the k8s namespaces and image pull secrets, then follow "Create Harness entities" below to get the pipeline live.

### Or just let Claude do it

Open Claude Code in the new repo and tell it what you want:

```
claude "Set up a Python demo. Run preflight, setup, create all Harness entities, and run the pipeline."
```

It reads CLAUDE.md and follows the steps. Just tell it which starter (Go, Java, Node.js, Python, .NET). You can also ask it to customize the app for a specific customer or write the talk track.

### Available starters

| Starter | Path | Notes |
|---------|------|-------|
| Go | `starters/go/` | Default. ~7MB scratch image. |
| Java | `starters/java/` | Spring Boot |
| Node.js | `starters/nodejs/` | Express |
| Python | `starters/python/` | Flask |
| .NET | `starters/dotnet/` | ASP.NET Core |

Copy one into `app/`: `cp -r starters/go/. app/` (trailing dot gets hidden files like `.dockerignore`).

---

## What this demo shows a prospect

Teams with no CI/CD who deploy manually, have no approval gates, and ship infrequently because deploys are scary. The pipeline gives them:
- Automatic builds and tests on every push
- Deploy to dev with smoke-test verification
- A human approval gate before production (enforced by policy)
- Same artifact promoted through every environment, no rebuilds

### The pipeline flow

```
┌─────────────────┐      ┌───────────────┐      ┌─────────────────┐      ┌────────────────┐
│ 1. Build & Test │ ───> │ 2. Deploy Dev │ ───> │ 3. Approval Gate│ ───> │ 4. Deploy Prod │
└─────────────────┘      └───────────────┘      └─────────────────┘      └────────────────┘
   - Run unit tests         - Helm Deploy Dev      - Human-in-loop          - Helm Deploy Prod
   - Kaniko Build           - Dev Smoke Test       - Governance gate        - Prod Smoke Test
   - Push to Harness         (/health, /version)     (Harness UI)            (/health, /version)
     Artifact Registry
```

### What's in the pipeline
- Kaniko builds the app into a container image (no Docker daemon needed)
- Pushes to Harness Artifact Registry
- Triggers automatically on push to Harness Code
- Smoke tests hit `/health` and `/version` after each deploy
- Approval gate blocks production promotion until a human approves

---

## Prerequisites

- Local Kubernetes (Rancher Desktop / k3s recommended)
- Harness delegate running in the cluster (`harness-delegate-ng` namespace)
- Harness CLI (`harness`) authenticated
- Go 1.22+ (for running tests locally)

---

## Setup (5 minutes)

### Step 1: Initialize the environment
```bash
# Verify all system prerequisites
./scripts/preflight.sh

# Run the automated setup script
./scripts/setup.sh
```
This creates two namespaces (`demo-scarolan` and `demo-scarolan-prod`), injects image pull secrets for `pkg.harness.io`, and generates your `.env`.

### Step 2: Create Harness entities
```bash
# 1. Connectors
envsubst < .harness/connectors/docker-hub-public.yaml | harness create connector --org sandbox --project harness_demo_seanc -f -
envsubst < .harness/connectors/harness-artifact-registry.yaml | harness create connector --org sandbox --project harness_demo_seanc -f -
envsubst < .harness/connectors/harness-code.yaml | harness create connector --org sandbox --project harness_demo_seanc -f -

# 2. Service
envsubst < .harness/service/k8s-helm.yaml | harness create service --org sandbox --project harness_demo_seanc -f -

# 3. Environments & Infrastructure
envsubst < .harness/environment/dev.yaml | harness create environment --org sandbox --project harness_demo_seanc -f -
envsubst < .harness/environment/prod.yaml | harness create environment --org sandbox --project harness_demo_seanc -f -
envsubst < .harness/infrastructure/k8s-demo.yaml | harness create infrastructure --org sandbox --project harness_demo_seanc -f -
envsubst < .harness/infrastructure/k8s-prod.yaml | harness create infrastructure --org sandbox --project harness_demo_seanc -f -

# 4. Pipeline & Webhook Trigger
./scripts/apply-pipeline.sh pipelines/deploy-templated.yaml
envsubst < .harness/trigger/on-push-main.yaml | harness create trigger demo_deploy --org sandbox --project harness_demo_seanc -f -
```

### Step 3: Run the pipeline once (warms the cache)
First run takes 8-10 min (kaniko cold cache). After that, runs take 2-3 min.
```bash
cat <<'EOF' | harness execute pipeline demo_deploy --org sandbox --project harness_demo_seanc --input-file -
pipeline:
  properties:
    ci:
      codebase:
        build:
          type: branch
          spec:
            branch: main
EOF
```

---

## Running the demo (10 min)

See [TALK_TRACK.md](TALK_TRACK.md) for the full narrative, objection handling, and customization tips.

Quick version:

1. Show the running prod app (`./scripts/port-forward.sh both`, prod is on `:8081`)
2. Make a visible change (bump version in `app/helm/demo-app/values.yaml`), commit, push
3. Switch to Harness UI, show the pipeline triggering automatically
4. Walk through: tests, dev deploy + smoke test, approval gate pause
5. Approve in the UI, watch prod deploy, refresh the app to show the new version

---

## Teardown

```bash
./scripts/teardown.sh
```

Removes k8s namespaces, Harness entities (read from `.harness/teardown-manifest.yaml`), and local config. Leaves the account clean.
