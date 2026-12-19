# CLAUDE.md — agent context for the Java Demo

> If you're an AI agent starting a fresh session, read this first.

## What this repo is

The **Java Demo** pipeline for the `scdemo` Harness account. It lives in the
`acme_corp` org, `web_apps` project. The pipeline showcases a security-first CI/CD flow:
build a Java app, scan it for vulnerabilities, have AI analyze the findings, deploy through
dev and prod with an approval gate enforced by OPA governance.

This demo is used by **SEs for customer demos** and is being piloted as an **AE-friendly
demo** that account executives can walk through without running pipelines. AEs only need
Pipeline Studio and pre-baked execution results — they never execute pipelines themselves.

## The pipeline

**12 stages**, most backed by org-level stage templates:

| # | Stage | Type | Template | What it does |
|---|-------|------|----------|-------------|
| 1 | Build and Test | CI | `org.demo_build_and_test` v3 (Harness Cloud Arm64) | Maven build with Test, Build and Cache Intelligence, Docker push to HAR, Aqua Trivy critical-severity gate |
| 2 | Grype Scan | SecurityTests | None | Grype scans the same image without failing the build, giving STO overlapping evidence for grouping and de-duplication |
| 3 | Supply Chain | CI | None (Harness Cloud Arm64) | Generates and uploads JaCoCo coverage even on Build Intelligence cache hits, generates an SPDX SBOM with Syft and a cosign attestation, generates cosign-signed SLSA provenance for the image digest, and publishes a Markdown execution annotation |
| 4 | Security Scan | SecurityTests | `org.demo_security_scan` v1 | Semgrep SAST scan with `.semgrep.yml`, exports findings as output variables |
| 5 | AI Security Analyst | CI | `org.demo_ai_security_analyst` v1 (Harness Cloud) | Worker Agent `ca_security_analyst` reads the Security Scan findings and returns a risk assessment and verdict |
| 6 | Sign Image | SecurityTests | None | `SscaArtifactSigning` cosign-signs `harness-java-demo@<digest>` with `org.cosign_private_key` and uploads the signature |
| 7 | Verify Release for Dev | Custom | None | Step group on `org.k8s_local`/`harness-ci`: `SscaArtifactVerification` and `SlsaVerification` check the digest with `org.cosign_public_key`; a missing signature or wrong digest fails the stage and stops the deploy |
| 8 | Deploy to Dev | Deployment | `org.demo_deploy_k8s` v1 | Rolling deploy to `java-demo-dev` namespace + smoke test |
| 9 | Resilience | Custom | None | Dev-only `ChaosProbe` checks HTTP 200 from `demo-app.java-demo-dev.svc.cluster.local/health`; never targets production | The working setup is in `infra/chaos/`: dedicated `java_demo_chaos_v2` CD and Chaos registrations, namespace-scoped `chaos-runner` RBAC, and an HTTP probe with an explicit `probeId` |
| 10 | Approve for Production | Approval | `org.demo_approval` v1 | Manual approval gate (OPA-enforced — can't be removed); the message shows the AI verdict and summary |
| 11 | Verify Release for Prod | Custom | None | Same signature and provenance checks as stage 7, after approval and before the prod deploy |
| 12 | Deploy to Prod | Deployment | `org.demo_deploy_k8s` v1 | Rolling deploy to `java-demo-prod` namespace + smoke test |

Annotations require the account feature flag `PIPE_HARNESS_ANNOTATIONS`. The pipeline stores the
card with `hcli annotate`, but the execution API returns no annotations until that flag is on.

The execution's Inputs, Artifacts, Commits and Policy Evaluations tabs are populated by the
normal pipeline. The Policy Evaluations API is `pm/api/v1/evaluations`; the older
execution-scoped `policy-evaluation` endpoint returns an empty list for these same runs.

**Pipeline files:**
- `pipelines/java-demo.yaml` — resolved YAML (hardcoded identifiers), what Harness runs
- `pipelines/deploy-templated.yaml` — parameterized version with `${VARIABLES}`, source of truth for templating

Both files must stay in sync. When editing the pipeline, update both.

Both deploy stages override the service's inline `values_override` in `serviceInputs`. It pins the
pods to `image.repository@<digest>` and fills the chart's `release.*` values (environment, image,
digest, commit, built_by, verify step statuses, prod approver, pipeline URL, SBOM name, AI verdict),
which the chart passes to `/api/release-passport` as environment variables. The service reads the
chart from `main`, so chart changes only take effect after they merge.

