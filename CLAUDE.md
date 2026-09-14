# CLAUDE.md — agent context for demo repos built from this template

> If you're an AI agent starting a fresh session, read this first.

## What this repo is

A Harness demo built from the `demo-builder` template. The goal: show a prospective customer how Harness solves a specific problem in their SDLC. The demo should be self-contained, reproducible, and impressive.

## Environment assumptions

The SE running this demo has:

- **Local Kubernetes** — Rancher Desktop (k3s) is the default. A Harness delegate is running in the cluster.
- **Harness CLI** (`harness`) — authenticated and ready to use.
- **Harness SaaS** (sean-carolan-prod6.harness.io) — pipelines, connectors, secrets managed there.
- **Harness Code** (gitprod6.harness.io) — this is where ALL git repos live. NOT GitHub, NOT GitLab. The demo repo you are working in is hosted on Harness Code. Pipelines clone from Harness Code. Triggers watch Harness Code repos.
- **Cloud access** (AWS, GCP, Azure) — available if the demo requires cloud resources. Always use OpenTofu for provisioning.
- **Container tooling** — Rancher Desktop provides `docker` (via moby) and `nerdctl`. Docker Desktop is NOT installed and should not be suggested.
- **kubectl** — configured to talk to the local cluster.

**Default git provider is Harness Code.** Do not suggest GitHub, GitLab, Bitbucket, or any other git host unless the user explicitly asks for it. The repo you are in right now is on Harness Code — use it.

**Default container registry is the Harness Artifact Registry.** Use it to store container images built by the pipeline. Do not default to Docker Hub, ECR, GCR, or any external registry unless the user explicitly asks for one.

**MANDATORY: All container image paths MUST be lowercase.** The Harness account ID contains uppercase characters (e.g. `ODdmZjEwZmYtMDY4NC00OD`) but Docker/OCI spec **rejects** uppercase in repository paths. You MUST lowercase the account ID when constructing image paths: `pkg.harness.io/oddmzjewzmytmdy4nc00od/org/project/image`. The `setup.sh` script does this automatically — if you're writing .env manually, lowercase it yourself. Failure to do this will cause Kaniko to reject the push with "repository name must be lowercase".

**Two account ID variables exist in .env:** `ACCOUNT_ID` (lowercase, for image paths) and `ACCOUNT_ID_ORIG` (original case, for gitprod6.harness.io URLs). The git server is case-sensitive — using the lowercase version in connector URLs will cause clone failures ("repository not found"). The container registry requires lowercase. Use the right one for each context.

## Scope rules — PROJECT LEVEL ONLY

**MANDATORY: Every Harness entity you create MUST be at project scope.** This is non-negotiable.

- **ALWAYS pass `--org $ORG_ID --project $PROJECT_ID`** on every `harness create`, `harness list`, `harness get`, and `harness delete` command. No exceptions.
- **ALWAYS include `orgIdentifier` and `projectIdentifier` in YAML bodies.** CLI flags alone are not enough — without these fields in the YAML, the entity may silently be created at account level. The templates already include them.
- **NEVER create, modify, or delete resources at account or org level.** If you see account-level resources (connectors, secrets, etc.) when listing, leave them alone. They are shared infrastructure managed by someone else.
- **NEVER omit `--org` or `--project` flags** "because the resource might already exist at account level." If it exists at account level, that's fine — it won't conflict. Create the project-level version anyway.
- **If a CLI command succeeds without `--org`/`--project` flags, something is wrong.** That means you created an account-level resource. Delete it immediately and recreate with proper scoping.

The blast radius rule: **nothing you do should be visible outside your project.** If another SE in a different project could see or be affected by your action, you've broken scope.

## Entity identifiers are EXACT — do not improvise

The templates define specific identifiers. Use them exactly as written:

| Entity | Identifier | Template |
|--------|-----------|----------|
| Connector (code) | `harness_code` | `.harness/connectors/harness-code.yaml` |
| Connector (registry) | `harness_artifact_registry` | `.harness/connectors/harness-artifact-registry.yaml` |
| Connector (public pulls) | `docker_hub_public` | `.harness/connectors/docker-hub-public.yaml` |
| Environment (dev) | `dev` | `.harness/environment/dev.yaml` |
| Environment (prod) | `prod` | `.harness/environment/prod.yaml` |
| Infrastructure (dev) | `${INFRA_DEF}` | `.harness/infrastructure/k8s-demo.yaml` |
| Infrastructure (prod) | `${INFRA_DEF}_prod` | `.harness/infrastructure/k8s-prod.yaml` |
| Service | `demo_app` | `.harness/service/k8s-helm.yaml` |
| Pipeline | `demo_deploy` | `pipelines/deploy-templated.yaml` |
| Trigger | `on_push_main` | `.harness/trigger/on-push-main.yaml` |

