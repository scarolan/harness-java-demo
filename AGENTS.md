# AGENTS.md

The canonical agent context for this repo is [`CLAUDE.md`](./CLAUDE.md).

If your tool doesn't read `CLAUDE.md` by default, treat this file and `CLAUDE.md` as equivalent.

## Quick orientation

- **What this repo is**: Java Demo pipeline for `acme_corp/web_apps` — security-first CI/CD with AI analysis
- **Agent instructions**: [`CLAUDE.md`](./CLAUDE.md)
- **Pipeline (resolved)**: [`pipelines/java-demo.yaml`](./pipelines/java-demo.yaml)
- **Pipeline (templated)**: [`pipelines/deploy-templated.yaml`](./pipelines/deploy-templated.yaml)
- **Talk track**: [`TALK_TRACK.md`](./TALK_TRACK.md)
- **Application**: [`app/`](./app/)
- **Semgrep rules**: [`.semgrep.yml`](./.semgrep.yml)

## Key context

- Pipeline changes must be pushed via git (Harness UI save is broken — 80scm bug)
- This demo is shared with AEs who walk through Pipeline Studio but never run pipelines
- Org-level resources (templates, connectors) are managed in `harness-account-bootstrap`, not here
