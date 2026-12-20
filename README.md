# Java CI/CD Demo

This demo illustrates a complete end-to-end CI/CD workflow for a Java (Maven) application on Kubernetes using Harness.
It showcases automated builds, containerization using Kaniko, multi-environment deployments (`dev` and `prod`), 
smoke testing, and human-in-the-loop approvals.

## What's included

- **Java application**: Basic Java app configured with Maven and Javalin.
- **Dockerfile**: Optimized multi-stage build using `eclipse-temurin:21`.
- **Harness CI/CD Pipeline**:
  - `Build and Test`: Compiles and tests via Maven, builds container image, and pushes to Harness Artifact Registry.
  - `Security Scans`: Groups Grype and Semgrep in one stage, in parallel with Supply Chain.
  - `Supply Chain`: Generates a cosign-attested SPDX SBOM with Syft and cosign-signed SLSA provenance for the image digest, uploads JaCoCo coverage even on build-cache hits, and publishes a useful execution annotation.
  - `Sign and Verify Release`: Cosign-signs the image by digest, then verifies its signature and SLSA provenance before dev.
  - `Verify Release for Dev` / `Verify Release for Prod`: Verify the digest's cosign signature and SLSA provenance and stop the pipeline before each deploy if either fails.
  - `Deploy to Dev`: Runs the native canary, HTTP checks, parallel Prometheus and AI Verify, promotion, smoke test, and the dev-only Resilience probe.
  - `Approve for Production`: Pauses for a manual human approval before proceeding.
  - `Deploy to Prod`: Rolls out to the `prod` namespace after approval.

## Requirements
- Rancher Desktop / k3s running locally
- Docker runtime
- Authenticated Harness CLI (`harness`)

## Reproduction Steps

1. **Preflight**: Verify your local tools.
   ```bash
   ./scripts/preflight.sh
   ```
2. **Setup**: Generate your `.env` config file and create k8s namespaces.
   ```bash
   ./scripts/setup.sh
   ```
3. **Deploy Harness Resources**: The provided script and commands apply the pre-built `.harness` definitions to your project.
   ```bash
   set -a; source .env; set +a
   
   envsubst < .harness/connectors/docker-hub-public.yaml | harness create connector --org $ORG_ID --project $PROJECT_ID -f -
   
   envsubst < .harness/service/k8s-helm.yaml | harness create service --org $ORG_ID --project $PROJECT_ID -f -
   
   envsubst < .harness/environment/dev.yaml | harness create environment --org $ORG_ID --project $PROJECT_ID -f -
   envsubst < .harness/environment/prod.yaml | harness create environment --org $ORG_ID --project $PROJECT_ID -f -
   
   envsubst < .harness/infrastructure/k8s-demo.yaml | harness create infrastructure --org $ORG_ID --project $PROJECT_ID -f -
   envsubst < .harness/infrastructure/k8s-prod.yaml | harness create infrastructure --org $ORG_ID --project $PROJECT_ID -f -
   
   ./scripts/apply-pipeline.sh pipelines/deploy-templated.yaml
   
   # web_apps requires a trigger executor. Create each trigger through the V2 API with
   # agent_llm_gateway as executor; trigger YAML alone cannot carry that identity.
   for trigger in on-push-main on-pull-request; do
     envsubst '${ORG_ID} ${PROJECT_ID} ${REPO_NAME}' < .harness/trigger/$trigger.yaml > /tmp/$trigger.yaml
     ~/git_repos/se-account-setup-scdemo/scripts/trigger-executor.sh scdemo "$ORG_ID" "$PROJECT_ID" \
       java_demo "$(echo "$trigger" | tr - _)" agent_llm_gateway /tmp/$trigger.yaml
   done
   ```
4. **Execute**:
   ```bash
   harness execute pipeline java_demo --org acme_corp --project <your-project>
   ```

## Cosmos vulnerability remediation demo

`TALK_TRACK.md` has the **Finding to Verified Fix** demo: Cosmos remediates a confirmed
Commons Text finding, Harness verifies the PR, and Sean controls publication, merge, and
production approval.