**Note on trigger CLI syntax:** The trigger create command requires the pipeline identifier as a positional argument: `harness create trigger demo_deploy --org $ORG_ID --project $PROJECT_ID -f -`

**Do NOT rename these.** Do NOT create alternatives (e.g., `production` instead of `prod`, `dockerhub` instead of `docker_hub_public`). Do NOT skip creating one because a similarly-named entity already exists at a different scope. The pipeline YAML references these exact identifiers — if you use different names, the pipeline will fail.

**If an entity already exists at project scope with the correct identifier:** the `harness create` command will return an error like "already exists." That's fine — skip it and move on. Do NOT delete and recreate it.

**If you see a similarly-named entity at account or org level** (e.g., an account-level `production` environment): ignore it. It is not yours. Create the project-level `prod` environment from the template regardless. They do not conflict.

## How to build a demo

The demo is NOT done until the pipeline is running in Harness and you can show it to a customer. A YAML file in a repo is not a demo — a working pipeline that builds, tests, and deploys on every commit is a demo.

**MANDATORY: You MUST complete ALL steps below, including the Harness setup (steps 6-8). Do NOT deploy locally to k8s — the Harness pipeline does that. The demo is a Harness pipeline visible in the UI that a prospect can watch execute. If you stop after step 4, you have built nothing useful. Steps 6-8 are the actual work.**

0. **Run preflight** — before doing anything else, run `./scripts/preflight.sh`. It checks that k8s is reachable, the delegate is running, Docker is up, and the Harness CLI is authenticated. If anything fails, stop and help the user fix it before proceeding. Don't try to build a demo on a broken environment.
1. **Start from a starter app** — `cp -r starters/go/. app/` (trailing dot copies hidden files like `.dockerignore`). Customize from there. The Go starter is ready; others can be added.
2. **Verify the app builds and tests pass** — run `cd app && go test ./...` to confirm. Do NOT try to deploy locally to k8s — Docker images built locally are not accessible to k3s (they use separate image stores on Rancher Desktop). The Harness pipeline handles building and deploying. Skip `scripts/build.sh` and `scripts/deploy.sh` — they are for post-pipeline local validation only.
3. **Define infrastructure** — if cloud resources are needed, write OpenTofu configs in `infra/`. Keep it minimal and teardown-friendly.
4. **Pipeline YAML is already provided** — `pipelines/deploy-templated.yaml` uses org-level stage templates. You do NOT need to write pipeline YAML from scratch. Just use this file as-is. It does nothing until you apply it in the next steps.
5. **Commit and push ALL code to the repo** — `git add app/ pipelines/ .harness/ tests/ scripts/` then commit and `git push origin main`. The pipeline clones from the remote repo — if your code isn't pushed, the pipeline will fail because it can't find the app source. Do this BEFORE creating Harness entities or running the pipeline.

---

**⚠️ STOP — Everything above is just preparation. The real demo starts here. ⚠️**

---

5b. **Run validation** — `./scripts/validate.sh` checks all YAML for known gotchas (wrong field names, missing identifiers, uppercase paths, bad connector refs). Fix any FAIL items before proceeding. This catches errors that would otherwise waste 5-10 minutes per failed pipeline run.

