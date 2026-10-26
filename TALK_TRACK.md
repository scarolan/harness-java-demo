# Talk Track: Java App — Security-First CI/CD with Harness

> **Product:** Harness CI/CD + STO + AIDA + Harness Code
> **Category:** Secure Software Delivery
> **What we show:** A pipeline that blocks vulnerable code from deploying, AI-assisted remediation, and (optionally) a full build-to-production flow with approval gates.
> **One-liner:** "Nothing deploys until security signs off — and AI helps your developers fix what it finds."

## Demo Modes

This demo supports two modes depending on the audience and time:

| Mode | Duration | Story | Best for |
|------|----------|-------|----------|
| **Security Gate** | 8-10 min | Pipeline blocks on SAST finding, AIDA suggests fix, AI reviews the PR | Security-focused prospects, AppSec teams, compliance conversations |
| **Full Deployment** | 15-18 min | Security Gate demo + approve the fix, merge, redeploy clean through to production | Platform engineering, full SDLC conversations, "show me everything" |

Both modes use the same pipeline. The difference is whether you stop at the security gate or continue through deployment.

---

## Who this is for

Teams that want security baked into their pipeline, not bolted on after. They might be running SAST scans that generate reports nobody reads, or catching vulnerabilities in production instead of at build time. They want developers to fix issues before code ships, not after.

## Pain points we're solving

1. **Security is an afterthought**: scans run but don't block anything — findings pile up in dashboards nobody checks
2. **Slow remediation**: developers find out about vulnerabilities days or weeks after they wrote the code
3. **No guardrails**: vulnerable code reaches dev, staging, even production because nothing enforces a quality gate
4. **Manual processes**: someone has to triage findings, file tickets, chase developers — it doesn't scale

---

## Mode 1: Security Gate (8-10 min)

### Before the call

Make sure:
- The XSS vulnerability exists on main (`IndexPage.render()` in IndexPage.java has no escaping)
- No open fix PRs (close/reject any leftover AIDA PRs so the demo is fresh)
- Pipeline has run at least once so the cache is warm (~2 min runs vs ~5 min cold)
- Harness Code repo settings are enabled: Secret Scanning, Vulnerability Scanning (block), AI Code Review

### Act 1: The Code and the Pipeline (2 min)

> "Let me show you what we've built. It's a simple Java web app — the app itself doesn't matter, what matters is what happens when we push code."

- Show the pipeline in the Harness UI: Build and Test → Security Scan → Deploy to Dev → Approval → Deploy to Prod
- Say: "Five stages. The security scan runs before ANY deployment. If it finds something serious, the pipeline stops dead."

### Act 2: The Block (3-4 min)

> "Let's trigger the pipeline and see what happens."

- Push a commit (or trigger manually)
- Watch Build and Test pass (~2 min)
- **Security Scan fails** — the SAST Scan step catches the XSS vulnerability
- Deploy to Dev, Approval, and Deploy to Prod are all **skipped**

> "See that? The build succeeded. Tests passed. But the security scanner found a High severity cross-site scripting vulnerability, and the pipeline refused to go further. Nothing deployed. Not to dev, not to staging, not to prod. The code is blocked right here."

- Click into the **Vulnerabilities tab** on the execution
- Show the finding: `java-html-string-concat`, High severity, CWE-79
- Click into it — show the code snippet, the file, the line number, the CWE reference

> "This isn't a report that sits in a dashboard. This is an enforced gate. The developer can't ignore it — the pipeline won't let them."

### Act 3: AI-Assisted Remediation (3-4 min)

> "Now here's where it gets interesting. The developer doesn't have to figure out the fix alone."

- Click the **Remediation** tab on the finding
- Show AIDA's suggested fix
- Click **"Create Pull Request"**
- Show the PR created on Harness Code (authored by "STO")

> "AIDA analyzed the vulnerability and generated a fix. One click creates a pull request. The developer reviews it, improves it if needed, and merges."

- Show the **AI Code Review** comments on the PR (Claude reviewing the AIDA-generated code)

> "And here's the second layer — an AI code reviewer automatically evaluates the fix. In this case it caught a missing import that the auto-fix missed. Multiple AI layers providing defense in depth."

