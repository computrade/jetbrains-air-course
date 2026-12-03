# AGENTS.md – Computrade Lite

Rules for every AI agent, and every person, working in this repository.

## The project
- `backend/`: Spring Boot (Java 25, Gradle). `frontend/`: React + TypeScript (Vite).
- The API contract: `backend/api/openapi.yaml`.
- Requirements: `docs/requirements.md` (Dana, the product owner). Designs: `docs/design/`.

## How work is done here
- No code without an **Approved** design in `docs/design/`. If the design is not Approved, stop and say so.
- Build what the design says. A change found while working goes into the design (its section and a review-log line) and, once Dana agrees, into `docs/requirements.md`. Ask first.
- Contract first: change `backend/api/openapi.yaml` before any code, then regenerate both sides (Gradle build; `npm run generate:api`).

## Rules for the code
- The back end does all money math: BigDecimal, two decimals, sent as strings. The front end only formats and draws.
- Every query and endpoint uses the logged-in user from the session, never a username or id from the request. (BUG-1: investor2 saw demo's cash.)
- Secrets such as `FINNHUB_API_KEY` come from environment variables only: never committed, logged, returned by the API or sent to the browser.
- English UI and data; US dollars only. Gains green, losses red, with `signClass` in `frontend/src/format.ts`.
- Pin exact dependency versions.

## Tests and checks
- Every change comes with tests. Tests never call outside services (Finnhub): stub them.
- Repository tests: `@DataJpaTest` with Testcontainers.
- Back end, in `backend/`: `.\gradlew.bat test` (Windows) or `./gradlew test`. Always the Gradle wrapper.
- Front end, in `frontend/`: `npm test`, `npm run lint`, `npm run typecheck`.
- Run the checks for what you changed before you say you're done.

## When you finish
- Report what changed, each check and its result, and anything you didn't do.
- Don't commit or push unless asked. Commit messages: `US-n: …` or `BUG-n: …`.