6. **Set up Harness entities** — this is the critical step. **Templates for EVERY entity are already provided in `.harness/`** — just run `envsubst` and pipe to the CLI. Do NOT write your own YAML for services, connectors, triggers, or infrastructure — the templates handle all the gotchas.

   **Rules for this step:**
   - EVERY command MUST include `--org $ORG_ID --project $PROJECT_ID`. No exceptions.
   - Use ONLY the provided templates. Do NOT write custom YAML. Do NOT modify template identifiers.
   - If `harness create` returns "already exists" — skip it, move on. Do NOT delete and recreate.
   - Do NOT create entities that aren't in this list. The pipeline needs exactly these and nothing else.

   **Create these entities in order:**
   - **Connectors** — use ALL three templates in `.harness/connectors/`: `harness-code.yaml` (for codebase/trigger), `harness-artifact-registry.yaml` (for image push), `docker-hub-public.yaml` (for pulling public images in CI steps). Apply each with: `envsubst < .harness/connectors/<file>.yaml | harness create connector --org $ORG_ID --project $PROJECT_ID -f -`
   - **Secrets** — `harness_code_pat` already exists in the project. You do NOT need to create it.
   - **Service** — use template in `.harness/service/k8s-helm.yaml`. Apply with: `envsubst < .harness/service/k8s-helm.yaml | harness create service --org $ORG_ID --project $PROJECT_ID -f -`
   - **Environments** — create BOTH (identifiers are `dev` and `prod` — not "development", not "production", not "staging"):
     ```bash
     envsubst < .harness/environment/dev.yaml | harness create environment --org $ORG_ID --project $PROJECT_ID -f -
     envsubst < .harness/environment/prod.yaml | harness create environment --org $ORG_ID --project $PROJECT_ID -f -
     ```
   - **Infrastructure Definitions** — create BOTH dev and prod:
     ```bash
     envsubst < .harness/infrastructure/k8s-demo.yaml | harness create infrastructure --org $ORG_ID --project $PROJECT_ID -f -
     envsubst < .harness/infrastructure/k8s-prod.yaml | harness create infrastructure --org $ORG_ID --project $PROJECT_ID -f -
     ```
   - **Pipeline** — apply with: `./scripts/apply-pipeline.sh pipelines/deploy-templated.yaml`. This handles envsubst and creates/updates the pipeline in Harness.
   - **Trigger** — use template in `.harness/trigger/on-push-main.yaml`. Apply with: `envsubst < .harness/trigger/on-push-main.yaml | harness create trigger demo_deploy --org $ORG_ID --project $PROJECT_ID -f -` (note: `demo_deploy` is a required positional arg — the pipeline the trigger belongs to)
   - **Update `.harness/teardown-manifest.yaml`** — add every entity you created so teardown works
7. **Run the pipeline** — but first verify these prerequisites:
   - `git log --oneline origin/main` shows your app code (app/, pipelines/, etc.) — if not, push!
   - Connectors exist at **project** scope (not account): `harness list connector --org $ORG_ID --project $PROJECT_ID`
   - The `harness_code_pat` secret is valid and at project scope
   
   Then execute at least once and confirm it passes through to the approval gate. The pipeline has 4 stages: Build and Test → Deploy to Dev (with smoke test) → Approve for Production → Deploy to Prod. **The pipeline will PAUSE at the approval gate — this is expected. A successful run means stages 1-2 pass and the pipeline is waiting for approval.** Do NOT try to auto-approve. The SE will approve manually during the live demo to show "human in the loop" governance. **Note: first run takes 8-10 minutes due to kaniko cold cache. Second run is much faster (~2-3 min). Always run once before a live demo to warm the cache.**
8. **Verify in the UI** — open sean-carolan-prod6.harness.io, navigate to the project, and confirm:
   - The pipeline is visible under Pipelines
   - There is at least one successful execution
   - The trigger is configured (push a commit and watch it fire)
9. **Test it** — scripts in `tests/` validate the deployed app works.
10. **Write the talk track** — fill in `TALK_TRACK.md` with the customer context, pain points, demo narrative (three-act structure), objection handling, and follow-up actions. Ask the SE about the customer's situation and help craft the narrative.
11. **Document it** — update `README.md` with a screenshot of the working pipeline, the customer problem being solved, and reproduction steps.

### What "done" looks like

- [ ] App is deployed and reachable on the local cluster
- [ ] Pipeline is visible in the Harness UI and has at least one successful execution
- [ ] A git push triggers the pipeline automatically
- [ ] Another SE can reproduce the demo by following the README + running `scripts/setup.sh`
- [ ] `scripts/teardown.sh` cleans up everything (k8s resources, Harness entities, cloud infra)
- [ ] `.harness/teardown-manifest.yaml` lists every Harness entity that was created

## Conventions

