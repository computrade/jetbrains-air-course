#!/usr/bin/env bash
# Starts the whole stack: Postgres (docker compose), Spring Boot backend, Vite frontend.
# Usage:  ./start-all.sh          (macOS/Linux; or double-click start-all.command on macOS)
# Stop:   Ctrl+C  (stops frontend and backend; the database containers keep running,
#         use `docker compose down` in backend/ to stop them)

set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BACKEND="$ROOT/backend"
FRONTEND="$ROOT/frontend"
BE_PID=""

cyan() { printf '\033[36m==> %s\033[0m\n' "$1"; }

wait_for_port() {
    local port="$1" timeout="$2" name="$3" waited=0
    while [ "$waited" -lt "$timeout" ]; do
        if (exec 3<>"/dev/tcp/127.0.0.1/$port") 2>/dev/null; then
            return 0
        fi
        # stop waiting if the backend process died
        if [ -n "$BE_PID" ] && ! kill -0 "$BE_PID" 2>/dev/null; then
            echo "WARNING: $name process exited before opening port $port." >&2
            return 1
        fi
        sleep 2
        waited=$((waited + 2))
    done
    echo "WARNING: $name did not open port $port within $timeout seconds." >&2
    return 1
}

kill_tree() {
    local pid="$1" child
    for child in $(pgrep -P "$pid" 2>/dev/null || true); do
        kill_tree "$child"
    done
    kill "$pid" 2>/dev/null || true
}

cleanup() {
    trap - EXIT INT TERM
    if [ -n "$BE_PID" ] && kill -0 "$BE_PID" 2>/dev/null; then
        cyan "Shutting down backend..."
        kill_tree "$BE_PID"
    fi
}
trap cleanup EXIT
trap 'exit 130' INT TERM

# --- Prerequisites ---
for cmd in docker npm; do
    if ! command -v "$cmd" >/dev/null 2>&1; then
        echo "ERROR: '$cmd' was not found on PATH. Please install it first." >&2
        exit 1
    fi
done

# --- Database ---
cyan "Starting database (docker compose)..."
(cd "$BACKEND" && docker compose up -d) || {
    echo "ERROR: docker compose up failed (is Docker Desktop running?)." >&2
    exit 1
}

# --- Frontend dependencies ---
if [ ! -d "$FRONTEND/node_modules" ]; then
    cyan "Installing frontend dependencies (npm install)..."
    (cd "$FRONTEND" && npm install)
fi

# --- Backend (background, same terminal) ---
cyan "Starting backend (gradlew bootRun) on http://localhost:8080 ..."
chmod +x "$BACKEND/gradlew" 2>/dev/null || true
(cd "$BACKEND" && exec ./gradlew bootRun) &
BE_PID=$!

wait_for_port 8080 300 "Backend" || true

# --- Frontend (foreground) ---
cyan "Starting frontend (vite) on http://localhost:5173 ..."
cd "$FRONTEND"
npm run dev
