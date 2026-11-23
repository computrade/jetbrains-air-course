# Computrade Lite – JetBrains Air course

The hands-on app for the Udemy course **JetBrains Air: Work with Parallel AI Agents in IntelliJ (Claude Code, Codex, Junie)**.

Computrade Lite is a small stock-portfolio app: a Spring Boot back end (`backend/`) and a React front end (`frontend/`).
**Educational only. Not financial advice. Paper trading with fictional data.**

## One branch per lecture

Each hands-on lecture has a start branch and an end branch:

- `air-lNN-start` – the code at the start of lecture NN. Check this out to follow along.
- `air-lNN-end` – the result at the end of lecture NN (what the agents produced on camera).

One lecture's end is the next lecture's start. Lectures 1–3 start from `air-l03-start` (v1).

```bash
git clone https://github.com/computrade/jetbrains-air-course.git
cd jetbrains-air-course
git checkout air-l03-start
```

## Run the app

Requirements: Java 25 (or any JDK 17+ to start Gradle), Node (see `frontend/.nvmrc`), Docker, IntelliJ IDEA 2026.3 or later.

Start everything with one script from the repo root:

- Windows: `scripts\start-all.bat` (or `scripts\start-all.ps1`)
- macOS: `scripts/start-all.command`
- Linux: `scripts/start-all.sh`

Or run each part yourself – see `backend/README.md` and `frontend/README.md`.
Then open http://localhost:5173. The home page shows "Backend: ok" when everything is running.