## AE demo moments

Five key moments the AE can show:

**Pre-baked runs expire from the UI after 30 days.** The execution list only shows the last 30 days.
Older runs still come back from the API, so check in the UI before a demo, and re-run from the demo
branches below when they age out. Current runs (Dec 16–17, 2026):

| Moment | Run | Branch |
|---|---|---|
| Hero run, AI verdict, time saved | #79 `tBTd4o1XQeu1nXcIwiOTMg` | `main` |
| Governance block | #80 `fY7NYTzoSQWf_GaU3HoOPQ` | `demo/no-approval` |
| Failed build, explained | #81 `Bfh1gSVxR-ywHzcCzq2LYA` | `demo/broken-health` |
| Test Intelligence and coverage | #83 `x8gDl4OZQuCB5jrZmAr8MA` | `demo/tests-and-coverage` |

1. **Step catalog** — click "+" in any stage to show the built-in step library
2. **Governance enforcement** — the account OPA policy `require_approval_before_prod` blocks any run that
   deploys to prod without an earlier Approval stage. Branch `demo/no-approval` is `main` minus the
   Approve for Production stage (in both pipeline files). Run the pipeline from it (Run → Git branch
   `demo/no-approval`, codebase branch the same) and it's rejected before any stage starts with "Stage
   'Deploy to Prod' deploys to production but no approval stage precedes it." Run #80 is the pre-baked block, for
   viewers who can't run pipelines. Never merge the branch; rebase it on `main` when the pipeline changes
3. **AI in the pipeline** — the AI Security Analyst stage runs a Harness Worker Agent on the Harness-managed Anthropic connector (no personal API keys). It reads the SAST findings and the flagged source, and produces a risk assessment with severity, business impact, and a code-level fix for each finding. The Output tab shows RISK_ASSESSMENT, VERDICT, FINDINGS_COUNT, and AGENT_COST_USD; the Publish Verdict log has the full analysis. Use run #79: green on all 6 stages, `VERDICT=WARN` with 4 findings, and the approval message shows the verdict
4. **Failed build, explained** — open run #81, the pre-baked failure from the `demo/broken-health` branch, and
   click **Analyze Error**. The Expert Agent reads the Run Tests log and finds
   the cause: `/health` returns `"ok"` but the test expects `"healthy"`. It names `AppTest.java:59` and gives
   both fixes. The branch is `main` plus a one-line change in `App.java`. Keep the assertion message in
   `AppTest.testHealthEndpoint` that prints the response body. Without it the log only says
   `expected: <true> but was: <false>` and the analysis guesses (run #22). The Tests tab shows the failed test
5. **Faster builds, smarter tests, coverage** — run #79 built a commit that was already built (a docs-only
   change), so Build Intelligence restored the Maven build from cache, no tests ran, and the stage shows the time
   saved. Run #83 (`demo/tests-and-coverage`: `main` plus comments in `App.java` and `Uptime.java`) changed only
   `Uptime.java`, so Test Intelligence ran `UptimeTest` and `AppTest` (8 tests) and skipped the other 5. The
   Tests tab shows the skips and the Coverage tab has the report. The test report counts each test twice (16 run,
   10 skipped), so don't quote numbers from it. To get a fresh TI run, commit another harmless change to that
   branch: an unchanged commit is a Build Intelligence cache hit and runs no tests

AEs walk through Pipeline Studio and completed executions. They do not run pipelines.

AE access is Account Viewer on all resources (se-account-setup-scdemo `docs/ae-demo-access.md`).
Viewers can't run pipelines, so for moment 2 they open run #80 instead of running from
`demo/no-approval`. Moments 1 and 4 are untested with viewer-only access.

## Account and environment

