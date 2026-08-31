# Build stage
FROM pkg.harness.io/eerjnxtns4grlg5vnnjzuw/dotnet-base/sdk:9.0 AS build
WORKDIR /src

COPY DemoApp.csproj .
RUN dotnet restore

COPY . .
RUN dotnet publish DemoApp.csproj -c Release -o /app/publish /p:UseAppHost=false

# Runtime stage
FROM pkg.harness.io/eerjnxtns4grlg5vnnjzuw/dotnet-base/aspnet:9.0-alpine
WORKDIR /app

ENV PORT=8080
EXPOSE 8080

COPY --from=build /app/publish .

ENTRYPOINT ["dotnet", "DemoApp.dll"]
