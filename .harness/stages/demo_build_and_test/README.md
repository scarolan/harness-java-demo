# Demo - Build and Test

CI stage that clones the codebase, runs tests, builds/pushes a container image, and scans that image with Aqua Trivy.

Org-level template (`org.demo_build_and_test`, version `v2`), defined in `harness-account-bootstrap` (`modules/organization/main.tf`). Change it there and run `terraform apply`.

## When to use

Every demo pipeline needs this as its first stage. It produces the container image that subsequent deploy stages consume.

## Template inputs

| Input | Where | Description |
|-------|-------|-------------|
| `infrastructure.spec.connectorRef` | CI infra | K8s connector for build pods (usually `org.k8s_local`) |
| `run_tests.spec.connectorRef` | Run step | Connector for pulling the test image (`org.dockerhub_public`) |
| `run_tests.spec.image` | Run step | Language image for tests (e.g. `maven:3.9-eclipse-temurin-25`) |
| `run_tests.spec.command` | Run step | Shell command to run tests |
| `build_push.spec.connectorRef` | BuildAndPush | Registry connector (`org.harness_artifact_registry`) |
| `build_push.spec.repo` | BuildAndPush | Full image repo path (e.g. `scdemo.harness.io/oci/docker/app`) |
| `build_push.spec.cacheRepo` | BuildAndPush | Cache repo path (usually `<repo>/cache`) |
| `aqua_trivy_scan.spec.target.name` | AquaTrivy | Scan target name in Security Tests (`java_demo`) |
| `aqua_trivy_scan.spec.image.name` | AquaTrivy | Image path relative to the registry (`oci/docker/harness-java-demo`) |
| `aqua_trivy_scan.spec.image.domain` | AquaTrivy | Registry host (`scdemo.harness.io`) |

## Image tag

Uses `build-<+pipeline.sequenceId>` — always resolves, regardless of trigger type.

## Demo talking point

"Every commit is automatically built, tested, and packaged into a versioned container image. Aqua Trivy then scans the image we just built, OS packages and the jar's dependencies, and the findings land in the Security Tests tab; a critical one stops the pipeline. Image layers are cached in the registry, so after the first run the push takes well under a minute."