| | Value |
|---|---|
| **Harness URL** | `scdemo.harness.io` |
| **Account ID** | `MmFlOTM0MmQtYTIxOC00Nz` |
| **Org** | `acme_corp` |
| **Project** | `web_apps` |
| **Git host** | GitHub, [`scarolan/harness-java-demo`](https://github.com/scarolan/harness-java-demo) (public), through the org connector `org.github`. Moved from Harness Code on 2026-12-17; the Harness Code repo `acme_corp/web_apps/harness_java_demo` is a read-only archive |
| **Harness profile** | `scdemo` in `~/.harness/credentials` |
| **Platform** | macOS on Apple Silicon (the `se-macbook-setup` repo) |
| **K8s** | Rancher Desktop (k3s, arm64) with the Harness delegate `se-delegate` |
| **Container tooling** | Rancher Desktop provides `docker` (via moby). Docker Desktop is NOT installed. |

## Resource scope

This repo follows the platform pattern from `se-account-setup` (scdemo copy: `~/git_repos/se-account-setup-scdemo`; it replaced the retired `harness-account-bootstrap`):

- **Org-level (managed by bootstrap):** connectors (`org.k8s_local`, `org.harness_artifact_registry`, `org.dockerhub_public`), the `docker` artifact registry, stage templates, secrets, RBAC roles, governance policies
- **Project-level (managed here or via demo setup):** services, environments, infrastructure definitions, pipelines, triggers
- **Do NOT create or modify org-level resources from this repo.** If an org-level template or connector needs changes, do it in `se-account-setup`.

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
| Template (build) | `org.demo_build_and_test` v3 | org |
| Template (deploy) | `org.demo_deploy_k8s` v1 | org |
| Template (approval) | `org.demo_approval` v1 | org |
| Template (security scan) | `org.demo_security_scan` v1 | org |
| Template (AI analyst) | `org.demo_ai_security_analyst` v1 | org |
| Worker Agent | `ca_security_analyst` stable (1.0.4) | project |
| LLM connector (managed) | `account.harnessAnthropic` | account |

**Container images go to Harness Artifact Registry**: `scdemo.harness.io/oci/docker/harness-java-demo`
(the org-level `docker` registry).

- The Docker host is the account's vanity host, with `oci` where the account ID would be. `pkg.harness.io`
  rejects this account with "license not found".
- The service's `imagePath` is relative to the connector URL (`https://scdemo.harness.io`):
  `oci/docker/harness-java-demo`. The Build and Push `repo` and the Helm `image.repository` use the full path.
- Harness creates the pod pull secret at deploy time from `<+artifacts.primary.imagePullSecret>` (the
  `dockercfg` value in the service's values override). Nothing needs to exist in the cluster beforehand.

## Pipeline storage: REMOTE on GitHub

The pipeline is stored as **REMOTE** in this GitHub repo (`scarolan/harness-java-demo`, connector
`org.github`). Harness reads `pipelines/java-demo.yaml` from git at execution time. Until 2026-12-17 it
lived in Harness Code, where a URL bug (`:80scm`) broke every UI save; on GitHub a Pipeline Studio save
commits to the repo, so pull before you edit locally.

### Triggers

Both are in `.harness/trigger/` and point at GitHub:

- `on_pull_request`: a PR to `main` (opened, reopened, new commits) runs only the CI stages, Build and Test,
  Security Scan and AI Security Analyst (`stagesToExecute`, which needs `allowStageExecutions: true`), and
  reports the result on the PR. It doesn't deploy.
- `on_push_main`: a merge to `main` runs the whole pipeline. It deploys to dev, then waits at the
  production approval, which times out if nobody approves.

The AI Security Analyst needs a trigger executor. It is `executorInfo` metadata, not YAML:
`PUT /pipeline/api/triggers/<id>/v2` with `{"yaml": ..., "executorInfo": {"uuid":
"agent_llm_gateway", "type": "SERVICE_ACCOUNT", ...}}`. web_apps enforces it
(se-account-setup `agent_llm.tf`). `scripts/trigger-executor.sh` there creates or updates a
trigger with the right metadata; the V1 `harness create trigger` command can't.

## How to make pipeline changes

1. Edit `pipelines/java-demo.yaml` (resolved) and `pipelines/deploy-templated.yaml` (templated)
2. Keep both files in sync: `./scripts/validate.sh` renders the templated file with `.env` and fails,
   showing the diff, if it doesn't match `java-demo.yaml`
3. `git add`, `git commit`, `git push` — `origin` is GitHub (`scarolan/harness-java-demo`); open a PR, and the PR trigger runs the CI stages on it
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

**A full run takes about 7.5 minutes plus the approval wait** with warm caches (run #58, Oct 26).
Build and Test is about 2–3 minutes on Harness Cloud, most of it Initialize and the Trivy scan. The AI
Security Analyst stage is about 2 minutes, almost all of it the agent.

Run the pipeline manually, not from a webhook trigger: on webhook runs the agent fails on turn 1
with `Not logged in` (run #57). The repo's `.ticonfig.yaml` tells Test Intelligence which non-code
files to ignore. Cold runs are slower: on
run #15 the Trivy scan took 5.5 minutes and Harness Cloud's Initialize for stage 3 took 10.

## AI Security Analyst details

Stage 3 uses the org template `org.demo_ai_security_analyst` v1, a CI stage on **Harness Cloud** (Linux/Amd64; the agent image is Amd64 only and
the delegate cluster is arm64) with `cloneCodebase: true`. It:

1. Receives findings from the Security Scan stage (`org.demo_security_scan` v1; the pipeline sets only the
   delegate connector and the STO target name) via cross-stage output variables:
   - `FINDINGS_SUMMARY` — pipe-delimited findings from Semgrep
   - `FINDINGS_COUNT` — number of issues found
2. Writes the findings to `/harness/.agent/output/findings.txt` (`stage_findings` step)
3. Runs the stable version of the Worker Agent `ca_security_analyst` (`security_agent` step, 1.0.4 on run #28) through the
   Harness-managed `account.harnessAnthropic` connector. The agent reads only `findings.txt` and the
   files the findings name, with `max_turns: "25"`
4. Republishes the agent's outputs for the Output tab (`publish_verdict` step):
   - `RISK_ASSESSMENT` — executive summary (the full analysis is in the step log)
   - `VERDICT` — PASS / WARN / FAIL
   - `FINDINGS_COUNT` — findings the agent reviewed
   - `AGENT_COST_USD` — LLM cost of the run (about $0.60)

`main` keeps the ERROR-level `java-html-string-concat` finding on purpose. The agent reads the code,
sees that only server-side values reach the HTML, and returns `VERDICT=WARN` with the fix. FAIL is for
ERROR findings it judges exploitable. Agent details, how to
publish a new version, and gotchas are in `.harness/stages/AI_Security_Analyst/README.md`. The template
is defined in `se-account-setup`. Its only runtime input is `agentName`. The Agent step sets
`llmConnector: account.harnessAnthropic`, which the account policy for Agent steps requires.

## OPA governance

The `require_approval_before_prod` policy is enforced at the **account level** with
severity `error` and action `onrun`. Any pipeline in the account that deploys to a `prod`
environment without an Approval stage earlier in the pipeline is blocked from executing.

This is a key AE demo moment: run from the `demo/no-approval` branch (no Approval stage), and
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
| `.ticonfig.yaml` | Non-code files Test Intelligence ignores (patterns match one directory level) |
| `scripts/` | Setup, teardown, and helper scripts |
| `TALK_TRACK.md` | Demo narrative for SEs |
| `starters/` | Starter app templates (inherited from demo-builder, not actively used) |

## Weekly Cosmos remediation reset

`scripts/reset-cosmos-demo.py` prepares the next Commons Text remediation demo without merging
or deploying. After a completed demo it first creates a green cleanup PR removing Commons Text
from `main`; after Sean merges that, the next invocation recreates the vulnerability branch and
its red evidence PR. `--status` is read-only. The helper uses a temporary worktree and refuses
to overwrite an open fixture or remediation PR.

Run its tests with `python3 -m unittest discover -s scripts -p 'test_*.py'`.

## Conventions

- **Git provider is GitHub** (`scarolan/harness-java-demo`, since 2026-12-17). Pipeline YAML, codebase, the service's Helm chart and the triggers all read it through `org.github`. Don't push to the archived Harness Code repo.
- **Never commit secrets.** Credentials go in Harness secrets or `~/.harness/credentials`.
- **Keep the app simple.** The pipeline is the star, not the application.
- **Two pipeline files, always in sync.** `java-demo.yaml` is what runs. `deploy-templated.yaml` is the parameterized source of truth.

## DO

- Edit pipeline YAML locally and open a PR; keep the resolved and templated files in sync
- Keep both pipeline files in sync when making changes
- Test pipeline changes by running an execution and verifying all 6 stages
- Preserve the AE demo moments (step catalog, governance, AI analysis, failed build explained)
- Use org-level resources (connectors, templates) — don't recreate them at project level

## DON'T

- Don't push pipeline changes directly to `main`; use a PR
- Don't create or modify org-level resources from this repo — that's `se-account-setup`
- Don't remove the Approval stage from the committed pipeline (OPA enforces it)
- Don't change org-level template identifiers or version labels without checking `se-account-setup`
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
