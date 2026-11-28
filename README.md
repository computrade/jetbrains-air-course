# Computrade Lite – JetBrains Air course

The hands-on app for the Udemy course **JetBrains Air: Work with Parallel AI Agents in IntelliJ (Claude Code, Codex, Junie)**.

Computrade Lite is a small stock-portfolio app: a Spring Boot back end (`backend/`) and a React front end (`frontend/`).
**Educational only. Not financial advice. Paper trading with fictional data.**

## One branch per step

Each branch is a snapshot of the app at one step of the course, named after what the app contains at that point. Every lecture tells you which branch to start from, and the branch it ends at is where the next lecture starts.

| Branch | What the app contains |
|---|---|
| `v1-home` | The starting point: home screen and "Backend: ok" |
| `portfolio-page` | + the portfolio page |
| `login` | + login and logout, each user sees their own portfolio |
| `release-1` | Release 1, reviewed |
| `summary-cards` | + summary cards |
| `daily-change-and-allocation` | + daily change and % of portfolio columns |
| `cash-bug` | + a bug to find and fix |
| `cash-bug-fixed` | the bug fixed, with a regression test |
| `csv-export` | + export to CSV |
| `charts` | + team rules for agents, and charts |
| `session-timeout` | + automatic logout after 30 minutes of inactivity |
| `watchlist` | + watchlist (the final version) |

Branches are added as the course is recorded. `main` always holds the latest version.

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
