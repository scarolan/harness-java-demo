# Demo - Deploy K8s

Deployment stage: rolling deploy to a Kubernetes environment with smoke test and automatic rollback on failure.

## When to use

Used twice in the standard demo pipeline — once for dev, once for prod. Can be reused for any K8s environment by changing the inputs.

## Template inputs

| Input | Where | Description |
|-------|-------|-------------|
| `service.serviceRef` | Service | Service identifier (usually `demo_app`) |
| `service.serviceInputs...imagePath` | Artifact | Relative image path (no hostname) |
| `service.serviceInputs...tag` | Artifact | Image tag (usually `build-<+pipeline.sequenceId>`) |
| `environment.environmentRef` | Environment | Environment identifier (`dev` or `prod`) |
| `environment.infrastructureDefinitions` | Infra | Full array: `[{identifier: <id>}]` |
| `smoke_test.spec.source.spec.script` | Smoke test | Shell script to validate the deploy |

## Key gotcha

`infrastructureDefinitions` is passed as a WHOLE ARRAY input, not individual fields inside the array. This is a Harness template limitation — `<+input>` cannot be used inside array items.

## Demo talking point

"The platform deploys with zero downtime and automatically validates the deployment. If the health check fails, it rolls back — no manual intervention needed."
