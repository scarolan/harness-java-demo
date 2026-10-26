# Demo - Build and Test

CI stage on Harness Cloud (Linux/Arm64) that clones the codebase, runs the tests with Test Intelligence, uploads code coverage, builds/pushes a container image, and scans that image with Aqua Trivy. Build Intelligence and Cache Intelligence are on.

Org-level template (`org.demo_build_and_test`, version `v3`), defined in `se-account-setup-scdemo` (`modules/organization/main.tf` and `templates/demo_build_and_test_v3.yaml`). Change it there and apply with `tf-scdemo`. v3 isn't the stable version: v2, on the delegate's cluster, is what demo-builder and the other demos use.

Every connector the stage uses must connect through the Harness platform, not a delegate: Harness Cloud rejects delegate connectors. `org.harness_artifact_registry` and `org.dockerhub_public` do.

## Steps

| Step | What it does |
|------|-------------|
| Wait for Build Intelligence | Waits for the Build Intelligence cache proxy, writes the Maven build cache config to `app/.mvn`, and outputs `BI_CACHE_URL`, the proxy's address on the VM. Test step containers can't resolve the proxy's host name `harnesscache` |
| Run Tests | Test step with `intelligenceMode: true`. `MAVEN_ARGS` points Maven at the container config and `BI_CACHE_URL` |
| Upload Coverage | `hcli cov upload` of `app/target/site/jacoco/jacoco.xml` for the Coverage tab. When Build Intelligence restores the build from cache, no tests run and there's nothing to upload |
| Build and Push | Image to HAR, tagged `build-<+pipeline.sequenceId>` and `latest`, with Docker layer caching |
| Aqua Trivy Scan | Scans the image just pushed |

## Template inputs

| Input | Where | Description |
|-------|-------|-------------|
| `run_tests.spec.connectorRef` | Test step | Connector for pulling the test image (`org.dockerhub_public`) |
| `run_tests.spec.image` | Test step | Language image for tests (`maven:3.9-eclipse-temurin-25`) |
| `run_tests.spec.command` | Test step | `hcli htx -- mvn -B -f app/pom.xml package`. Run Maven from the repo root with `-f`, so TI maps tests to source files by their repo paths |
| `build_push.spec.connectorRef` | BuildAndPush | Registry connector (`org.harness_artifact_registry`) |
| `build_push.spec.repo` | BuildAndPush | Full image repo path (`scdemo.harness.io/oci/docker/harness-java-demo`) |
| `aqua_trivy_scan.spec.target.name` | AquaTrivy | Scan target name in Security Tests (`java_demo`) |
| `aqua_trivy_scan.spec.image.name` | AquaTrivy | Image path relative to the registry (`oci/docker/harness-java-demo`) |
| `aqua_trivy_scan.spec.image.domain` | AquaTrivy | Registry host (`scdemo.harness.io`) |

## Build Intelligence and Test Intelligence

- **Build Intelligence** caches Maven's build outputs in Harness. A commit that changes no Java (a pipeline or docs change, or a rerun) restores the whole build from cache: every mojo is skipped, including the tests, and the execution shows the stage as optimized with the time saved (about 60–90 s). A Java change misses the cache and the tests run.
- **Test Intelligence** maps each test class to the source files it exercises. The TI service selects the right tests: for a change to `Uptime.java` it picks `UptimeTest` and `AppTest` and skips the other three classes. `AppTest` has no call graph, so it always runs.
- **TI doesn't skip yet.** hcli on Harness Cloud then runs every test anyway, logging "A non code file has changed, running all tests" (`non_code_sentinel_present=false`). That happens even when no non-code file changed: in runs #54 and #55 hcli sent the same non-code checksum, and only `Uptime.java` changed. The skip request goes over HTTP, and the server's reply has no sentinel. This is with Harness engineering. TI stays enabled so it starts skipping when the fix lands.
- `.ticonfig.yaml` at the repo root keeps edits to the pipeline YAML, `.harness/*` and `.semgrep.yml` from counting as non-code changes. Its patterns match one directory level only. TI updates its record of the non-code files only on a run where the tests run, not on a Build Intelligence cache hit.

## Demo talking point

"Every commit is built, tested, and packaged into a versioned container image on Harness Cloud, with nothing to maintain. Build Intelligence remembers what it already built: rerun a commit and the whole Maven build comes back from cache, and Harness shows you the minutes saved. Coverage lands on the Coverage tab. Aqua Trivy then scans the image we just built, and a critical finding stops the pipeline."
