# .NET 9 Starter

A minimal ASP.NET Core (.NET 9) minimal API service with health and version endpoints. Port of `starters/go/` — identical browser output and behavior. Designed to be the "app" in a Harness CI/CD demo.

## What's included

- `Program.cs` — single-file minimal API entry point
- `DemoApp.csproj` — project file targeting `net9.0`
- `Tests/` — xUnit integration tests using `WebApplicationFactory`
- `Dockerfile` — multi-stage build with `mcr.microsoft.com/dotnet/sdk:9.0` and `mcr.microsoft.com/dotnet/aspnet:9.0-alpine`

## Usage

```bash
# Copy into your demo
cp -r starters/dotnet/. app/

# Run locally
cd app && dotnet run

# Run tests
dotnet test

# Build container
docker build -t demo-app:latest .
```

## Endpoints

| Path | Description |
|------|-------------|
| `/` | HTML index page |
| `/health` | JSON health check (used by k8s probes) |
| `/version` | JSON version + hostname |
| `/static/` | Static file serving |

## Customization

- Set `APP_VERSION` env var to control reported version (default: `dev`)
- Set `PORT` env var to change listen port (default: `8080`)
