# demo-app

demo-app is ACME's customer workbench: one Java service (Javalin, JDK 25) that
renders a workbench page in four industry skins (Financial, Health,
Manufacturing, Retail), a live canary panel and a signed release passport.

| | |
|---|---|
| **Owner** | Customer Experience |
| **System** | Customer Workbench, in the Digital Channels domain |
| **Repository** | [scarolan/harness-java-demo](https://github.com/scarolan/harness-java-demo) |
| **Pipeline** | `java_demo` in `acme_corp/web_apps` |
| **Image** | `scdemo.harness.io/oci/docker/harness-java-demo`, by digest |
| **Runs on** | Kubernetes, namespaces `java-demo-dev` and `java-demo-prod` |
| **API** | `workbench-api` (see the API tab) |

## Working on it

```bash
cd app && mvn -B clean verify     # unit tests, coverage gate, packaging
```

Open a pull request against `main`. The PR run builds, tests and scans the
change. Merging to `main` runs the full release path, described in
[How a change ships](release-path.md).

Dependency upgrades that fix a CVE can come from the Cosmos Java Vulnerability
Remediator: it opens a draft pull request with the exact version change and
the test evidence, and a person reviews and merges it.
