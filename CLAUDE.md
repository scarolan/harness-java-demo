# CLAUDE.md — agent context for the Java Demo

> If you're an AI agent starting a fresh session, read this first.

> **Work in progress (branch `worker-agent-security-analyst`):** stage 3 is being moved from the
> Gemini template to a Harness Worker Agent. Read `docs/HANDOFF-worker-agent.md` before doing anything
> else; parts of this file (stage 3, the AI section, the Gemini secret) are out of date on this branch.

## What this repo is

The **Java Demo** pipeline for the `scdemo` Harness account. It lives in the
`acme_corp` org, `web_apps` project. The pipeline showcases a security-first CI/CD flow:
build a Java app, scan it for vulnerabilities, have AI analyze the findings, deploy through
dev and prod with an approval gate enforced by OPA governance.

This demo is used by **SEs for customer demos** and is being piloted as an **AE-friendly
demo** that account executives can walk through without running pipelines. AEs only need
Pipeline Studio and pre-baked execution results — they never execute pipelines themselves.

## The pipeline

**6 stages**, most backed by org-level stage templates:

| # | Stage | Type | Template | What it does |
|---|-------|------|----------|-------------|
| 1 | Build and Test | CI | `org.demo_build_and_test` v2 | Maven build, Docker push to Harness Artifact Registry, Aqua Trivy scan of the image |
| 2 | Security Scan | SecurityTests | (inline) | Semgrep SAST scan, exports findings as output variables |
| 3 | AI Security Analyst | CI | `org.AI_Security_Analyst` 1.0 | Reads findings from stage 2, calls Gemini API for risk assessment |
| 4 | Deploy to Dev | Deployment | `org.demo_deploy_k8s` v1 | Rolling deploy to `java-demo-dev` namespace + smoke test |
| 5 | Approve for Production | Approval | `org.demo_approval` v1 | Manual approval gate (OPA-enforced — can't be removed) |
| 6 | Deploy to Prod | Deployment | `org.demo_deploy_k8s` v1 | Rolling deploy to `java-demo-prod` namespace + smoke test |

**Pipeline files:**
- `pipelines/java-demo.yaml` — resolved YAML (hardcoded identifiers), what Harness runs
- `pipelines/deploy-templated.yaml` — parameterized version with `${VARIABLES}`, source of truth for templating

Both files must stay in sync. When editing the pipeline, update both.

## AE demo moments

Three key moments the AE can show:

1. **Step catalog** — click "+" in any stage to show the built-in step library
2. **Governance enforcement** — delete the Approve for Production stage and try to run; OPA policy (`require_approval_before_prod`) blocks execution at the account level
3. **AI in the pipeline** — the AI Security Analyst stage (HAL 9000 icon) calls Gemini to analyze SAST findings and produce a risk assessment with severity, business impact, and remediation guidance. The Output tab shows RISK_ASSESSMENT, VERDICT, and FINDINGS_COUNT

AEs walk through Pipeline Studio and completed executions. They do not run pipelines.

## Account and environment

| | Value |
|---|---|
| **Harness URL** | `scdemo.harness.io` |
| **Account ID** | `MmFlOTM0MmQtYTIxOC00Nz` |
| **Org** | `acme_corp` |
| **Project** | `web_apps` |
| **Git host** | `gitprod4.harness.io` (Harness Code) |
| **Harness profile** | `scdemo` in `~/.harness/credentials` |
| **Platform** | macOS on Apple Silicon (the `joshua` repo) |
| **K8s** | Rancher Desktop (k3s, arm64) with the Harness delegate `joshua-delegate` |
| **Container tooling** | Rancher Desktop provides `docker` (via moby). Docker Desktop is NOT installed. |

## Resource scope

This repo follows the bootstrap pattern from `harness-account-bootstrap`:

- **Org-level (managed by bootstrap):** connectors (`org.k8s_local`, `org.harness_artifact_registry`, `org.dockerhub_public`), the `docker` artifact registry, stage templates, secrets, RBAC roles, governance policies
- **Project-level (managed here or via demo setup):** services, environments, infrastructure definitions, pipelines, triggers
- **Do NOT create or modify org-level resources from this repo.** If an org-level template or connector needs changes, do it in `harness-account-bootstrap`.

## Key identifiers

| Entity | Identifier | Scope |
|--------|-----------|-------|
| Pipeline | `java_demo` | project |
| Service | `java_demo` | project |
| Environment (dev) | `dev` | project |
| Environment (prod) | `prod` | project |
| Infra def (dev) | `java_demo_dev_infra` | project |
| Infra def (prod) | `java_demo_prod_infra` | project |
| Connector (k8s) | `org.k8s_local` | org |
| Connector (HAR push/pull) | `org.harness_artifact_registry` | org |
| Connector (DockerHub public pulls) | `org.dockerhub_public` | org |
| Artifact registry (Docker) | `docker` | org |
| Template (build) | `org.demo_build_and_test` v1 | org |
| Template (deploy) | `org.demo_deploy_k8s` v1 | org |
| Template (approval) | `org.demo_approval` v1 | org |
| Template (AI analyst) | `org.AI_Security_Analyst` 1.0 | org |
| Secret (Gemini API key) | `gemini_api_key_seanc` | project |

**Container images go to Harness Artifact Registry**: `scdemo.harness.io/oci/docker/harness-java-demo`
(the org-level `docker` registry).

- The Docker host is the account's vanity host, with `oci` where the account ID would be. `pkg.harness.io`
  rejects this account with "license not found".
- The service's `imagePath` is relative to the connector URL (`https://scdemo.harness.io`):
  `oci/docker/harness-java-demo`. The Build and Push `repo` and the Helm `image.repository` use the full path.
- Harness creates the pod pull secret at deploy time from `<+artifacts.primary.imagePullSecret>` (the
  `dockercfg` value in the service's values override). Nothing needs to exist in the cluster beforehand.

## Pipeline storage: REMOTE on Harness Code

The pipeline is stored as **REMOTE** in this Harness Code repo (`harness_java_demo`).
Harness reads `pipelines/java-demo.yaml` from git at execution time.

### Known bug: 80scm error

The Harness Code internal API has a URL construction bug where port `80` and path `/scm`
get concatenated as `:80scm`, causing all UI saves to fail with:

```
parse "http://code-api.harness.svc.cluster.local:80scm/..." invalid port
```

**Workaround:** Never save pipeline changes through the UI. Edit locally and `git push`.
The pipeline picks up changes from git on the next execution. This bug is filed with
Harness engineering.

## How to make pipeline changes

1. Edit `pipelines/java-demo.yaml` (resolved) and `pipelines/deploy-templated.yaml` (templated)
2. Keep both files in sync: `./scripts/validate.sh` renders the templated file with `.env` and fails,
   showing the diff, if it doesn't match `java-demo.yaml`
3. `git add`, `git commit`, `git push` — the remote is Harness Code at gitprod4.harness.io
4. The pipeline automatically picks up the new YAML on next run
5. Do NOT try to save via the Harness UI (80scm bug)

## How to run the pipeline

```bash
# Manual execution with branch input
cat <<'EOF' | harness execute pipeline java_demo --org acme_corp --project web_apps --input-file -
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

**First run after code changes takes ~4-5 minutes** (Build and Test + Security Scan + AI
stage + Deploy). The AI Security Analyst stage adds ~60-90 seconds (pod startup + Gemini
API call). Subsequent runs are faster with warm caches.

## AI Security Analyst details

The AI stage is an org-level template (`org.AI_Security_Analyst` version `1.0`). It:

1. Receives findings from Security Scan stage via cross-stage output variables:
   - `FINDINGS_SUMMARY` — pipe-delimited findings from Semgrep
   - `FINDINGS_COUNT` — number of issues found
2. Calls **Google Gemini** (`gemini-flash-latest`) via the OpenAI-compatible endpoint
3. Uses the `gemini_api_key_seanc` project secret for auth
4. Produces output variables visible in the Output tab:
   - `RISK_ASSESSMENT` — full AI analysis
   - `VERDICT` — PASS / WARN / FAIL
   - `FINDINGS_COUNT` — passed through from scan

The template has everything hardcoded (no runtime inputs needed). If the Gemini API key
expires or changes, update the `gemini_api_key_seanc` secret in the Harness UI.

## OPA governance

The `require_approval_before_prod` policy is enforced at the **account level** with
severity `error` and action `onrun`. Any pipeline in the account that deploys to a `prod`
environment without an Approval stage earlier in the pipeline is blocked from executing.

This is a key AE demo moment: delete the Approve for Production stage, try to run, and
the platform rejects it.

## Directory layout

| Path | Purpose |
|------|---------|
| `app/` | Java application (Javalin framework, Maven build) |
| `app/helm/` | Helm chart for K8s deployment |
| `pipelines/` | Pipeline YAML (resolved + templated versions) |
| `pipelines/java-demo.yaml` | Resolved pipeline — what Harness runs |
| `pipelines/deploy-templated.yaml` | Parameterized source of truth |
| `.harness/` | Harness entity templates (from demo-builder, some now superseded by org-level resources) |
| `.harness/policies/` | OPA Rego policy files |
| `.semgrep.yml` | Semgrep rules for the Security Scan stage |
| `scripts/` | Setup, teardown, and helper scripts |
| `TALK_TRACK.md` | Demo narrative for SEs |
| `starters/` | Starter app templates (inherited from demo-builder, not actively used) |

## Conventions

- **Git provider is Harness Code.** Do not suggest GitHub, GitLab, or any external host.
- **Never commit secrets.** Credentials go in Harness secrets or `~/.harness/credentials`.
- **Keep the app simple.** The pipeline is the star, not the application.
- **Two pipeline files, always in sync.** `java-demo.yaml` is what runs. `deploy-templated.yaml` is the parameterized source of truth.

## DO

- Edit pipeline YAML locally and push via git (workaround for 80scm bug)
- Keep both pipeline files in sync when making changes
- Test pipeline changes by running an execution and verifying all 6 stages
- Preserve the AE demo moments (step catalog, governance, AI analysis)
- Use org-level resources (connectors, templates) — don't recreate them at project level

## DON'T

- Don't save pipeline changes through the Harness UI (80scm bug)
- Don't create or modify org-level resources from this repo — that's `harness-account-bootstrap`
- Don't remove the Approval stage from the committed pipeline (OPA enforces it)
- Don't change org-level template identifiers or version labels without checking `harness-account-bootstrap`
- Don't commit secrets, tokens, or credentials
- Don't break the cross-stage variable passing between Security Scan and AI Security Analyst

## Harness CLI and API (scdemo)

This repo's Harness entities live in the **scdemo** account (`scdemo.harness.io`, account
`MmFlOTM0MmQtYTIxOC00Nz`, org `acme_corp`).

- **Always pass `--profile scdemo` to the `harness` CLI**, for example
  `harness --profile scdemo list pipeline --org acme_corp --project web_apps`. The CLI ignores
  `HARNESS_PROFILE`, and without the flag it uses the `default` profile, the shared SE sandbox.
- **For API calls, read the PAT from the `[scdemo]` section of `~/.harness/credentials`**
  (the value is quoted). The `HARNESS_PAT` and `HARNESS_API_KEY` that `~/.config/secrets.env`
  exports belong to the sandbox and won't authenticate against scdemo.