- **Own namespace per demo**: every demo deploys to its own k8s namespace (e.g. `demo-acme`, not `harness-demo` or `default`). This prevents teardown from nuking another demo's resources. The namespace is created by setup and deleted by teardown.
- **Local-first**: prefer local k8s over cloud resources. Cloud only when the demo specifically requires it.
- **IaC everything**: cloud resources use OpenTofu in `infra/`. No click-ops for infra that needs to be reproduced.
- **Clean teardown**: every demo must be fully reversible. `scripts/teardown.sh` should undo everything — k8s resources, Harness entities, and cloud infra.
- **Maintain the teardown manifest**: every time you create a Harness entity (pipeline, service, environment, connector, secret, trigger, infrastructure), add it to `.harness/teardown-manifest.yaml`. The teardown script reads this to know what to delete. If you don't update the manifest, the entity becomes orphaned garbage that someone has to clean up by hand.
- **Secrets**: never commit secrets. Use Harness secrets or environment variables. If a `.env` file is needed locally, it's gitignored.
- **Helm for k8s deploys**: the starter apps include Helm charts. Use them in pipelines.
- **Pipeline as code**: pipeline YAML is committed here AND applied to Harness so it's live in the UI. A YAML file that hasn't been applied is not a pipeline.

## Directory layout

| Path | Purpose |
|------|---------|
| `app/` | The demo application (copied/adapted from a starter) |
| `starters/` | Starter apps — copy one into `app/` to begin |
| `infra/` | OpenTofu configs for cloud resources (if needed) |
| `pipelines/` | Harness pipeline YAML |
| `scripts/` | Setup, teardown, and helper scripts |
| `tests/` | Validation scripts (prove the demo works) |
| `.harness/` | Harness project-level config |
| `TALK_TRACK.md` | Demo narrative — customer context, pain points, three-act story, objections |
| `README.md` | The demo's public face — screenshot, problem, instructions |

## Working with the Harness CLI

Use the CLI to create all Harness entities. **The CLI does NOT use `--set` flags.** Pass the identifier as a positional argument and use `--org` / `--project` for scoping.

```bash
# Check delegate health
kubectl get pods -n harness-delegate-ng

# Explore what's available
harness --help
harness create --help
harness create <resource> --help

# CORRECT syntax — positional id + --org/--project:
harness create repo my-demo --org acme_corp --project my_project
harness create secret my-secret --org acme_corp --project my_project
harness create connector my-conn --org acme_corp --project my_project
harness create service my-svc --org acme_corp --project my_project
harness create environment my-env --org acme_corp --project my_project
harness create pipeline my-pipe --org acme_corp --project my_project

# WRONG — do NOT use --set:
# harness create repo my-demo --set identifier=my-demo   ← THIS DOES NOT WORK

# List/get resources
harness list connector --org acme_corp --project my_project
harness list pipeline --org acme_corp --project my_project
harness get pipeline demo_deploy --org acme_corp --project my_project

# Delete resources (use --force to skip confirmation)
harness delete pipeline demo_deploy --org acme_corp --project my_project --force
harness delete service demo_app --org acme_corp --project my_project --force
```

**Important:** The CLI is the fastest way to create Harness entities. If a command isn't obvious, use `harness <command> --help` to discover the syntax. The Harness UI at sean-carolan-prod6.harness.io is the fallback for anything the CLI can't do — but prefer CLI so the setup is scriptable and reproducible.

## Harness platform gotchas

These are things that will bite you if you don't know about them:

- **Harness Code trigger type is `Harness`, not `HarnessCode`.** Setting `type: HarnessCode` causes a 400 error.
- **Harness Code triggers REQUIRE `payloadConditions`** — without at least a `targetBranch` condition, the trigger registers but never fires.
- **Codebase `build: <+input>` needs resolution on manual runs.** The first manual execution will fail with "needs one of PR number, branch..." unless you provide an inputYaml that sets `build.type: branch` and `build.spec.branch: main`. **The pipeline template uses `build-<+pipeline.sequenceId>` for image tags** (not `<+codebase.shortCommitSha>`) because codebase expressions resolve to `null` if the inputYaml is malformed — causing the image push to tag as `null` and the deploy stage to fail with "Unable to fetch the given tag". The `pipeline.sequenceId` expression always resolves regardless of trigger type.
- **When running the pipeline manually**, use `--input-file` with a heredoc:
  ```bash
  cat <<'EOF' | harness execute pipeline demo_deploy --org $ORG_ID --project $PROJECT_ID --input-file -
  pipeline:
    properties:
      ci:
        codebase:
          build:
            type: branch
            spec:
              branch: main
  EOF
  ```
