# Python Starter

A minimal Flask HTTP service with health and version endpoints. Designed to be the "app" in a Harness CI/CD demo — simple enough to understand in 30 seconds, complete enough to demonstrate real pipeline behavior.

## What's included

- `app.py` — Flask application and HTTP handlers
- `test_app.py` — unit tests
- `Dockerfile` — multi-stage build using `python:3.12-slim` and gunicorn
- `helm/demo-app/` — Helm chart for k8s deployment

## Usage

```bash
# Copy into your demo
cp -r starters/python/. app/

# Run locally
cd app && pip install -r requirements.txt && python app.py

# Run tests
pytest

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
- Extend with your own endpoints in `app.py`
