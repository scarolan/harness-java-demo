# Java Starter

A minimal Javalin HTTP service with health and version endpoints. Designed to be the "app" in a Harness CI/CD demo — simple enough to understand in 30 seconds, complete enough to demonstrate real pipeline behavior.

## What's included

- `src/main/java/demo/App.java` — Javalin application and routes
- `src/main/java/demo/IndexPage.java`, `HostInfo.java`, `RuntimeInfo.java`, `Uptime.java` — what the routes return, one class each
- `src/main/java/demo/WorkbenchPage.java`, `Verticals.java`, `ReleasePassport.java`, `Canary.java` and `src/main/resources/static/workbench.{css,js}` — the vertical demo workbench
- `src/main/java/demo/PrometheusMetrics.java` — real request counters, error counters, and duration measurements for `/metrics`
- `src/test/java/demo/` — a test class per source class, so Test Intelligence can map each test to the code it covers. `AppTest` calls the endpoints over HTTP
- `scripts/check-responsive.mjs` — headless-Chromium check that the workbench has no horizontal overflow at 320/390/768/1280px (run against a started app: `node scripts/check-responsive.mjs http://localhost:8080`; needs `playwright-core` and a Chromium install, not part of `mvn verify`)
- `pom.xml` — JaCoCo writes the coverage report to `target/site/jacoco/jacoco.xml`
- `Dockerfile` — multi-stage build using `eclipse-temurin:21-jdk` and `eclipse-temurin:21-jre-alpine`
- `helm/demo-app/` — Helm chart for k8s deployment

## Usage

```bash
# Copy into your demo
cp -r starters/java/. app/

# Run locally
cd app && mvn compile exec:java -Dexec.mainClass="demo.App"
# or
mvn package && java -jar target/app.jar

# Run tests
mvn test

# Build container
docker build -t demo-app:latest .

# Deploy to local k8s
helm upgrade --install demo-app helm/demo-app -n demo --create-namespace
```

## DOOM bonus skin

The Helm chart deploys `svc/demo-app-doom` as **ClusterIP**, so dev and prod do not reserve a shared fixed NodePort. The app's `DOOM_URL` default remains `http://localhost:30666`. From the repository root, forward the service in the environment you want to show:

```bash
./scripts/doom-port-forward.sh                 # java-demo-dev (default)
./scripts/doom-port-forward.sh java-demo-prod  # production
```

Keep one forward running while using the workbench; both environments use the same local URL. Stop it with Ctrl+C before switching namespaces.

## Endpoints

| Path | Description |
|------|-------------|
| `/` | HTML index page |
| `/health` | JSON health check (used by k8s probes) |
| `/version` | JSON version + hostname |
| `/runtime` | JSON Java version, JVM, OS, and heap |
| `/metrics` | Prometheus text metrics: `java_demo_up`, `java_demo_http_requests_total`, `java_demo_http_request_errors_total` (4xx/5xx), `java_demo_http_request_duration_seconds_sum`, and `java_demo_http_request_duration_seconds_count`. Samples come only from requests handled by the running app |
| `/workbench` | Vertical demo workbench: switch between fictional financial, health, manufacturing and Acme Retail skins (`#health` etc. selects one) |
| `/api/verticals` | JSON content and palette for each skin |
| `/api/release-passport` | JSON release status from deploy-time Helm `release.*` values. Signature and provenance show `verified` only when the pipeline's verification steps succeeded for a sha256 digest; otherwise `not_reported` or `not_verified` |
| `/api/canary` | JSON canary status read from `/etc/demo/canary/status.properties` on every request. Without the file it reports a stable rolling deployment with no canary and no measured or simulated traffic split |

### Canary ConfigMap

Set `canary.configMapName` to mount a ConfigMap at `/etc/demo/canary`. The ConfigMap is optional at the Kubernetes level, so a missing object does not prevent the pod from starting; without `status.properties`, `/api/canary` uses its honest stable fallback. The deployment pipeline can supply these Java properties:

```properties
state=progressing
strategy=canary
stableVersion=2.4.6
canaryVersion=2.5.0
traffic=10% canary / 90% stable
verification=RUNNING
message=Waiting for the canary verification step
```

The states `active`, `progressing`, `in_progress`, and `verifying` mark the canary as active. The panel displays the supplied traffic description, verification, and message without treating them as app-measured traffic or app-performed verification. Each snapshot re-reads the file, so ConfigMap updates appear without restarting the app (subject to Kubernetes' mounted ConfigMap update delay).

## Customization

- Change `demo.heroEmoji` in `src/main/resources/demo.properties` to customize the workbench hero badge (default: 🚀); vertical skins leave it unchanged
- Set `APP_VERSION` env var to control reported version
- Set `GIT_COMMIT` env var to show a commit in the release passport (otherwise it reports `null`)
- Set `PORT` env var to change listen port (default: 8080)
- Extend with your own endpoints in `src/main/java/demo/App.java`