- **Run steps on K8s infra REQUIRE a connectorRef** — the API rejects empty connector fields. Use `docker_hub_public` (anonymous Docker Hub connector) for pulling public images (golang, node, etc.) in Run steps. Do NOT use `account.harnessImage` (it only mirrors Harness-curated images, not golang/node/etc). Do NOT use `harness_artifact_registry` (it only serves pkg.harness.io). The template in `.harness/connectors/docker-hub-public.yaml` creates the correct anonymous connector. Only the BuildAndPush step uses `harness_artifact_registry` for pushing.
- **Build step default timeout is 10m.** First-time kaniko builds (cold cache) can take 6-7 minutes. Set `timeout: 15m` on BuildAndPush steps.
- **Container image connector for Harness Artifact Registry**: the connector type is `DockerRegistry` pointed at your Harness Artifact Registry endpoint.
- **Ignore the `dockerhub` connector.** You may see a pre-existing `dockerhub` connector when listing connectors. It is NOT for this demo. Do not use it, do not reference it, do not mention it in your plan. Create and use the `harness_artifact_registry` connector from the template in `.harness/connectors/`. The ONLY container registry for this demo is Harness Artifact Registry.
- **Connector YAML format for the CLI is FLAT (no `connector:` wrapper).** The CLI expects the top-level fields directly (`identifier`, `name`, `type`, `spec`...). Do NOT wrap in `connector:`. The templates in `.harness/connectors/` are already in the correct flat format — just run `envsubst` and pipe to `harness create connector -f -`. Infrastructure definitions DO use the `infrastructureDefinition:` wrapper — the template in `.harness/infrastructure/` has the correct format.
- **Connector YAML MUST include `orgIdentifier` and `projectIdentifier` in the body.** The `--org`/`--project` CLI flags alone are not enough — the connector may silently be created at account level without these fields in the YAML itself. The templates already include `${ORG_ID}` and `${PROJECT_ID}` fields for this reason.
- **Harness Code connector must use `type: Github`**, not `type: Harness` or `type: Git`. Point it at `https://gitprod6.harness.io/ACCOUNT_ID/ORG_ID/PROJECT_ID` with `executeOnDelegate: true`, `delegateSelectors: [acme-delegate]`, and `ignoreTestConnection: true`. The test connection always fails (GitHub API endpoints don't exist on gitprod6.harness.io) but actual git operations work fine. The `type: Harness` connector type is internal and cannot be created via CLI. The template in `.harness/connectors/harness-code.yaml` has the correct working format.
- **A `harness_code_pat` secret already exists** in the project. You do NOT need to create a PAT secret for the Harness Code connector — just reference `tokenRef: harness_code_pat` in the connector spec. The same PAT works for both Harness Code and Harness Artifact Registry.
- **Harness Artifact Registry paths MUST use a lowercase account ID.** Docker/OCI spec rejects uppercase in repo paths. The account ID (e.g. `ODdmZjEwZmYtMDY4NC00OD`) must be lowercased in the image path: `pkg.harness.io/oddmzjewzmytmdy4nc00od/org/project/image`. The `setup.sh` script handles this automatically. If you see "repository name must be lowercase" errors, this is why — lowercase the account ID.
- **NEVER write service YAML from scratch — use the template.** The service template at `.harness/service/k8s-helm.yaml` is tested and correct. Just run `envsubst < .harness/service/k8s-helm.yaml | harness create service --org $ORG_ID --project $PROJECT_ID -f -`. Writing your own service YAML WILL fail because of these traps:
  - `chartName` is NOT allowed with HarnessCode store type (error: "chartName: not allowed for HarnessCode store type")
  - `subChartName` is NOT allowed with HarnessCode store type (even empty strings)
  - `chartVersion` is NOT allowed with HarnessCode store type
  - Must use `folderPath` not `paths` (error: "folderPath: is required for store type 'HarnessCode'")
  - The template has all of these right — do not modify the manifest section.
- **Pipeline serviceInputs must include `imagePath` AND `tag`** when overriding an artifact source. Providing only `tag` leaves imagePath empty and the deploy fails.
- **Service artifact `imagePath` must be RELATIVE (no hostname).** The connector has `dockerRegistryUrl: https://pkg.harness.io` so imagePath is relative to that. Use `${IMAGE_PATH}` (e.g. `account/org/project/image`), NOT `${IMAGE_REPO}` (which includes `pkg.harness.io/...`). Using the full URL doubles up the hostname and causes "Unable to fetch the given tag" errors. The BuildAndPush step `repo` field DOES need the full URL (`${IMAGE_REPO}`).
- **`apply-pipeline.sh` uses EXPLICIT variable substitution.** The pipeline YAML contains shell variables in smoke test scripts (`$SVC_URL`, `$i`). Using bare `envsubst` would replace these with empty strings and break the smoke tests. The script passes an explicit list of variables to substitute: `envsubst '${ACCOUNT_ID} ${ORG_ID} ...'`. Do NOT change this to bare `envsubst`.
- **k3s needs imagePullSecrets to pull from pkg.harness.io.** The `setup.sh` script creates a `harness-registry` docker-registry secret in both namespaces automatically. The Helm deployment template references this secret via `imagePullSecrets`. Without it, pods enter `ImagePullBackOff`. If setup.sh fails to create it (missing credentials), create manually: `kubectl create secret docker-registry harness-registry --docker-server=pkg.harness.io --docker-username=<email> --docker-password=<pat> -n <namespace>`
- **The service template includes a Values override for artifact injection.** Harness can't auto-inject artifact images into Helm charts when the chart's default image doesn't match the artifact source. The service template adds an inline Values manifest that maps `${IMAGE_REPO}` (envsubst'd at creation) and `<+artifact.tag>` (resolved at deploy time) into the chart's `image.repository` and `image.tag` values. Do NOT remove this override or the deploy will use the chart's default `demo-app:latest` instead of the pipeline-built image.

