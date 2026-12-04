# JetBrains Air course - Computrade Lite App

The hands-on app for the Udemy course **JetBrains Air: Delegate Coding to AI Agents in Your IDE**.

Computrade Lite is a small stock-portfolio app: a Spring Boot back end (`backend/`) and a React front end (`frontend/`).
**Educational only. Not financial advice. Paper trading with fictional data.**

## One branch per step

Each branch is a snapshot of the app at one step of the course, named after what the app contains at that point. Every lecture tells you which branch to start from, and the branch it ends at is where the next lecture starts.

| Branch | What the app contains |
|---|---|
| `v1-home` | The starting point: home screen and "Backend: ok" |
| `portfolio-api` | + the portfolio API with live prices |
| `portfolio-page` | + the portfolio page |
| `login-api` | + login and logout in the back end |
| `login` | + the login page; each user sees their own portfolio |
| `summary-cards` | + summary cards |
| `daily-change-and-allocation` | + daily change and % of portfolio columns |
| `cash-bug` | + a bug to find and fix |
| `cash-bug-fixed` | the bug fixed, with a regression test |
| `charts` | + team rules for agents, and charts (the final version) |

`main` always holds the latest version.

## What's in the repo

| Path | What it is |
|---|---|
| `backend/` | The Spring Boot back end. The API contract is `backend/api/openapi.yaml`. |
| `frontend/` | The React front end. |
| `scripts/` | Start and stop scripts for Windows, macOS and Linux. |
| `docs/requirements.md` | The business requirements from Dana, the course's fictional business owner. |
| `docs/design/` | One design file per user story, written before the agent starts, from `TEMPLATE.md`. |
| `docs/*.png` | Dana's screenshots, used as image context in the lectures. |
| `AGENTS.md` | The team rules every agent follows (added on the `charts` branch). |
| `CLAUDE.md` | A one-line file that points Claude to `AGENTS.md`. |
| `.agents/skills/` | The reusable `implement-user-story` skill from the team-rules lecture. |

Files such as `AGENTS.md` and the design files appear on later branches, so you may not see them on `v1-home`.

```bash
git clone https://github.com/computrade/jetbrains-air-course.git
cd jetbrains-air-course
git checkout v1-home
```

## Run the app

Requirements: Java 25 (or any JDK 17+ to start Gradle), Node (see `frontend/.nvmrc`), Docker, IntelliJ IDEA 2026.3 or later.

Start everything with one script from the repo root:

- Windows: `scripts\start-all.bat` (or `scripts\start-all.ps1`)
- macOS: `scripts/start-all.command`
- Linux: `scripts/start-all.sh`

Or run each part yourself – see `backend/README.md` and `frontend/README.md`.
Then open http://localhost:5173. The home page shows "Backend: ok" when everything is running.

## Finnhub API key

The portfolio uses live prices from [Finnhub](https://finnhub.io) (free plan). Without a key the app still starts, but every price shows as "Price unavailable".

1. Get a free key at https://finnhub.io.
2. Set the `FINNHUB_API_KEY` environment variable:
   - Windows (PowerShell): `setx FINNHUB_API_KEY "your-key"`
   - macOS / Linux: add `export FINNHUB_API_KEY="your-key"` to `~/.zshrc` or `~/.bashrc`
3. Restart the IDE (and any open terminal) so it picks up the variable.

Never commit the key to the repository.
