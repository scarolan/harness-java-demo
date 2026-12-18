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

# Triggers (executorInfo is V2 API metadata, not trigger YAML)
for trigger in on-push-main on-pull-request; do
  envsubst '${ORG_ID} ${PROJECT_ID} ${REPO_NAME}' < .harness/trigger/$trigger.yaml > /tmp/$trigger.yaml
  ~/git_repos/se-account-setup-scdemo/scripts/trigger-executor.sh scdemo "$ORG_ID" "$PROJECT_ID" \
    java_demo "$(echo "$trigger" | tr - _)" agent_llm_gateway /tmp/$trigger.yaml
done
```

## Contents

- `connectors/harness-code.yaml` — Harness Code git connector, from before the move to GitHub (2026-12-17). The pipeline, service and triggers now use the org connector `org.github`
- `connectors/docker-hub-public.yaml` — Anonymous Docker Hub connector (for pulling public images in CI Run steps)
- `service/k8s-helm.yaml` — Kubernetes service with Helm chart from GitHub (`org.github`) + DockerRegistry artifact
- `environment/dev.yaml` — PreProduction environment definition
- `environment/prod.yaml` — Production environment definition
- `infrastructure/k8s-demo.yaml` — k8s infra def for dev (demo namespace)
- `infrastructure/k8s-prod.yaml` — k8s infra def for prod (`PROD_NAMESPACE`)
- `trigger/on-push-main.yaml` — GitHub push-to-main trigger
- `trigger/on-pull-request.yaml` — GitHub PR trigger for the CI stages
- `teardown-manifest.yaml` — tracks entities for cleanup (maintained during setup)
