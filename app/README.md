# Go Starter

A minimal Go HTTP service with health and version endpoints. Designed to be the "app" in a Harness CI/CD demo — simple enough to understand in 30 seconds, complete enough to demonstrate real pipeline behavior.

## What's included

- `cmd/server/main.go` — entry point
- `internal/handler/` — HTTP handlers with tests
- `Dockerfile` — multi-stage build, `FROM scratch` final image (~7MB)
- `helm/demo-app/` — Helm chart for k8s deployment

## Usage

```bash
# Copy into your demo
cp -r starters/go/. app/

# Run locally
cd app && go run ./cmd/server

# Run tests
go test ./...

# Build container
docker build -t demo-app:latest .

# Deploy to local k8s
helm upgrade --install demo-app helm/demo-app -n demo --create-namespace
```

## Endpoints

| Path | Description |
|------|-------------|
| `/` | HTML index page |
| `/health` | JSON health check (used by k8s probes) |
| `/version` | JSON version + hostname |

## Customization

- Set `APP_VERSION` env var to control reported version
- Set `PORT` env var to change listen port (default: 8080)
- Extend with your own endpoints in `internal/handler/`
