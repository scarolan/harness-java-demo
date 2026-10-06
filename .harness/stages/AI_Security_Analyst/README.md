# AI Security Analyst

CI stage that sends the SAST findings from the `security_scan` stage to Gemini and prints a risk assessment: severity, business impact, remediation priority, and fix guidance for each finding, ending with a verdict.

Org-level template (`org.AI_Security_Analyst`, version `1.0`), defined in `harness-account-bootstrap`: the YAML is `modules/organization/templates/ai_security_analyst.yaml`. Change it there and run `terraform apply`.

## Requirements

- A `security_scan` stage with a Run step `run_semgrep` that outputs `FINDINGS_SUMMARY` (findings joined with ` | `) and `FINDINGS_COUNT`
- Project secret `gemini_api_key_seanc`

## Outputs

| Variable | Description |
|----------|-------------|
| `VERDICT` | `PASS`, `WARN`, `FAIL`, or `UNKNOWN` if the reply has no verdict line |
| `RISK_ASSESSMENT` | Full text of Gemini's analysis |
| `FINDINGS_COUNT` | Passed through from the scan |

## Behavior

- No findings: prints "No findings received" and passes without calling Gemini
- API error: prints the error and the raw findings, verdict `UNKNOWN`; the stage still passes
- The verdict is informational. Nothing gates on it yet

## Gotchas

- Run step outputs come from shell variables set by the command, not from `$DRONE_OUTPUT`. Writing to `$DRONE_OUTPUT` leaves the outputs empty.
- Harness resolves expressions anywhere in the script, comments included. Never write a literal expression in the command; read values from `envVariables`.

## Demo talking point

"The scanner tells you what it found. The AI analyst tells you what it means for the business and what to fix first, right in the pipeline."