**Note for the SE:** AIDA's code quality varies — it may suggest fixes with missing imports or suboptimal patterns. That's fine for the demo. Position it as "a starting point that gets the developer 80% there" and highlight the AI Code Review as the quality gate. For real remediation work, developers would use their IDE or Claude Code to generate production-quality fixes.

### Close (1 min)

> "So what just happened: a developer pushed code, the pipeline caught a security vulnerability before anything deployed, AI suggested a fix and opened a PR, and another AI reviewed it. The developer's job is to review and merge — not to discover, triage, and research the vulnerability."

Tie back to their pain:
- "No more security findings that pile up for weeks"
- "No more vulnerable code reaching production"
- "The pipeline enforces the gate — it's not optional"

---

## Mode 2: Full Deployment (15-18 min)

Run Mode 1 first (Acts 1-3). Then continue:

### Setup for Mode 2

To show a clean deployment, you need code on main that passes the SAST scan. Two options:

**Option A — Live merge (more dramatic, takes longer):**
- Review the AIDA PR, fix any issues, merge it
- The trigger fires a new pipeline run automatically
- This run passes the SAST scan and proceeds to deploy

**Option B — Pre-staged branch (faster, more reliable):**
- Have a `demo/clean` branch ready with the XSS fix already applied
- Run the pipeline against that branch
- It passes SAST and deploys through to approval

### Act 4: Clean Build Deploys (3-4 min)

> "Now the developer merged the fix. Let's see what happens when the code is clean."

- Show the new pipeline run passing Security Scan
- Watch Deploy to Dev succeed
- Show the smoke test passing

> "Clean code, clean scan, automatic deployment to dev. The smoke test hits the health endpoint to confirm the app is actually running, not just deployed."

### Act 5: Approval Gate (2-3 min)

> "Now the pipeline pauses. This is the human-in-the-loop moment."

- Show the Approval stage waiting
- Show who can approve, the approval history

> "This is governance. No one can skip this step — it's enforced by OPA policy. Even if someone edits the pipeline YAML to remove the approval, the platform rejects the execution at runtime."

- Approve
- Watch Deploy to Prod execute

### Act 6: Production (2-3 min)

> "Same container image that passed tests, passed the security scan, passed the smoke test in dev — that's what just went to production. No rebuilds, no drift."

- Show the app running in production
- Point out the version number matching

### Close (1-2 min)

> "From code push to production: automated builds, security scanning that actually blocks, AI-assisted remediation, human approval where it matters, and verified deployments. Every step is visible, auditable, and enforced."

### Optional: Failed Build, Explained (2 min)

Use a completed execution; don't run this live. Run #23 is the pre-baked failure. It ran the pipeline on the `demo/broken-health` branch, where one line in `App.java` changes the `/health` status from `"healthy"` to `"ok"`.

- Open the failed execution and show the red **Build and Test** stage with every later stage skipped
- Click **Analyze Error**

> "When a build breaks, someone usually scrolls through six hundred lines of Maven output. Here the platform reads the log and tells you what happened: the health endpoint now says 'ok', the test expects 'healthy', here's the file and line, and here are the two ways to fix it."

- Point out that it also ruled out the environment: the app started and stopped normally, so it isn't an infrastructure problem

> "That's the difference between 'the build failed' and 'here's why, and here's the fix.'"

**Note for the SE:** The analysis reads only the log, so it's only as good as the log. The `/health` test prints the response body on failure for this reason. With a bare `assertTrue`, the analysis can only guess.

### Optional: Faster Builds and Coverage (2 min)

Use completed executions; don't run this live. Build and Test runs on Harness Cloud (Linux/Arm64) with Build Intelligence, Cache Intelligence and Test Intelligence on.

- Open run #58 (`QBbDFUxBR12LeJbJdRpMJA`) and click into **Build and Test**. It rebuilt a commit that changed no Java, so Build Intelligence restored the whole Maven build from cache and skipped the tests. Point out the time-saved badge on the stage (about a minute)

> "Most commits don't touch most of the code. Harness remembers what it already built and tested, so this build skipped work it had already done. On a real codebase that's minutes per build, every build, with nothing to set up: the build machines are Harness Cloud."

