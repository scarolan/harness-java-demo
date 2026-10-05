# OPA Policies

Optional governance policies for the demo project. These enforce pipeline standards at runtime.

## Production Approval Gate

**Policy:** `require_approval_before_prod.rego`
**What it does:** Blocks any pipeline from running if it deploys to a `prod` or `production` environment without an Approval stage earlier in the pipeline.

### Setup

```bash
source .env
export ORG_ID PROJECT_ID

# 1. Create the policy
harness create policy require_approval_before_prod --org $ORG_ID --project $PROJECT_ID

# Then paste the Rego source via the UI (Governance > Policies > edit)
# or use the API:
PAT="<your-pat-token>"
REGO=$(cat .harness/policies/require_approval_before_prod.rego)
curl -s -X POST "https://scdemo.harness.io/pm/api/v1/policies?accountIdentifier=$ACCOUNT_ID_ORIG&orgIdentifier=$ORG_ID&projectIdentifier=$PROJECT_ID" \
  -H "x-api-key: $PAT" \
  -H "Content-Type: application/json" \
  -d "$(jq -n --arg id "require_approval_before_prod" --arg name "Require approval before prod" --arg rego "$REGO" '{identifier: $id, name: $name, rego: $rego}')"

# 2. Create the policy set (project-wide)
curl -s -X POST "https://scdemo.harness.io/pm/api/v1/policysets?accountIdentifier=$ACCOUNT_ID_ORIG&orgIdentifier=$ORG_ID&projectIdentifier=$PROJECT_ID" \
  -H "x-api-key: $PAT" \
  -H "Content-Type: application/json" \
  -d '{
    "identifier": "production_approval_gate",
    "name": "Production Approval Gate",
    "type": "pipeline",
    "action": "onrun",
    "enabled": true,
    "description": "Requires an approval stage before any production deployment."
  }'

# 3. Link the policy to the policy set
curl -s -X PATCH "https://scdemo.harness.io/pm/api/v1/policysets/production_approval_gate?accountIdentifier=$ACCOUNT_ID_ORIG&orgIdentifier=$ORG_ID&projectIdentifier=$PROJECT_ID" \
  -H "x-api-key: $PAT" \
  -H "Content-Type: application/json" \
  -d '{
    "policies": [{"identifier": "require_approval_before_prod", "severity": "error"}]
  }'
```

### Scoping options

- **Project-wide** (default): `entity_selector: all_entities_in_scope` — every pipeline must comply
- **Pipeline-specific**: add `resource_groups` to target specific pipelines only

### Testing locally

```bash
opa test .harness/policies --v0-compatible
```
