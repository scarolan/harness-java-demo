# .harness/

Harness entity templates for this demo. Apply them with envsubst + CLI:

```bash
source .env
export ACCOUNT_ID ACCOUNT_ID_ORIG ORG_ID PROJECT_ID REPO_NAME K8S_CONNECTOR DOCKER_CONNECTOR DEMO_NAMESPACE ENV_REF SERVICE_REF INFRA_DEF INFRA_DEF_PROD PROD_NAMESPACE IMAGE_REPO IMAGE_PATH

# Connectors (flat format — no wrapper). The Artifact Registry connector is org-level
# (org.harness_artifact_registry, from se-account-setup), so it isn't created here.
envsubst < .harness/connectors/harness-code.yaml | harness create connector --org $ORG_ID --project $PROJECT_ID -f -
envsubst < .harness/connectors/docker-hub-public.yaml | harness create connector --org $ORG_ID --project $PROJECT_ID -f -

# Service (has service: wrapper)
envsubst < .harness/service/k8s-helm.yaml | harness create service --org $ORG_ID --project $PROJECT_ID -f -

# Environments (has environment: wrapper)
envsubst < .harness/environment/dev.yaml | harness create environment --org $ORG_ID --project $PROJECT_ID -f -
envsubst < .harness/environment/prod.yaml | harness create environment --org $ORG_ID --project $PROJECT_ID -f -

# Infrastructure definitions (has infrastructureDefinition: wrapper)
envsubst < .harness/infrastructure/k8s-demo.yaml | harness create infrastructure --org $ORG_ID --project $PROJECT_ID -f -
envsubst < .harness/infrastructure/k8s-prod.yaml | harness create infrastructure --org $ORG_ID --project $PROJECT_ID -f -

# Pipeline
./scripts/apply-pipeline.sh

# Trigger (has trigger: wrapper)
envsubst < .harness/trigger/on-push-main.yaml | harness create trigger --org $ORG_ID --project $PROJECT_ID -f -
```

## Contents

- `connectors/harness-code.yaml` — Harness Code git connector, from before the move to GitHub (2026-12-17). The pipeline, service and triggers now use the org connector `org.github`
- `connectors/docker-hub-public.yaml` — Anonymous Docker Hub connector (for pulling public images in CI Run steps)
- `service/k8s-helm.yaml` — Kubernetes service with Helm chart from GitHub (`org.github`) + DockerRegistry artifact
- `environment/dev.yaml` — PreProduction environment definition
- `environment/prod.yaml` — Production environment definition
- `infrastructure/k8s-demo.yaml` — k8s infra def for dev (demo namespace)
- `infrastructure/k8s-prod.yaml` — k8s infra def for prod (`PROD_NAMESPACE`)
- `trigger/on-push-main.yaml` — Webhook trigger for push to main branch
- `teardown-manifest.yaml` — tracks entities for cleanup (maintained during setup)