For the weekly reset, use the helper and follow its next-step message:

```bash
scripts/reset-cosmos-demo.py --status  # read-only: current state and what to do next
scripts/reset-cosmos-demo.py           # create only the next required PR
```

After a completed demo, the first run creates a green cleanup PR removing Commons Text from
`main`. Merge that PR, then run the helper again to create the fresh vulnerability branch and
its evidence PR. It never merges, pushes to `main`, edits your current checkout, or approves a
pipeline gate.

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
- Triggers on GitHub: a pull request runs the CI stages and reports on the PR; a merge to `main` runs the whole pipeline
- Smoke tests hit `/health` and `/version` after each deploy
- Approval gate blocks production promotion until a human approves

---

## Prerequisites

- Local Kubernetes (Rancher Desktop / k3s recommended)
- Harness delegate running in the cluster (`harness-delegate` namespace)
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
This creates two namespaces (`demo-scarolan` and `demo-scarolan-prod`) and generates your `.env`.
No image pull secret is needed in the cluster: Harness builds one from the `org.harness_artifact_registry`
connector at deploy time (`<+artifacts.primary.imagePullSecret>`).

### Step 2: Create Harness entities
```bash
# 1. Connectors (the Artifact Registry connector, org.harness_artifact_registry, is org-level and
#    comes from harness-account-bootstrap, so there is nothing to create for it here)
envsubst < .harness/connectors/docker-hub-public.yaml | harness create connector --org acme_corp --project web_apps -f -
envsubst < .harness/connectors/harness-code.yaml | harness create connector --org acme_corp --project web_apps -f -

# 2. Service
envsubst < .harness/service/k8s-helm.yaml | harness create service --org acme_corp --project web_apps -f -

# 3. Environments & Infrastructure
envsubst < .harness/environment/dev.yaml | harness create environment --org acme_corp --project web_apps -f -
envsubst < .harness/environment/prod.yaml | harness create environment --org acme_corp --project web_apps -f -
envsubst < .harness/infrastructure/k8s-demo.yaml | harness create infrastructure --org acme_corp --project web_apps -f -
envsubst < .harness/infrastructure/k8s-prod.yaml | harness create infrastructure --org acme_corp --project web_apps -f -

# 4. Pipeline & Webhook Trigger
./scripts/apply-pipeline.sh pipelines/deploy-templated.yaml
envsubst < .harness/trigger/on-push-main.yaml | harness create trigger demo_deploy --org acme_corp --project web_apps -f -
```

### Step 3: Run the pipeline once (warms the cache)
First run takes 8-10 min (kaniko cold cache). After that, runs take 2-3 min.
```bash
cat <<'EOF' | harness execute pipeline demo_deploy --org acme_corp --project web_apps --input-file -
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

## Grafana canary dashboard (optional)

A local Grafana in front of the in-cluster Prometheus, for showing the canary live. It's
presentation only: Harness verifies the canary with AI Verify and its own Prometheus query, and
never reads Grafana.

```bash
./scripts/grafana.sh install   # Helm chart grafana-community/grafana 15.5.0 in namespace grafana
./scripts/grafana.sh open      # port-forward to http://localhost:3000 and open the dashboard
```

The **Java Demo · Canary** dashboard is the home page, and you can view it without logging in.
Pick `java-demo-dev` or `java-demo-prod` under **Environment**. It shows canary and stable pod
counts, the error ratio AI Verify evaluates (it fails at 5%), and requests per second, latency
and pod uptime by track, refreshed every 10 seconds. The dashboard lives in
`observability/grafana/dashboards/java-demo-canary.json`; rerun `install` after you edit it.

The admin password is random and stays in the cluster (secret `grafana-admin`):
`./scripts/grafana.sh password` copies it to the clipboard. `./scripts/grafana.sh uninstall`
removes everything. It needs the Prometheus release in namespace `prometheus`
(`prometheus-server`), the same one the `org.prometheus_local` connector reads.

---

## Teardown

```bash
./scripts/teardown.sh
```

Removes k8s namespaces, Harness entities (read from `.harness/teardown-manifest.yaml`), and local config. Leaves the account clean.
