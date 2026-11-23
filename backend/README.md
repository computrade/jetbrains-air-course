# Computrade Lite – back end

Spring Boot 4.2.0 (Spring Framework 7.1), Java 25, Gradle 9.9.2, PostgreSQL 18 + pgvector.
The API is spec-first: `api/openapi.yaml` is the contract; server interfaces are generated
into `build/generated/openapi` at build time.

## Prerequisites

- Docker (with Compose v2)
- A JDK to start Gradle (17+). The Java 25 toolchain is downloaded automatically on first build.

## Run

Start the database, then the app. Run all commands from `backend/`.

**Windows (PowerShell / cmd)**
```powershell
docker compose up -d
.\gradlew.bat bootRun
```

**macOS / Linux**
```bash
docker compose up -d
./gradlew bootRun
```

Check it: `curl http://localhost:8080/api/ping` → `{"status":"ok"}`

## Build and test

```bash
./gradlew build          # Windows: .\gradlew.bat build
```

## Configuration

Database settings are hardcoded (course project, no secrets): they live in `compose.yaml` and
`src/main/resources/application.yml` and must be kept in sync. Current values:
`localhost:5432`, database `computrade_lite_db`, user `demouser`, password `demopassword`.

## Stop

```bash
docker compose down        # add -v to also delete the database volume
```