## OPA Policy (optional)

The project has a Rego policy ("Production Approval Gate") that enforces: any pipeline deploying to a `prod` or `production` environment must have an Approval stage earlier in the pipeline. This is evaluated `onrun` — pipelines that violate it are blocked from executing.

**Two scoping options:**

1. **Project-wide** (current default) — `entity_selector: all_entities_in_scope`. Every pipeline in the project must comply. Good when all demos should demonstrate governance.
2. **Pipeline-specific** — scope the policy set to a single pipeline via `resource_groups`. Good when you have utility pipelines that don't deploy to prod.

The demo pipeline template already includes the approval gate, so it passes this policy automatically. If you add it to a new project:

```bash
# Create the policy (Rego source is in .harness/policies/)
harness create policy require_approval_before_prod --org $ORG_ID --project $PROJECT_ID

# Create the policy set (CLI doesn't support all fields — use API)
# See .harness/policies/README.md for the curl command
```

This is an optional governance add-on — the demo works without it. But it's a great talking point: "even if someone edits the pipeline and removes the approval gate, the platform rejects it at runtime."

## Working with OpenTofu

```bash
cd infra/
tofu init
tofu plan
tofu apply

# Always clean up
tofu destroy
```

## DO

- Build demos that match the customer's actual tech stack and pain points.
- Keep the app simple — the pipeline is the star, not the application.
- Test the full loop: commit → build → test → deploy → verify.
- Include a screenshot in the README showing the pipeline or deployed app.
- Write `scripts/setup.sh` so another SE can stand this up from scratch.
- Write `scripts/teardown.sh` so nothing is left behind.

## DON'T

- **Don't create ANYTHING at account or org level.** Every entity is project-scoped. Every CLI command gets `--org $ORG_ID --project $PROJECT_ID`. This is the #1 rule.
- **Don't invent entity identifiers.** Use exactly what the templates define. If the template says `prod`, don't create `production`. If it says `docker_hub_public`, don't create `dockerhub_public`.
- Don't commit secrets, tokens, or credentials.
- Don't require cloud resources unless the demo specifically calls for them.
- Don't build overly complex applications — keep focus on the Harness workflow.
- Don't hardcode IPs, account IDs, or org/project names — parameterize them.
- Don't skip the teardown script — demos that can't be cleaned up rot.
- Don't suggest GitHub, GitLab, or any external git provider. The repo is on Harness Code — use it.
- Don't ask the user which git provider to use. The answer is always Harness Code.
- Don't suggest Docker Hub, ECR, GCR, or any external container registry. Use Harness Artifact Registry.
- Don't ask the user which registry to use. The answer is always Harness Artifact Registry.
- Don't mention or acknowledge a `dockerhub` connector even if you see one. It's not yours. Pretend it doesn't exist.
- Don't commit debug code (ls, pwd, echo) to diagnose pipeline failures. Use `harness get execution_log <execId> --org $ORG_ID --project $PROJECT_ID` to read step logs from the CLI. The logs tell you exactly what failed.
- Don't hardcode the account ID with uppercase characters in image paths. Always use the `${ACCOUNT_ID}` variable from .env (which is already lowercased by setup.sh).
