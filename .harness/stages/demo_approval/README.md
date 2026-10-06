# Demo - Approval

Manual approval gate that pauses the pipeline until a human approves.

Org-level template (`org.demo_approval`, version `v1`), defined in `harness-account-bootstrap` (`modules/organization/main.tf`). Change it there and run `terraform apply`.

## When to use

Place between dev and prod deploy stages to demonstrate governance and "human in the loop" controls. Required by the OPA policy if deploying to a `prod` environment.

## Template inputs

| Input | Where | Description |
|-------|-------|-------------|
| `approval.timeout` | Approval step | How long to wait (e.g. `1d`, `4h`) |
| `approval.spec.approvalMessage` | Approval step | Message shown to the approver |
| `approval.spec.approvers.userGroups` | Approval step | Who can approve (e.g. `["_project_all_users"]`) |

## Behavior

- Pipeline pauses and sends a notification
- Any member of the specified user group(s) can approve or reject
- On timeout: pipeline fails
- On reject: pipeline fails (no rollback needed — nothing was deployed yet)

## Demo talking point

"No code reaches production without explicit human approval. The platform enforces this — even if someone edits the pipeline YAML to remove this gate, our OPA policy blocks execution."
