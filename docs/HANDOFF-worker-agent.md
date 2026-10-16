# Handoff: replace the Gemini AI stage with a Harness Worker Agent

> **Work in progress on branch `worker-agent-security-analyst`.** Written 2026-10-16 at the end of a
> Claude Code session on the old laptop, so the work can continue on the new one. Claude's memory and
> the `/tmp` scratch files from that session stay on the old laptop, so everything you need is in this
> file. **Delete this file (or fold the durable parts into CLAUDE.md) before merging to `main`.** The
> repo is shown in customer demos.

## TL;DR

- **Goal:** stage 3 of the Java Demo ("AI Security Analyst") was a Python Run step that called
  Gemini with a personal API key (`gemini_api_key_seanc`). That is exactly the pattern Harness's new
  agent messaging argues against ("corporate API keys, not personal subscriptions"). We are replacing
  it with a **real Harness Worker Agent** that uses the **Harness-managed Anthropic connector**.
- **Done:** Worker Agents enabled in scdemo, agent `ca_security_analyst@1.0.0` created, the agent
  smoke-tested end to end, and the pipeline stage rewritten on this branch (commit `9c0c255`).
- **Broken:** the first full pipeline run from the branch (run #14, `E37gMJ1bRvKe9k06zxSZkA`, Oct 14) failed in
  stage 3. The agent hit `max_turns: "10"`. It spent turns 4-7 trying to read the Java source, which
  the stage doesn't clone. Stages 1-2 passed; stages 4-6 never ran.
- **Next:** publish agent v1.0.1 with more turns and a prompt fix (decision below), repin the pipeline,
  rerun, verify all 6 stages, update the docs, merge.

## Why we're doing this (big picture)

Sean's scdemo account is meant to roughly track what the shared SE demo environment shows, but
**curated, tested, stable and safe** (the shared SE account is "a dorm room kitchen"). The plan:

1. **Finish the Java demo first** and get it dialed in.
2. Then align `harness-dotnet-demo` (and later a Node.js or Go demo; `harness-golang-demo` already has an
   app but no pipeline) by **promoting shared stages to org templates** in `harness-account-bootstrap`,
   not by copying YAML. As of Oct 14, .NET has only Build/Deploy/Approve/Deploy and lacks the Security
   Scan and AI stages.
3. Mix basic CI/CD with new Harness AI features **without bloat**. Rule: every feature must earn a demo
   moment or it's out.

Context from the Aug 31, 2026 SE enablement call (central and southeast):
- An **expert agent** reasons and advises: the chat grounded in the Knowledge Graph.
- A **worker agent** is "a replacement for bash scripts in pipeline steps": a prompt-based step that runs in the pipeline.
- The differentiator is the **governed orchestration engine**: OPA and governance over agents. Line that lands:
  *"If you can't enforce governance today with humans, how are you gonna do that with agents?"*
- The plan for the shared demo was "one worker agent in every stage". In the shared env repo
  (`harness-demo-app-cd-worker-agents/.harness/e2e_pipeline.yaml`) those agent steps are placeholders that
  run `echo "Hi"`. **Our angle: two real agents beat five fake ones.**
- Harness 3.0 (a UI redesign, October 2026) may change the Pipeline Studio click paths the AE walkthrough
  relies on. Re-check TALK_TRACK.md when it lands.

### Target pipeline shape (agreed direction)

| # | Stage | Change | Demo moment |
|---|---|---|---|
| 1 | Build and Test | (optional later) SBOM and signing | supply chain |
| 2 | Security Scan | keep **inline**: the step catalog "+" moment needs a non-template stage | step catalog |
| 3 | AI Security Analyst | **Worker Agent** (this work) | AI in the pipeline, done properly |
| 4 | Deploy to Dev | none | none |
| 5 | Approve for Production | later: show the agent's VERDICT in the approval message | human in the loop |
| 6 | Deploy to Prod | none | none |

Two more moments that need no new stages (later work):
- **Expert Agent:** open a pre-baked *failed* execution and click **Analyze Error**.
- **Governing the agents:** a second OPA policy that blocks agent steps using a non-approved LLM
  connector or model (see "OPA governance plan" below).

## State in scdemo (as of 2026-10-16)

Account `MmFlOTM0MmQtYTIxOC00Nz` (scdemo.harness.io), **cluster prod-4**, org `acme_corp`, project `web_apps`.

**Feature flags Sean turned on (Oct 14)** in harness0's FFOperations project. prod4 doesn't have Worker
Agents enabled globally:

| Flag | Purpose |
|---|---|
| `ML_ENABLE_AI_AGENTS` | Worker Agents module (AI > Worker Agents). Flag note says "BETA, reach out to Rohan (Gupta, the PM)" |
| `HARNESS_TOKEN_INJECT` | Scoped token for agent steps; required for agent runs |
| `ML_HARNESS_MANAGED_LLM_CONNECTORS` | Creates `account.harnessAnthropic` and `account.harnessOpenAI` |
| `ML_ENABLE_MEMORY`, `ML_ENABLE_AI_DEVOPS`, `ML_ENABLE_CHAT_HISTORY`, `ML_ENABLE_PIPELINE_ERROR_ANALYZER` | Rohan's fix when the **Harness AI** section is missing from Account Settings > Default Settings. These made it appear |

Not enabled (only needed later):
- `PIPE_ENFORCE_TRIGGER_EXECUTOR_IDENTITY`: needed for **webhook-triggered** agent runs, together
  with "Run pipeline as" on the trigger. No triggers are live on `java_demo` today, and manual runs work without it.
- STO remediation agent flags, if we ever demo auto-fix PRs:
  - `AST_AI_AGENTS`, `AST_REMEDIATION_AGENT`, `SCS_AI_REMEDIATION_WORKFLOW`, `PIPE_DYNAMIC_PIPELINES_EXECUTION`
  - plus the account setting "Allow Dynamic Executions for Pipelines", which is `false` now

**Resources:**
- Managed connectors `account.harnessAnthropic` (type Anthropic) and `account.harnessOpenAI` exist.
- **Agent `ca_security_analyst`**, version `1.0.0`, project-scoped. The UI added the `ca_` prefix
  to the name we typed. Definition: see "Agent definition" below.
- **Scratch pipeline `agent_smoke_test`** (inline, tagged `scratch`). Delete it once the real stage
  works: `harness --profile scdemo delete pipeline agent_smoke_test --org acme_corp --project web_apps`.
- `java_demo` executions: #13 (Oct 13) is the last good run from `main` (Gemini stage). #14 is the
  failed branch run.

## What's on this branch

Commit `9c0c255`, "Run the AI Security Analyst as a Harness Worker Agent":
- `pipelines/java-demo.yaml` and `pipelines/deploy-templated.yaml`: the `org.AI_Security_Analyst` template
  ref is replaced by an **inline CI stage on Harness Cloud** (`runtime: Cloud`, Linux/Amd64,
  `cloneCodebase: false`) with three steps:
  1. `stage_findings` (Run): reads `FINDINGS_SUMMARY` and `FINDINGS_COUNT` from `security_scan.run_semgrep` and
     writes them to `/harness/.agent/output/findings.txt` (the agent's shared directory).
  2. `security_agent` (Agent): `agentName: ca_security_analyst@1.0.0`.
  3. `publish_verdict` (Run): reads the agent outputs and republishes `VERDICT`, `RISK_ASSESSMENT`,
     `FINDINGS_COUNT` and `AGENT_COST_USD` as step outputs, so the Output tab stays clean for AEs.
     It also cats `risk_assessment.md` into the log.
- `scripts/validate.sh`: the "Run step missing connectorRef" check now skips stages whose `runtime:` is
  `type: Cloud`. A negative test confirmed it still fails on K8s-stage Run steps.
- Nothing downstream reads the AI stage outputs, so the change is self-contained. The verdict is still
  informational; nothing gates on it.

Why Harness Cloud and not `org.k8s_local`:
- The agent image `harness/harness-ai-agent:latest` is only documented on Amd64.
- Our delegate cluster is arm64 (Rancher Desktop on Apple Silicon).
- The Cloud runtime is proven: the smoke test worked.

Why inline and not a template change: CLAUDE.md says org templates are changed only in
`harness-account-bootstrap`. The plan is to iterate inline here, then promote it to a new org template version.

**Known loss:** the template carried the **HAL 9000 icon**, which CLAUDE.md lists as part of AE
demo moment #3. Inline stages can't have a template icon. Promoting back to an org template (as
`org.AI_Security_Analyst` v2.0, or a new identifier) restores it.

## The failure, and the decision to make

Run #14 agent log (abridged):

```
Turn 1  Read /harness/.agent/output/findings.txt
Turn 4  Read /harness/app/src/main/java/demo/App.java   -> File does not exist (no clone)
Turn 6  Glob **/*.java
Turn 8  Write risk_assessment.md
Turn 10 Write task_output.json  (VERDICT: WARN ...)  -> "Run stopped: reached max_turns limit (10)"
```

The real scan has **4 findings (3 unique, one file)**; the smoke test had 2. The agent tried to read the
flagged source to give better advice, wasted turns, and got cut off while writing its output.

**Pick one for v1.0.1:**
- **A. No source, tighter prompt.** Keep `cloneCodebase: false`. Add to the prompt: "The source code is not
  available. Do not read or search for files other than findings.txt." Set `max_turns: "20"`.
  Cheapest and fastest.
- **B. Give it the code (recommended for the demo).** Set `cloneCodebase: true` on stage 3. Tell the prompt
  it may read only the files named in the findings, under `/harness/app/...`. Set `max_turns: "25"`. Gives
  code-aware remediation ("line 42 does X, change it to Y"), which is a much stronger AI moment. Costs more
  tokens. Untested: cloning from Harness Code on a Cloud stage. It should work through the pipeline's
  `properties.ci.codebase` (`repoName: harness_java_demo`).

Either way, also tighten the verdict rubric. On `main` the agent called the reflected XSS **WARN**, but
the prompt says FAIL for exploitable HIGH/ERROR findings. **The XSS stays on `main` on purpose:**
TALK_TRACK.md depends on it, and the `demo/clean` branch has the `escapeHtml` fix. So expect a
non-PASS verdict on every `main` run.

## Next steps (checklist)

1. **New laptop setup** (see the section below), especially the delegate question.
2. **Publish agent v1.0.1** with the chosen option. Either:
   - UI: AI > Worker Agents > Security Analyst > YAML tab > edit > save as new version, or
   - CLI: `harness --profile scdemo get agent ca_security_analyst --org acme_corp --project web_apps -o yaml > agent.yaml`,
     edit `spec`, then `harness --profile scdemo update agent ca_security_analyst --org acme_corp --project web_apps -f agent.yaml`.
     Unverified whether `update` creates a new version or overwrites 1.0.0. Check `harness get agent`
     afterwards and pin to whatever version results.
3. **Repin both pipeline files** to `ca_security_analyst@<new version>`. Check the inner step name in the
   execution view: it was `ca_security_analyst_1` for 1.0.0, and the `publish_verdict` expressions depend on it.
   If you chose option B, also flip `cloneCodebase: true` in both files. Run `./scripts/validate.sh`.
4. **Commit, push, run from the branch:**
   ```bash
   cat > /tmp/inputs.yaml <<'EOF'
   pipeline:
     properties:
       ci:
         codebase:
           build:
             type: branch
             spec:
               branch: main
   EOF
   harness --profile scdemo execute pipeline java_demo --org acme_corp --project web_apps \
     --branch worker-agent-security-analyst --input-file /tmp/inputs.yaml
   ```
   `--branch` selects which git branch the remote pipeline YAML is read from. The codebase input builds
   `main`'s app code, which is unchanged, so STO baselines stay clean.
5. **Verify all 6 stages.** Stage 3 Output tab shows VERDICT, RISK_ASSESSMENT, FINDINGS_COUNT and AGENT_COST_USD.
   The approval gate pauses the run; approve it so Deploy to Prod runs.
   Expected durations:
   - Build and Test: about 8 min in run #14, mostly the Trivy scan (5m51s, likely a cold cache)
   - AI stage: about 1.5-2 min
6. **Update docs on the branch:**
   - CLAUDE.md:
     - stage table row 3 and AE moment #3 (no more Gemini or HAL icon until promoted)
     - "Key identifiers": drop the Gemini secret, add the agent and managed connector
     - the "AI Security Analyst details" section
     - the run-time note
   - `.harness/stages/AI_Security_Analyst/README.md`: rewrite it for the agent, or move it.
   - TALK_TRACK.md, if the AI moment's wording changes.
7. **Remove this handoff file** (keep any durable notes in CLAUDE.md), then merge to `main` and push.
   The pipeline is REMOTE and reads `main` at execution time. Run once from `main` to produce a clean
   pre-baked execution for AEs.
8. **Clean up:**
   - delete the `agent_smoke_test` pipeline
   - once nothing references the Gemini secret, consider retiring `gemini_api_key_seanc`
     (project secret; the old template in bootstrap still references it, so do that in bootstrap)
9. **Later:**
   - promote the stage to an org template in `harness-account-bootstrap` (restores the HAL icon; reusable for .NET and Node)
   - OPA agent policy
   - Expert Agent moment
   - show VERDICT in the approval message
   - align the dotnet demo

## New laptop setup

- **Harness CLI** plus `~/.harness/credentials` with a `[scdemo]` profile (PAT in quotes). Always pass
  `--profile scdemo`; the CLI ignores `HARNESS_PROFILE`, and the default profile is the shared sandbox.
- **Git access** to `gitprod4.harness.io` (Harness Code). After cloning:
  `git fetch && git checkout worker-agent-security-analyst`.
- **`.env` is gitignored and must be recreated** for `validate.sh`. These are identifiers only, no secrets:
  ```
  ACCOUNT_ID=mmflotm0mmqtytixoc00nz
  ACCOUNT_ID_ORIG=MmFlOTM0MmQtYTIxOC00Nz
  ORG_ID=acme_corp
  PROJECT_ID=web_apps
  REPO_NAME=harness_java_demo
  K8S_CONNECTOR=org.k8s_local
  DOCKER_CONNECTOR=org.harness_artifact_registry
  SERVICE_REF=java_demo
  ENV_REF=dev
  INFRA_DEF=java_demo_dev_infra
  INFRA_DEF_PROD=java_demo_prod_infra
  IMAGE_REPO=scdemo.harness.io/oci/docker/harness-java-demo
  IMAGE_PATH=oci/docker/harness-java-demo
  DEMO_NAMESPACE=java-demo-dev
  PROD_NAMESPACE=java-demo-prod
  ```
- **The delegate is the big one.** Stages 1, 2, 4 and 6 run on `org.k8s_local` through **`joshua-delegate`**, which runs in
  Rancher Desktop (k3s, arm64) **on the old Mac** (see the `joshua` repo). If the old Mac is off or
  asleep, those stages will hang waiting for a delegate. Either keep the old Mac running, or stand up
  Rancher Desktop and the delegate on the new laptop (same delegate name/selector) before running the pipeline.
  Stage 3 runs on Harness Cloud and doesn't need the delegate.
- Claude memory doesn't transfer. This file replaces it for this work.

## Reference

### Agent definition (`ca_security_analyst@1.0.0`, as created)

```yaml
agent:
  uses: harnessAI@1.0.0
  with:
    prompt: |
      You are an application security analyst reviewing SAST findings for a Java web app.
      Read /harness/.agent/output/findings.txt. Each finding is separated by " | ".
      For each finding, give severity, business impact, and a one-line remediation.
      Then decide an overall verdict: FAIL if any HIGH/ERROR finding is exploitable,
      WARN if only medium/low issues, PASS if no findings.
      Write the full analysis to /harness/.agent/output/risk_assessment.md.
      When you finish, output these variables:
      VERDICT with value PASS, WARN, or FAIL;
      RISK_ASSESSMENT with a 3-5 sentence executive summary;
      FINDINGS_COUNT with the number of findings you reviewed.
    connector: account.harnessAnthropic
    max_turns: "10"
```

Other `agent.with` fields:
- `allowed_domains`
- `env`
- `mcp` (a list of MCP connectors, e.g. Harness MCP)
- `workdir` (default `/harness`)
- `image`
- `docker_connector`
- `backend`

Inputs go under `agent.inputs` and are referenced as `<+inputs.name>`. Outputs are declared **in the prompt**
("output a variable X"), not with `output` or `$HARNESS_OUTPUT`.

### Agent step and output expressions

```yaml
- step:
    type: Agent
    name: Security Analyst Agent
    identifier: security_agent
    spec:
      agentName: ca_security_analyst@1.0.0
      agentSettings: ""
```

At runtime the Agent step **expands into a step group**, and the inner step is named `<agent>_<major>`:

```
<+pipeline.stages.ai_security_analyst.spec.execution.steps.security_agent.steps.ca_security_analyst_1.output.outputVariables.VERDICT>
```

The agent also auto-publishes:
- `cost_usd`
- `total_tokens`, `input_tokens`, `output_tokens`
- `cache_read_tokens`, `cache_creation_tokens`
- `total_turns`
- `completion_state`
- `harness_agent_run_id`
- `cost_event_json`

### Smoke test results (`agent_smoke_test` run #1, Oct 14)

- Green in 1m21s, with the agent taking about 60s.
- 8 of 10 turns. The input was 2 fake findings and it returned `VERDICT=FAIL`, `FINDINGS_COUNT=2` and a solid summary.
- About **$1.00 per run**, almost all of it cache-creation tokens for the default 10-tool set. Sean is fine with
  $1/run for a tech demo. Stripping tools later could cut it.
- To see the pipeline: `harness --profile scdemo get pipeline agent_smoke_test --org acme_corp --project web_apps`.

## Gotchas learned

- The UI **prefixes custom agent IDs with `ca_`**. Run `harness list agent` to see the real ID.
- **zsh eats `$VAR:r...`** as a path modifier, e.g. in Harness log keys like `...level6:read_agent_outputs`.
  Use `${VAR}:...`.
- Execution status from the CLI is mixed case ("Running"); compare case-insensitively when polling.
- `harness get execution_log --stage/--step` didn't find logs. Use `list execution_log` to get the
  log key, then `get execution_log --logkey "<key>"`.
- If you ever add a `permissions:` block to an agent stage, include `ai_llm_gateway: access`. Without it,
  managed-connector calls fail.
- In CD and Custom stages, agent output variables can go missing (open P2 bug). Keep agent steps in **CI** stages.
- Managed LLM use goes through the internal **LLM Gateway**, which has a monthly cap. The shared demo
  account got 429s on Oct 13. Keep agent runs manual and `max_turns` modest; AEs use pre-baked executions.
- Managed connector use is free today. It becomes **metered under flex pricing**, which will draw on scdemo's flex spend.
- Harness resolves `<+...>` expressions anywhere in a script, comments included. Pass values through
  `envVariables`. The `stage_findings` step guards against an unresolved expression with `case "$X" in "<"*)`.
- PATs can't read account feature flags; the flag API needs a UI session. Flag state lives in harness0's FFOperations project.

## OPA governance plan for agents (not started)

What the research found (Oct 14):
- **There's no "Agent" policy entity yet.** Runtime OPA on agent tool calls (`tool.pre_call`, fail-closed in enforce mode)
  is in progress and on the October roadmap (AICODE-918). Policy sets on an Agent entity are roadmap.
- **What works today:** a **pipeline** policy that inspects `type: Agent` steps. An internal SE demo env already has a policy
  set "AI_Agent_Model_Governance" that blocks non-approved models, treats any connector other than
  `account.harnessAnthropic` as "shadow egress", and caps max turns. Ask Hakan (Rudy) Seber for that Rego.
- **Catch:** the pipeline YAML only holds `agentName`. A policy sees the connector or model only if it's set as a step
  override (`spec.agentSettings.llmConnector` / `modelName`; field placement varies in docs). So set it on
  the step on purpose for the demo.
- Use **On Run**, like `require_approval_before_prod`. On Save doesn't fire on `git push`.
- **Policies are org/account resources, so they're managed in `harness-account-bootstrap`**, not here. The repo has
  `.harness/policies/` Rego files for reference.

Untested sketch (doesn't walk step groups or parallel blocks):

```rego
package agent_governance
approved_connectors := {"account.harnessAnthropic"}
deny[msg] {
  step := input.pipeline.stages[_].stage.spec.execution.steps[_].step
  step.type == "Agent"
  c := step.spec.agentSettings.llmConnector
  not approved_connectors[c]
  msg := sprintf("Agent step '%s' uses unapproved LLM connector '%s'", [step.identifier, c])
}
```

## Other research worth keeping

- **Harness-managed agents** in the catalog (per internal FAQ, Jul 2026):
  - Code Review, Autofix, Code Coverage
  - Library Upgrade (Java, React, Python)
  - Feature Flag Cleanup, Manifest Remediator, Zero Day Mitigation

  Agent output goes through PRs, never auto-merged.
- **Security agents:**
  - STO Triage plus SAST and SCA Remediation count as worker agents. They consume STO findings and open fix PRs.
  - Remediation PRs reportedly worked reliably for **Semgrep** findings (our scanner), less so for Harness SAST.
  - Still rolling out as pipeline steps (Oct 2026).
- **Expert Agent:** enable under Account Settings > Harness AI, then open a failed execution and click **Analyze Error**
  (`ML_ENABLE_PIPELINE_ERROR_ANALYZER` is on).
- **Docs** (developer.harness.io):
  - harness-ai > core-capabilities > in-your-pipelines > worker-agent:
    - overview
    - configuration
    - example-agents (the "IaC plan safety gate" is the closest pattern to ours)
    - permissions
    - harness-agents-references
    - worker-agent-in-pipeline
  - model connectors under harness-ai > connect-with-ai.
- **Internal contacts:**
  - Rohan Gupta: Worker Agents PM; route flag requests to him in #sme-harness-ai
  - Shubham Jindal, Yogesh Chauhan: AI platform, agent runtime OPA
  - Hakan (Rudy) Seber: AcmeLabs agent OPA policies; has Worker Agents on a prod4 PoV account
  - Pranay Shah, Sunil Gupta: STO agents
  - David Stewart: shared demo pipeline
