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

**6 stages**, most backed by org-level stage templates:

| # | Stage | Type | Template | What it does |
|---|-------|------|----------|-------------|
| 1 | Build and Test | CI | `org.demo_build_and_test` v3 (Harness Cloud Arm64) | Maven build with Test, Build and Cache Intelligence, JaCoCo coverage upload, Docker push to Harness Artifact Registry, Aqua Trivy scan of the image |
| 2 | Security Scan | SecurityTests | `org.demo_security_scan` v1 | Semgrep SAST scan with `.semgrep.yml`, exports findings as output variables |
| 3 | AI Security Analyst | CI | `org.demo_ai_security_analyst` v1 (Harness Cloud) | Worker Agent `ca_security_analyst` reads the stage 2 findings and the flagged code, returns a risk assessment and verdict |
| 4 | Deploy to Dev | Deployment | `org.demo_deploy_k8s` v1 | Rolling deploy to `java-demo-dev` namespace + smoke test |
| 5 | Approve for Production | Approval | `org.demo_approval` v1 | Manual approval gate (OPA-enforced — can't be removed); the message shows the AI verdict and summary |
| 6 | Deploy to Prod | Deployment | `org.demo_deploy_k8s` v1 | Rolling deploy to `java-demo-prod` namespace + smoke test |

**Pipeline files:**
- `pipelines/java-demo.yaml` — resolved YAML (hardcoded identifiers), what Harness runs
- `pipelines/deploy-templated.yaml` — parameterized version with `${VARIABLES}`, source of truth for templating

Both files must stay in sync. When editing the pipeline, update both.

## AE demo moments

Five key moments the AE can show:

1. **Step catalog** — click "+" in any stage to show the built-in step library
2. **Governance enforcement** — delete the Approve for Production stage and try to run; OPA policy (`require_approval_before_prod`) blocks execution at the account level
3. **AI in the pipeline** — the AI Security Analyst stage runs a Harness Worker Agent on the Harness-managed Anthropic connector (no personal API keys). It reads the SAST findings and the flagged source, and produces a risk assessment with severity, business impact, and a code-level fix for each finding. The Output tab shows RISK_ASSESSMENT, VERDICT, FINDINGS_COUNT, and AGENT_COST_USD; the Publish Verdict log has the full analysis. Use run #28 (`XduMaccATbucllxl8KZVzw`), green on all 6 stages with both org templates and agent 1.0.4. It ran from a test branch with the same code as `main`
4. **Failed build, explained** — open run #23 (`OvfsF6O0Q52D1svn8XqhRg`), the pre-baked failure from the
   `demo/broken-health` branch, and click **Analyze Error**. The Expert Agent reads the Run Tests log and finds
   the cause: `/health` returns `"ok"` but the test expects `"healthy"`. It names `AppTest.java:59` and gives
   both fixes. The branch is `main` plus a one-line change in `App.java`. Keep the assertion message in
   `AppTest.testHealthEndpoint` that prints the response body. Without it the log only says
   `expected: <true> but was: <false>` and the analysis guesses (run #22)
5. **Faster builds and coverage** — run #58 (`QBbDFUxBR12LeJbJdRpMJA`) rebuilt a commit with no Java
   change: Build Intelligence restored the Maven build from cache and the stage shows the time saved
   (60 s). Run #59 (`RAgrwGAARWWEJHt-VCdGnA`) added a test, so the tests ran and the Coverage tab
   has the JaCoCo report. Test Intelligence selects the right tests but still runs all of them on
   Harness Cloud (a Harness bug, details in `.harness/stages/demo_build_and_test/README.md`), so
   don't demo test skipping. Both runs are green on all 6 stages

AEs walk through Pipeline Studio and completed executions. They do not run pipelines.

AE access is Account Viewer on all resources (se-account-setup-scdemo `docs/ae-demo-access.md`).
Moment 2 needs pipeline edit as written, and AEs shouldn't get edit. Port the zero-day
`demo/no-approval` branch pattern instead. Moments 1 and 4 are untested with viewer-only access.

## Account and environment

| | Value |
|---|---|
| **Harness URL** | `scdemo.harness.io` |
| **Account ID** | `MmFlOTM0MmQtYTIxOC00Nz` |
| **Org** | `acme_corp` |
| **Project** | `web_apps` |
| **Git host** | `gitprod4.harness.io` (Harness Code) |
| **Harness profile** | `scdemo` in `~/.harness/credentials` |
| **Platform** | macOS on Apple Silicon (the `se-macbook-setup` repo) |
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
is defined in `harness-account-bootstrap`. Its only runtime input is `agentName`. The Agent step sets
`llmConnector: account.harnessAnthropic`, which the account policy for Agent steps requires.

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
| `.ticonfig.yaml` | Non-code files Test Intelligence ignores (patterns match one directory level) |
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
- Preserve the AE demo moments (step catalog, governance, AI analysis, failed build explained)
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
