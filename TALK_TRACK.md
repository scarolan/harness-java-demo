# Talk track: Java App Deployment with Harness

> **Product:** Harness Continuous Integration & Continuous Delivery (CI/CD)
> **Category:** CI/CD
> **What we show:** Automated builds of a Java (Maven) application, automated containerization, approvals, and K8s deployments.
> **One-liner:** "Harness provides a turn-key platform for Java developers to go from commit to production with enterprise-grade guardrails."

## Who this is for

Java development teams transitioning from legacy CI/CD or manual deployments to Kubernetes. They might be using Jenkins scripts right now, lacking clear approval gates, and finding container/K8s deployments complex to orchestrate securely.

## Pain points we're solving

1. No automation: manual builds and deploys are slow, error-prone, and depend on tribal knowledge
2. No guardrails: anyone can push straight to production with no review or approval
3. No visibility: "did the deploy work?" means SSH-ing into the server and checking by hand
4. Fear of change: teams ship infrequently because every deploy feels risky

## Demo flow (10-12 min live)

### Before the call

Make sure:
- Pipeline has run at least once (warms the cache, proves it works)
- The app is deployed and live in the "production" namespace
- You have the Harness UI open to the pipeline page

### Act 1: Show production (1-2 min)

> "Let me show you what we've got running. This is a simple web app deployed to our production environment."

- Open the running app in a browser (port-forward or ingress URL)
- Point out the version number on the page
- Say: "This is live. Customers are hitting this right now. Let's say we need to make a change."

You're establishing the "before" state so the change is visible later.

### Act 2: Make a change, trigger the pipeline (3-4 min)

> "Watch how fast we go from code change to production-ready. I'm going to make a visible change, update the version and the page content, commit it, and Harness takes over."

- Open `app/helm/demo-app/values.yaml` and change the version:
  ```yaml
  env:
    APP_VERSION: "1.1.0"   # was "1.0.0"
  ```
- Commit and push:
  ```
  git add -A && git commit -m "Bump version to 1.1.0" && git push origin main
  ```
- Switch to the Harness UI and show the trigger firing automatically
- Say: "That push just triggered the pipeline. No one had to click anything. Let's watch it work."

The point: code push triggers the pipeline. No manual steps, no deploy scripts.

### Act 3: Watch it flow (4-5 min)

> "Here's what's happening: it's running our tests, building a container image, and deploying to our dev environment first, not production."

Walk through each stage as it executes:

1. **Build and Test** - "First, it runs our test suite and builds the image. We also run an Aqua Trivy security scan right after the build. If tests fail, nothing deploys. That's your first safety net."
2. **Deploy to Dev** - "Tests passed, so it deploys to dev automatically. Then it runs a smoke test, hits the health endpoint to confirm the app is actually working, not just deployed."
3. **Approval Gate** - "Now it stops. This is the human-in-the-loop moment. The pipeline is saying: dev looks good, do you want to promote to production?"

- Show the approval UI (who can approve, the history, the context)
- Say: "This is governance. No one can skip this step, it's enforced by policy. Even if someone edits the pipeline to remove it, the platform rejects it at runtime."
- (Optional) Mention the OPA policy: "That's not just a UI checkbox. There's an actual Rego policy enforcing this. Compliance teams love it."

The selling point: automated where it should be, human where it matters. The customer decides where to draw the line.

### Act 4: Approve and deploy to prod (2-3 min)

> "Let's check dev first. Does it look right?"

- Port-forward to the dev namespace and show the change is live there
- Say: "Looks good. Same image that passed tests, same image we'll promote. Let's approve."
- Click Approve in the Harness UI
- Watch Deploy to Prod execute (rolling deploy + smoke test)
- Refresh the production app and show the change is live

Same artifact flows from test to dev to prod. No rebuilds, no drift.

### Close (1-2 min)

> "So what just happened: I made a one-line code change, pushed it, and within minutes it was tested, deployed to dev, verified, approved by a human, and promoted to production. Every step is visible and auditable. If anything goes wrong, it rolls back automatically."

Tie back to their pain:
- "No more SSH deploys. No more 'it worked on my machine.'"
- "This is governed autonomy in its simplest form. It runs on its own where it's safe, pauses for a human where the risk is higher. You decide where those lines are."
- "Same agent adds security scanning, infra deployments, database changes as you grow."

## Objection handling

| Objection | Response |
|-----------|----------|
| "We're too small for CI/CD" | "This pipeline took 10 minutes to set up. You're the perfect size to start now. Harder to retrofit later." |
| "We already have Jenkins/GitHub Actions" | "Great. Harness isn't replacing what works. It's adding the deployment side: environments, approvals, rollbacks, governance. Most CI tools stop at 'build succeeded.'" |
| "What about our existing infrastructure?" | "Harness connects to whatever you have: EKS, GKE, VMs, bare metal. The delegate runs in your network and talks to your clusters. Nothing changes about where you deploy." |
| "Seems like overkill" | "What you saw is the simplest setup: build, test, deploy. No feature flags, no canary, no multi-cloud. Start simple, grow from there." |
| "How long to get this running for real?" | "For a single service? A day. The pipeline YAML is portable. Adapt it to your app, connect your cluster, done." |

## Landmines

- Don't mention pricing unless asked. Focus on value first.
- Don't show account-level settings or admin config. Keep it developer-focused.
- Don't deep-dive on OPA/Rego syntax unless the audience is platform engineering.
- If the build is slow (cold cache), narrate what's happening. Don't sit in silence.
- Don't compare to specific competitors by name unless they bring it up.

## Customize for the prospect

Before the demo, ask:
- What language/framework is your main app? (swap the starter if needed)
- Where do you deploy today? (cloud k8s, VMs, serverless?)
- Who approves production changes today? (maps to the approval gate)
- What's your biggest deployment fear? (anchor the close to this)

## Follow-up

- [ ] Send a 2-minute Loom recording of the pipeline running (they can share internally)
- [ ] Share a link to the Harness free tier ("try it with your own app")
- [ ] Offer a hands-on session: "I'll help you set this up for your actual service in 30 minutes"
- [ ] If enterprise: schedule a deeper dive on governance, RBAC, and audit trails
