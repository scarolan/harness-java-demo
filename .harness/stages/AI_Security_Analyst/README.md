# AI Security Analyst

CI stage that hands the SAST findings from the `security_scan` stage to a Harness Worker Agent. The agent reads the flagged source files and writes a risk assessment: severity, business impact, and a code-level fix for each finding, ending with a verdict.

The stage is the org template `org.demo_ai_security_analyst` v1, defined in `harness-account-bootstrap`. Change the stage there, not in this repo. The pipeline only sets `agentName`, the template's one runtime input. The template replaced the old Gemini template `org.AI_Security_Analyst` 1.0 and keeps its HAL 9000 icon.

## How it runs

- **Runtime:** Harness Cloud, Linux/Amd64. The agent image `harness/harness-ai-agent` is Amd64 only, and the local delegate cluster is arm64.
- **`cloneCodebase: true`** so the agent can read the files named in the findings under `/harness`.
- **Steps:**
  1. `stage_findings` (Run) writes `FINDINGS_SUMMARY` to `/harness/.agent/output/findings.txt`, the agent's shared directory
  2. `security_agent` (Agent) runs the stable version of `ca_security_analyst` (1.0.4 on run #28). `agentName` has no version
  3. `publish_verdict` (Run) prints `risk_assessment.md` and republishes the agent outputs as plain step outputs for the Output tab

## The agent

Project-scoped agent `ca_security_analyst` (AI > Worker Agents > Security Analyst). The UI adds the `ca_` prefix to custom agent IDs.

- Connector: `account.harnessAnthropic`, the Harness-managed Anthropic connector. No personal API keys
- The template's Agent step also sets `llmConnector: account.harnessAnthropic`. An account OPA policy blocks Agent steps that don't set it
- `max_turns: "25"`
- The prompt limits reads to `findings.txt` and the files named in the findings, and says that an exploitable ERROR-level finding is a FAIL
- The prompt doesn't name a language. `harness-dotnet-demo` runs the same agent and template on C# findings. 1.0.2 said "Java web app"; 1.0.3 dropped it. 1.0.4 says "a repository's SAST findings" and adds SQL and shell injection as examples of an exploitable ERROR

The agent is code in `harness-account-bootstrap` (`agents/ca_security_analyst.yaml`), which creates it in `web_apps`. Change the prompt there, not with `harness update agent`. The pipeline runs the stable version, so a new stable version needs no change here. To see what's live:

```bash
harness --profile scdemo get agent ca_security_analyst --org acme_corp --project web_apps
```

## Requirements

- A `security_scan` stage with a Run step `run_semgrep` that outputs `FINDINGS_SUMMARY` (findings joined with ` | `) and `FINDINGS_COUNT`
- Worker Agent feature flags on the account (`ML_ENABLE_AI_AGENTS`, `HARNESS_TOKEN_INJECT`, `ML_HARNESS_MANAGED_LLM_CONNECTORS`)
- Webhook-triggered runs also need `PIPE_ENFORCE_TRIGGER_EXECUTOR_IDENTITY` and "Run pipeline as" on the trigger. Manual runs don't. Without an executor the agent fails on turn 1 with `Not logged in · Please run /login` (dotnet run #15, Oct 16). The flag is on in scdemo, but the trigger UI has no "Run pipeline as" field and the trigger API returns no `executorInfo`, so agent runs are manual for now

## Outputs

| Variable | Description |
|----------|-------------|
| `VERDICT` | `PASS`, `WARN`, `FAIL`, or `UNKNOWN` if the agent returned no verdict |
| `RISK_ASSESSMENT` | 3-5 sentence executive summary. The full analysis is in the `publish_verdict` log |
| `FINDINGS_COUNT` | Number of findings the agent reviewed |
| `AGENT_COST_USD` | LLM cost of the agent run (about $0.60 on `main`) |

## Behavior

- `main` keeps the `java-html-string-concat` ERROR finding on purpose (TALK_TRACK.md depends on it). The agent traces the data flow, sees that only server-side values (`APP_VERSION`, the hostname) reach the HTML, and returns `WARN` with the `escapeHtml` fix. That's the demo point: the scanner says ERROR, the agent reads the code and explains the real risk. The `demo/clean` branch has the fix
- `FAIL` is for ERROR findings the agent judges exploitable as written
- The verdict is informational. Nothing gates on it automatically, but the Approve for Production message shows `VERDICT`, `FINDINGS_COUNT` and `RISK_ASSESSMENT`, so the approver sees the agent's call

## Gotchas

- The Agent step expands into a step group at runtime. The inner step is `<agent>_<major>`, so outputs are at `steps.security_agent.steps.ca_security_analyst_1.output.outputVariables.<NAME>`. A major version bump changes that path, so the template needs a new version too.
- Agent outputs are declared in the prompt, not with `outputVariables`. The runtime only collects them from `/harness/.agent/output/task_output.json`, so the prompt names that file outright. With looser wording ("output a variable X") the agent sometimes just printed `VERDICT=...` and the outputs came back null (run #17, Oct 16). `publish_verdict` falls back to parsing those lines from `agent-combined-out.txt`, and reports `UNKNOWN` if it finds nothing.
- Set the connector in `spec.llmConnector` on the Agent step, not in `agentSettings`, which is reserved and stays `""`. The account policy `agent_llm_connector` denies Agent steps that leave `spec.llmConnector` unset or point it at anything but `account.harnessAnthropic`. Agent YAML copied from the shared sandbox's E2E pipeline puts the connector in `agentSettings`, so it fails here.
- Keep agent steps in CI stages. In CD and Custom stages agent output variables can go missing.
- If you add a `permissions:` block to the stage, include `ai_llm_gateway: access`, or managed-connector calls fail.
- Managed LLM calls go through the LLM Gateway, which has a monthly cap. Keep runs manual; AEs use pre-baked executions.
- Run step outputs come from shell variables set by the command, not from `$DRONE_OUTPUT`.
- Harness Cloud provisioning is usually seconds but can be slow: Initialize took 10 minutes on run #15 (Oct 16). The agent itself takes about 1.5 minutes.
- Harness resolves expressions anywhere in the script, comments included. Read values from `envVariables`.

## Demo talking point

"The scanner tells you what it found. The agent reads the code and tells you what it means for the business and exactly what to change. It runs as a governed pipeline step on Harness's managed model connector, not on someone's personal API key."
