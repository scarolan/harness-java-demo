# Demo - Build and Test

CI stage that clones the codebase, runs tests, and builds/pushes a container image.

Org-level template (`org.demo_build_and_test`, version `v1`), defined in `harness-account-bootstrap` (`modules/organization/main.tf`). Change it there and run `terraform apply`.

## When to use

Every demo pipeline needs this as its first stage. It produces the container image that subsequent deploy stages consume.

## Template inputs

| Input | Where | Description |
|-------|-------|-------------|
| `infrastructure.spec.connectorRef` | CI infra | K8s connector for build pods (usually `org.k8s_local`) |
| `run_tests.spec.connectorRef` | Run step | Connector for pulling the test image (`org.dockerhub_public`) |
| `run_tests.spec.image` | Run step | Language image for tests (e.g. `golang:1.23`, `node:20`) |
| `run_tests.spec.command` | Run step | Shell command to run tests |
| `build_push.spec.connectorRef` | BuildAndPush | Registry connector (`org.harness_artifact_registry`) |
| `build_push.spec.repo` | BuildAndPush | Full image repo path (e.g. `scdemo.harness.io/oci/docker/app`) |
| `build_push.spec.cacheRepo` | BuildAndPush | Cache repo path (usually `<repo>/cache`) |
| `aqua_trivy_scan.spec.connectorRef` | Run step | Connector for pulling the Trivy image (`org.dockerhub_public`) |

## Image tag

Uses `build-<+pipeline.sequenceId>` — always resolves, regardless of trigger type.

## Demo talking point

"Every commit is automatically built, tested, and packaged into a versioned container image. We run an Aqua Trivy filesystem scan right after to catch vulnerabilities early. Image layers are cached in the registry, so after the first run the push takes well under a minute."
