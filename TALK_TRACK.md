# Talk Track: Java App — From Finding to Verified Fix

> **Products:** Cosmos + Harness CI/CD + STO + Harness Worker Agents
> **Category:** Governed software delivery and vulnerability remediation
> **What we show:** Cosmos prepares and tests a dependency fix; Harness independently verifies the PR and optionally delivers it through dev and a production approval.
> **One-liner:** "Cosmos writes the fix. Harness verifies and delivers it. People approve the important decisions."

## The story

Security scanners find vulnerabilities faster than developers can research, patch, test, and review them. The bottleneck is remediation work, not another finding in a dashboard.

This demo starts with one confirmed dependency finding and follows it through engineering work, independent verification, and delivery. It does not claim that an agent should merge its own code or deploy itself to production.

| Who or what | Job in this demo |
|---|---|
| **Harness STO** | Establishes the dependency finding and affected artifact |
| **Cosmos Java Vulnerability Remediator** | Selects a minimal fix, edits the Maven manifest, runs tests, and prepares a draft PR |
| **Harness CI and STO** | Independently build, test, scan, and report status checks on the PR |
| **Harness AI Security Analyst** | Explains the remaining SAST findings and gives a risk verdict |
| **Harness CD and OPA** | Deliver the merged artifact and enforce the production approval |
| **The developer** | Approves the exact version, approves publishing, reviews the PR, merges, and approves production |

## Demo modes

| Mode | Duration | Story | Best for |
|------|----------|-------|----------|
| **Finding to Verified PR** | 10–15 min | STO finding → Cosmos proposal → tested patch → draft PR → Harness checks | Security, AppSec, developer productivity, AI-assisted engineering |
| **Finding to Production** | 20–25 min | The first mode, then merge → dev deploy and smoke test → production approval | Platform engineering and full-SDLC conversations |

The first mode is the complete remediation story. The second adds delivery; it needs the local delegate and a working Kubernetes cluster.

---

## Before the call

### Fixture

