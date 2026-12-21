# Runbook

## See it running

```bash
scripts/port-forward.sh both   # dev on :8080, prod on :8081
scripts/grafana.sh open        # canary dashboard on :3000
```

## A canary failed verification

The pipeline rolls the canary back on its own; the stable version keeps
serving. Open the run's Verify step for the metric that failed, and the
Grafana canary dashboard for the error ratio over time.

## A critical CVE blocked a pull request

Read the finding in the run's Vulnerabilities tab. Ask the Cosmos Java
Vulnerability Remediator for the fix, or upgrade the dependency by hand, and
push it to the same branch. The PR run must go green before merge.

## Reset the demo

```bash
scripts/reset-cosmos-demo.py --status   # READY, or the next step to run
```