- Open run #59 (`RAgrwGAARWWEJHt-VCdGnA`), where a new test was added, so the build ran for real. Show the **Tests** tab (13 tests) and the **Coverage** tab, which JaCoCo fills in

> "When code does change, the tests run and coverage is tracked on every build, so you see the trend, not a number someone pasted into a wiki."

**Note for the SE:** Test Intelligence is on and picks the right tests (for a change to `Uptime.java` it selects only the Uptime and App tests), but on Harness Cloud it still runs all of them. That's a Harness bug that's been reported; see `.harness/stages/demo_build_and_test/README.md`. Don't promise test skipping from this demo yet.

---

## Objection handling

| Objection | Response |
|-----------|----------|
| "We already scan but findings just pile up" | "That's the difference between scanning and enforcing. A scan that doesn't block is just a report. This pipeline won't deploy until the code is clean." |
| "Our developers will hate being blocked" | "They hate finding out about vulnerabilities in production more. The fix is right there — AI suggests it, they review and merge. Shift left means fix early when it's cheap, not fix later when it's an incident." |
| "We use GitHub/GitLab, not Harness Code" | "AIDA's PR creation works with GitHub, GitLab, and Bitbucket too. The security scanning and enforcement work with any git provider." |
| "Is the AI fix any good?" | "It's a starting point — gets developers 80% there. The AI code reviewer catches issues the auto-fix misses. For complex fixes, developers use their IDE. The value is speed: finding + suggested fix + PR in seconds, not hours of triage." |
| "We already have Jenkins/GitHub Actions" | "Great for builds. Harness adds the deployment side: environments, approvals, rollbacks, governance, and now security enforcement. Most CI tools stop at 'build succeeded.'" |
| "What about false positives blocking the pipeline?" | "You can set exemptions for specific findings — an approved false positive won't block future runs. The exemption workflow has its own approval process so it's auditable." |

## Landmines

- Don't deep-dive on which AI model AIDA uses — the answer is "we leverage multiple providers" and you can't override it
- Don't promise AIDA auto-fix via API or MCP — it's UI-only as of now
- If AIDA's suggested fix has obvious errors (missing imports, etc.), lean into it: "This is why we have the AI code reviewer as a second layer"
- Don't sit in silence during the build — narrate what's happening
- Don't show Test Intelligence skipping tests: on this demo it selects them but still runs every test (a reported Harness bug)
- Don't compare to specific competitors by name unless they bring it up
- Don't show account-level settings or admin config

## Customize for the prospect

Before the demo, ask:
- What language/framework is your main app? (the SAST rules can be customized)
- Where do you deploy today? (cloud k8s, VMs, serverless?)
- Do you have security scanning today? Does it block deployments? (anchor the "enforcement" message)
- Who's responsible for fixing vulnerabilities? (maps to the remediation story)
- What's your biggest deployment fear? (anchor the close to this)

## Making the demo repeatable

**Key principle:** The XSS vulnerability must stay on main. Never merge AIDA fix PRs into main.

After each demo:
1. Close/reject any open AIDA PRs
2. Delete the fix branches AIDA created
3. Verify the vulnerability still exists: `grep -n "getVersion\|getHostname" app/src/main/java/demo/IndexPage.java` — should show raw `.replace()` without `escapeHtml()`
4. The pipeline trigger may have fired from the demo — that's fine, it'll fail at SAST as expected

For Mode 2 full deployment demos, use a pre-staged `demo/clean` branch or merge-then-revert workflow.

Never merge `demo/broken-health`. It exists only to produce a failed execution. If it falls behind `main`, rebase it and keep the single `App.java` change.

## Follow-up

- [ ] Send a screenshot of the pipeline blocked at Security Scan (the red stage is visual gold)
- [ ] Share a link to the Harness free tier
- [ ] Offer a hands-on session: "I'll help you set this up for your actual repo in 30 minutes"
- [ ] If security-focused: schedule a deeper dive on STO scanner integrations, exemption workflows, and OPA policies
- [ ] If enterprise: add governance, RBAC, audit trails, and compliance reporting to the follow-up
