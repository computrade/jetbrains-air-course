# Computrade Lite frontend

This React and TypeScript skeleton checks the back end with `GET /api/ping`. The
Vite development server proxies `/api` to `http://localhost:8080`, so the back
end must be running for the page to show `Backend: ok`.

## Prerequisites

- Node.js `26.13.1` (Active LTS), selected by `.nvmrc`
- npm bundled with Node.js
- The back end running on port `8080`

## Windows (PowerShell)

In one terminal, start the back end from the repository root:

```powershell
cd backend
docker compose up -d
.\gradlew.bat bootRun
```

In a second terminal, install and start the frontend:

```powershell
cd frontend
nvm install 26.13.1
nvm use 26.13.1
npm ci
npm run dev
```

## macOS and Linux

In one terminal, start the back end from the repository root:

```sh
cd backend
docker compose up -d
./gradlew bootRun
```

In a second terminal, install and start the frontend:

```sh
cd frontend
nvm install 26.13.1
nvm use 26.13.1
npm ci
npm run dev
```

Open the local URL printed by Vite. The page shows a loading message while the
ping request is pending, the backend status on success, and a connection error
if the back end cannot be reached.

## Useful commands

```sh
npm run generate:api
npm run typecheck
npm run lint
npm run format
npm test
npm run build
npm run preview
```

API declarations are generated from `../backend/api/openapi.yaml` and ignored by
Git. They are regenerated automatically before development, tests, and builds.