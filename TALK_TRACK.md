# Talk Track: One Property to an Approved Release

> **Products:** Harness IDP + Cosmos + Harness CI/CD + STO + Harness Worker Agents
> **Length:** 15–20 minutes, plus deployment time
> **One-liner:** "Cosmos makes a safe UI change and remediates a dependency. Harness verifies the artifact and delivers it with human approval."

## The story in one line

Start in the developer portal → change one visible property → fix the vulnerability Trivy finds → let Harness verify the PR → merge, deploy, approve, and show the new badge.

## Evidence from this work

From the end-to-end QA pass on 2026-12-20:

- [App Builder session](https://cosmos.augmentcode.com/session?agentId=01MAB1S619BY1MG2CF3AM9MCJ4): 🚀 → 🛡️, one-line diff, 82 tests green, pushed after approval
- [Red Trivy run](https://scdemo.harness.io/ng/account/MmFlOTM0MmQtYTIxOC00Nz/ci/orgs/acme_corp/projects/web_apps/pipelines/java_demo/executions/BZ9j808hRnSf3EC1UeeC5w/pipeline): Build and Test fails at Aqua Trivy, 1 critical
- [Remediator session](https://cosmos.augmentcode.com/session?agentId=01MAB25KG627G8KDZ5WKN7ZZ65) and its [draft PR #52](https://github.com/scarolan/harness-java-demo/pull/52): Commons Text 1.9 → 1.10.0
- [Green PR verification](https://scdemo.harness.io/ng/account/MmFlOTM0MmQtYTIxOC00Nz/ci/orgs/acme_corp/projects/web_apps/pipelines/java_demo/executions/UfxhPF90QgS_za6yXjHfAg/pipeline) of [evidence PR #50](https://github.com/scarolan/harness-java-demo/pull/50)
- [Merge-triggered full pipeline](https://scdemo.harness.io/ng/account/MmFlOTM0MmQtYTIxOC00Nz/ci/orgs/acme_corp/projects/web_apps/pipelines/java_demo/executions/fgUfJOqrSdWI6UKBSlKPxQ/pipeline): dev canary → approval → production

## Before the demo

**Weekly reset (about 45 minutes, mostly waiting).** Run it after every demo, and once a week as a health check.

1. `rdctl start` if Rancher Desktop is down, then wait for the `se-delegate` pod in `harness-delegate-ng`.
2. `scripts/reset-cosmos-demo.py --status` shows the state and the next step.
3. `scripts/reset-cosmos-demo.py` opens a green cleanup PR that removes Commons Text from `main` and puts the hero emoji back to 🚀. Merge it when green. The merge runs the full pipeline: approve production so prod matches `main`.
4. `scripts/reset-cosmos-demo.py` again recreates `demo/commons-text-vulnerability` (Commons Text **1.9**) and its evidence PR into `main`. Wait for that PR's Trivy finding to go red, then leave the PR open.
5. `./scripts/port-forward.sh both` and open http://localhost:8080/workbench (dev) and http://localhost:8081/workbench (prod).

The Cosmos experts are **Java App Builder** (environment `java-workbench`) for the UI change and **Java Vulnerability Remediator** (`java-remediation`) for the fix. Both use `scarolan/harness-java-demo`.

The vulnerable fixture is an inventory match, not an exploit demonstration.
- To show the bonus skin, start `./scripts/doom-port-forward.sh` for `java-demo-dev` (or pass `java-demo-prod`) and keep it running. Doom is a separate existing demo service, not a workload in the Java pipeline; its ClusterIP service is preserved so the Konami Easter egg still opens the real game. `DOOM_URL` stays `http://localhost:30666` in either environment. Stop one forward before switching namespaces.
- Open the IDP catalog and check **demo-app** (Catalog → demo-app). Its **Scorecards** tab should show scores for Production Readiness and Supply Chain Security; IDP computes them on a schedule, so after a reset or a new entity use **Rerun checks** there. Open the **Docs** tab once too: if TechDocs doesn't render, skip that beat rather than debug it live.
- Optional: `./scripts/grafana.sh open` and keep the **Java Demo · Canary** dashboard on `java-demo-dev` in a second tab. It's for visuals only; Harness never reads it.
- The release passport shows signature and provenance as **verified** only when the deploy's Verify Release stage succeeded for that image digest. Check a run deployed with that stage before claiming it; a local or older build shows `not_reported`.

## Run of show

### 0. Start where the developer starts: the portal (2 min)

Open Harness IDP as a developer. The ACME home page (a custom plugin) shows what's mine; then go to **Catalog → demo-app**.

- **Who owns it and what it touches:** owned by the Customer Experience team, part of the **customer-workbench** system, provides `workbench-api`, consumes `notification-events`, and depends on `customer-profile-service`, `customer-db`, Prometheus and the HAR registry. Its relations put it in context.
- **The rest of ACME** is around it: Payments (`payments-gateway`, `ledger-service`, an experimental `fraud-scoring`, a deprecated `legacy-billing`), the platform team's golden paths, security's SBOM attestor. Those neighbours are catalog entries, not running services; demo-app is the real one.
- **Scorecards:** Production Readiness and Supply Chain Security score every service. demo-app is wired to a real repo, pipeline and scans; its neighbours show the gaps a platform team chases.
- **Links:** the repo, the `java_demo` pipeline, the dev and prod workbench, the release passport and the Grafana canary dashboard are one click from the entity.

> "A developer doesn't start in a pipeline. They start here: what do I own, what depends on it, and is it healthy. Everything we do next shows up back on this page."

Then open the repo link and hand the change to Cosmos.

### 1. Start with a harmless Cosmos change (2 min)

Ask **Java App Builder** to change only `demo.heroEmoji` in
`app/src/main/resources/demo.properties` from 🚀 to any other emoji on `demo/commons-text-vulnerability`, run the
app tests, and wait for approval before it pushes to that branch. The tests read the configured value, so any emoji passes. Its evidence PR reruns Harness CI with the new emoji.

> "This is a one-property, repeatable UI change. It gives us a visible result at the end without changing an endpoint or application behavior."

### 2. Let Trivy establish the security finding (2 min)

On the evidence PR, the red check is **Build and Test**: its Aqua Trivy step scans the built image and fails the stage, so the later stages are skipped (GitHub shows skipped stages as green). Open that run and show Commons Text **1.9**, [CVE-2022-42889 / GHSA-599f-7c49-w659](https://osv.dev/vulnerability/GHSA-599f-7c49-w659), and the fixed version **1.10.0** in Aqua Trivy.

> "The scanner has already found the dependency issue. The engineering bottleneck is choosing, testing, reviewing, and delivering the fix."

Do not claim that the unused fixture proves exploitability.

### 3. Hand the exact finding to the Java Vulnerability Remediator (3 min)

The remediator applies only **Commons Text 1.9 → 1.10.0**, checks the resolved dependency tree, and runs:

```bash
mvn -B -f app/pom.xml clean verify
```

Name `origin/demo/commons-text-vulnerability` as the base. After reviewing the diff and tests, give separate publishing approval. The remediator opens a **draft PR into that branch**; it does not merge or deploy.

> "Cosmos does the repository work and supplies test evidence. Publishing is a separate decision, and review stays with the developer."

### 4. Show independent Harness verification (5 min)

Follow the PR checks into the successful verification run and show:

- **Build and Test:** Maven results and Test Intelligence when useful
- **Coverage:** project and patch coverage, about **95% project**. `coverage-project` can show red for a few minutes until the Supply Chain stage's full report lands; wait for it rather than explaining it
- **Security Scans:** Semgrep, Grype and Trivy in one stage, with the Grype and Trivy image findings grouped and de-duplicated by STO rather than presented as duplicate work
- **Supply Chain:** image digest, **Download SBOM**, SBOM score, and dependency risk summary
- **AI Security Analyst:** the verdict and explanation of the separate SAST findings, with the PR status reported back to GitHub

> "We do not take the agent's word for it. Harness applies independent build, security, coverage, and supply-chain checks to the exact proposed artifact."

A WARN verdict is not a claim of zero vulnerabilities; it concerns the remaining SAST evidence, not a reversal of the dependency fix.

### 5. Merge and deliver through the normal gates (4–6 min)

After reviewing the checks, mark the remediation draft ready and merge it into the fixture branch. The evidence PR turns green; merge it into `main` as a human decision. The merge to `main` triggers the full pipeline; do not start a duplicate run by hand.

Show:

1. The merged build and image push
2. Deployment to `java-demo-dev` with the native canary, Prometheus and AI Verify, its smoke test, and the dev-only Resilience health probe
   - Keep the workbench open on its Canary panel (http://localhost:8080/workbench). It polls every 5 seconds, so without a reload the rings go from a short sweep (starting) to a segmented sweep (verifying) to a near-full sweep (promoting), then settle to stable. A failed verification turns them red (rolled back). Each phase is the pipeline's own status, written to a ConfigMap, not simulated traffic. `./scripts/port-forward.sh` reconnects by itself when promotion replaces the pod it forwards to, and the panel shows "Reconnecting" with the last known phase until it does.
   - Optional: switch to the Grafana tab while the canary runs. The orange canary line appears beside stable, the error ratio stays under the 5% line AI Verify enforces, and the canary pod leaves once Harness promotes.
3. The OPA-enforced **Approve for Production** stage
4. Human approval, production deployment, and its smoke test

> "Cosmos has no production authority. The merge and production approval remain normal engineering and release decisions."

### 6. Finish with the visible workbench result (3 min)

Open `/workbench` and show the configured hero badge beside the existing vertical emoji and inline SVG.

Use the **Vertical skin** selector to show:

- **Financial**
- **Health**
- **Manufacturing**
- **Retail**, including its operational feed

For the bonus moment, type the Konami code (↑ ↑ ↓ ↓ ← → ← → B A) on the page. It unlocks **Can it run Doom?** in the selector for that browser tab and switches to it. The hero reads **HARNESS RUNS DOOM** with **Knee-Deep in the Dead**. This is the **existing real WASM DOOM demo**, embedded with loading, error, retry, and open-in-new-tab behavior—not a recreated game or a screenshot. If it says **DOOM could not be loaded**, the Doom forward isn't running: start `./scripts/doom-port-forward.sh` and click **Retry DOOM**.

Finally, open the release passport. Show the digest, the verified signature and provenance, the approver, the pipeline run, the SBOM name, and the AI verdict, all supplied by the pipeline at deploy time. If they show `not_reported`, say plainly that this build was not deployed through the verification stages.

## Close

> "One harmless property made the result visible. Cosmos remediated the dependency and supplied tested code; Harness independently verified the build, de-duplicated security evidence, coverage, SBOM, and AI verdict, then delivered through dev and a human production approval. That is governed remediation and delivery, not autonomous production change."

## Guardrails

- Do not call this self-healing production or claim a live STO → Cosmos handoff; the handoff is manual.
- Do not start a pipeline by hand while a trigger is already running one.
- Do not merge another PR to `main` while a deploy runs: the newer run aborts the older one. If it happens mid-canary, the next run's canary step cleans up the leftover pod and the panel's status.
- Do not equate de-duplication with hiding findings, or an AI WARN with a clean bill of health.
- Do not describe DOOM as a new implementation; it is the existing real WASM demo.
- Claim a verified signature and provenance only when the passport says **verified**; `not_reported` means the build skipped Verify Release.