The branch `demo/commons-text-vulnerability` adds `org.apache.commons:commons-text:1.9`
in `app/pom.xml`. [CVE-2022-42889 / GHSA-599f-7c49-w659](https://osv.dev/vulnerability/GHSA-599f-7c49-w659)
affects the 1.x line before 1.10.0. The smallest fix is 1.10.0. The library is an inventory
fixture; the demo does not execute an exploit or show a payload.

**Main stays clean.** The vulnerability branch has a PR to `main` whose initial Trivy failure is
the evidence, but you do not merge that red PR. Cosmos opens a separate remediation PR targeting
the vulnerability branch. After that green remediation PR merges, the PR to `main` contains the
fixed 1.10.0 dependency and can go green.

Check that:

- The vulnerability branch pins 1.9 and its PR to `main` is open and unmerged
- There is no open PR already remediating Commons Text—the expert correctly treats one as a duplicate
- A recent Harness run shows the Trivy finding, so you have a fallback if the live scan is slow

### Cosmos

- Space: `sean-carolan`
- Expert: **Java Vulnerability Remediator**
- Environment: **java-remediation**, containing only `scarolan/harness-java-demo` and the Java 25/Maven toolchain
- Start a new session; don't reuse a session that already has approval for another version or patch

The expert is intentionally limited to dependency remediation in this repository. It needs two separate approvals: the exact version before local patching/tests, then publishing after the results are known.

### Harness

- `PIPE_HARNESS_ANNOTATIONS` must be enabled for this account before the Annotations tab will show cards; `hcli annotate` stores them locally either way
- The GitHub PR and push triggers are enabled on `java_demo`
- The local delegate is healthy for Semgrep and deployment stages
- The latest successful PR and full-pipeline runs are available as fallbacks; see `CLAUDE.md` for the current pre-baked runs

Distinguish the gates: Aqua Trivy fails on a Critical finding and stops that run before deployment. The Semgrep stage records findings and the AI Security Analyst can return WARN while the pipeline continues; do not claim that SAST currently blocks deployment.

---

## Mode 1: Finding to Verified PR

### Act 1: Start with the finding, not the agent (1–2 min)

Open the Aqua Trivy results from a recent `java_demo` execution. Show Commons Text 1.9, CVE-2022-42889, and the fixed version 1.10.0.

> "Your scanner already found the problem. Finding it isn't the bottleneck anymore; fixing it safely is. A developer would normally check the advisory, choose a compatible upgrade, inspect transitive dependencies, run the tests, and prepare a PR. I'm going to hand that engineering work to Cosmos."

Keep this factual: the finding is a dependency inventory match. Don't claim that the demo application is exploitable or under attack.

### Act 2: Cosmos proposes before it touches anything (2–3 min)

Open the Java Vulnerability Remediator and paste:

```text
Investigate CVE-2022-42889 in scarolan/harness-java-demo on branch
demo/commons-text-vulnerability. The app pins
org.apache.commons:commons-text:1.9 in app/pom.xml. OSV/GHSA-599f-7c49-w659 says
1.5 through versions before 1.10.0 are affected and 1.10.0 is fixed. Propose the
smallest supported fix and a validation plan. Read-only: do not edit, install, test,
push, or open a PR.
```

Show that the response distinguishes evidence from assumptions and names the exact version, file, and checks.

> "Notice the permission boundary. A finding is not approval to change code. The expert investigates first and proposes an exact version."

If it reports a duplicate, missing evidence, or an inapplicable finding, believe it. Don't coax it into making a change anyway.

### Act 3: Approve the exact patch, then review the evidence (3–5 min)

Once the proposal is 1.10.0, reply:

```text
Approve upgrading only org.apache.commons:commons-text from 1.9 to 1.10.0 in
app/pom.xml, based on demo/commons-text-vulnerability. Record the baseline, apply
that change, and run the dependency-tree and clean verify checks in your instructions.
Do not push or open a PR.
```

The expert records the baseline, changes the version, checks the resolved dependency tree, and runs `mvn -B -f app/pom.xml clean verify` before and after.

Show the small diff and actual test output. If the baseline or patched build fails, stop and show the blocker instead of calling the patch verified.

> "This is the inner-loop work Cosmos is good at: editing, resolving dependencies, running tests, and iterating in the repository. The result isn't a chat answer—it's a tested patch with evidence."

### Act 4: Publishing is a separate decision (1 min)

After reviewing the successful checks, reply:

```text
The diff and test results are approved. Create the draft PR from your fresh Cosmos
branch to demo/commons-text-vulnerability exactly as proposed. Publishing may start
Harness CI. Do not mark it ready or merge it.
```

Open the draft PR in GitHub. Show the dependency change, test evidence, remaining uncertainty, and Cosmos session link.

> "A passing local test doesn't publish anything by itself. I approved the exact version first, and I've separately approved this draft PR. The expert cannot merge it or push to main."

### Act 5: Harness independently verifies the AI-authored change (4–6 min)

The PR trigger runs Build and Test, Grype Scan, Supply Chain, Security Scan, and AI Security Analyst without deploying. Follow the GitHub status checks into Harness.

Show:

- Maven build and test results; Test Intelligence and coverage when they add something useful
- The new container scan and its dependency evidence; Grype and Trivy findings grouped and de-duplicated by STO
- The **Supply Chain** tab: the image and digest, **Download SBOM**, SBOM score, and dependency risk summary
- The **Annotations** card with source and artifact evidence, and the **Coverage** report
- The Semgrep findings and AI Security Analyst verdict
- The PR checks reporting back to GitHub

> "Cosmos did the development work, but we don't take its word for it. Harness applies the same CI and security checks to AI-authored code as to human-authored code, and the evidence lands on the PR where the reviewer already works."

> "We also have the artifact's bill of materials. This is the exact image we built: its digest,
> its components, and its supply-chain risk summary—not a scan detached from the release."

The dependency fix does not necessarily eliminate unrelated SAST findings. A WARN verdict is not a claim of zero vulnerabilities. If the remaining findings are a distraction, show the dependency evidence and say that the analyst is assessing the separate SAST results.

### Close

> "The developer didn't research, type, and test the remediation by hand. Cosmos prepared the patch; Harness independently verified it. The developer still controls the version, publication, and merge. That's governed remediation, not autonomous deployment."

---

## Mode 2: Finding to Production

Continue only after the PR checks are complete and the delegate is healthy.

### Act 6: Review the two merge boundaries (2 min)

First mark the Cosmos remediation draft ready and merge it **into
`demo/commons-text-vulnerability`**, not directly into `main`.

> "This is still a normal engineering decision. The PR is the boundary between the agent's work and the feature branch."

That merge updates the original vulnerability PR to `main`: it now adds Commons Text 1.10.0,
not the vulnerable 1.9. Wait for its Harness checks to go green. Then merge that PR to `main`.

The merge to `main` triggers the full `java_demo` pipeline. Do not start another copy by hand.

### Act 7: Deliver to dev and verify the running app (4–6 min)

Show the build, image push to Harness Artifact Registry, deployment to `java-demo-dev`, and smoke test.

Open the **Resilience** stage and its dev-only health probe.

> "After the smoke test, Resilience Testing checks the running dev service again through a
> scoped HTTP probe. It never touches the production namespace."

> "The merged commit goes through the full delivery path. Harness builds and records the artifact, deploys it, and checks the running application—not just the YAML."

### Act 8: Production stays human-approved (2–4 min)

Show the approval stage and the OPA-enforced requirement for approval before production. Approve it yourself, then show the production deployment and smoke test.

> "Cosmos has no authority here. The production approval belongs to the release process. OPA also rejects a pipeline variant that tries to deploy to production without it."

### Final close

> "From a confirmed finding to a tested fix, an independently verified PR, and an approved deployment: Cosmos removes remediation toil, Harness supplies verification and delivery guardrails, and people remain accountable for the important decisions."

---

## Optional moments

### Failed build, explained

Use the pre-baked `demo/broken-health` execution listed in `CLAUDE.md`. Open **Analyze Error**.

> "Harness reads the failed test log and identifies the endpoint mismatch, file, and possible fixes. The analysis is only as good as the log; this test prints the response body so the evidence is there."

### Governance block

Use the pre-baked `demo/no-approval` execution. It is rejected before deployment because no Approval stage precedes production. Never merge that branch.

### Test Intelligence and coverage

Use the current `demo/tests-and-coverage` execution listed in `CLAUDE.md`. Show the selected and skipped tests and the coverage report. Don't quote doubled totals from the test report; the report counts some tests twice.

## Objection handling

| Objection | Response |
|---|---|
| "Why not let the agent merge a passing fix?" | "A draft PR and independent checks make the boundary explicit. This demo keeps merge and production approval with people; a customer can choose a different policy for low-risk changes." |
| "Does this replace developers?" | "It removes research, routine edits, dependency inspection, and test execution. Developers still judge compatibility, risk, and whether to ship." |
| "How is this different from a suggested fix in a scanner?" | "Cosmos works in the repository: it edits, resolves dependencies, runs the build and tests, and prepares the PR. Harness then verifies the result independently." |
| "Is the STO-to-Cosmos handoff automatic?" | "Not in this demo. We paste a confirmed finding into Cosmos. An automatic, correlated handoff would be a separate integration; don't present it as already built." |
| "Do green checks mean the application has no vulnerabilities?" | "No. They mean the listed checks passed for this revision. Coverage, scanner scope, residual findings, and runtime risk still matter." |
| "We use GitHub, not Harness Code" | "That's exactly this setup. The repository and PRs are on GitHub; Harness clones through a connector and reports checks back to the PR. Harness Code isn't required." |
| "Can it remediate every vulnerability?" | "This expert is deliberately scoped to Java dependency upgrades. Major upgrades, code changes, false positives, and unavailable fixed versions require more evidence or a different workflow." |

## Landmines

- Don't call this self-healing production or fully autonomous remediation
- Don't claim a live STO → Cosmos integration; the handoff is manual
- Don't execute an exploit or present the unused fixture as proof of exploitability
- Don't approve a version the expert hasn't proposed and justified
- Don't ask the expert to bypass a failed baseline, skip tests, push to main, merge, or deploy
- Don't promise that all findings disappear or that WARN means clean
- Don't use the old Harness Code secret-scanning, AI Code Review, or STO-authored-PR steps
- Never merge the initial red vulnerability PR; merge the green Cosmos PR into its branch first, then wait for the PR to `main` to go green
- Don't start a duplicate pipeline while the PR or merge trigger is already running one
- Don't give the full-deployment mode while the delegate is unhealthy

## Making the demo repeatable: weekly reset

Use the reset helper. It is a state machine, so it won't create a duplicate PR or overwrite an
in-progress remediation:

```bash
scripts/reset-cosmos-demo.py --status
scripts/reset-cosmos-demo.py
```

After the fixed PR to `main` merges, `main` contains Commons Text 1.10.0. The first helper run
creates a **green cleanup PR** that removes that dependency. This is necessary: otherwise the
next remediation would produce an empty PR to `main`.

1. Merge the cleanup PR when its checks are green. Its merge starts the normal main pipeline,
   but you don't need to approve production just for the reset
2. Run `scripts/reset-cosmos-demo.py` again. It recreates
   `demo/commons-text-vulnerability` from clean `main` with Commons Text 1.9 and opens a fresh
   evidence PR to `main`
3. Keep that red evidence PR unmerged. Start a **new Cosmos session** and repeat the
   exact-version and publishing approvals; don't reuse the previous session
4. If the helper finds an open remediation or fixture PR, it stops with the next action instead
   of overwriting it

The helper uses a temporary worktree. It never edits your current checkout, pushes to `main`,
marks a PR ready, merges, starts a Harness run directly, or approves a gate. Old Harness runs
stay available as fallbacks, and the running app needs no reset.

Keep `demo/no-approval`, `demo/broken-health`, and `demo/tests-and-coverage` unmerged and rebase
them when their supporting pipeline or app changes. Check the delegate before a live demo.

The Cosmos expert's source bundle and Java environment are in `se-account-setup-scdemo` under `cosmos/`.

## Follow-up

- [ ] Share the draft PR and its Harness evidence
- [ ] Offer a working session on one real dependency finding in the prospect's repository
- [ ] For security teams: discuss scanner coverage, exemptions, policy, and audit evidence
- [ ] For platform teams: discuss PR governance, artifact promotion, OPA, and deployment approvals
- [ ] If they want automatic remediation intake, scope that integration honestly rather than implying this demo already has it
