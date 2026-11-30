#!/usr/bin/env bash
# Stops the Vite frontend (5173) and the Spring Boot backend (8080).
# The database containers (Postgres, pgAdmin) are left running, so the next start-all is quick.
# Usage:  ./stop-all.sh                  (macOS/Linux; or double-click stop-all.command on macOS)
#         ./stop-all.sh --stop-database  also stops the database containers (docker compose down)
#         ./stop-all.sh --remove-data    also stops them and deletes the database volume (docker compose down -v)

set -u

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
BACKEND="$ROOT/backend"

cyan() { printf '\033[36m==> %s\033[0m\n' "$1"; }

kill_tree() {
    local pid="$1" child
    for child in $(pgrep -P "$pid" 2>/dev/null || true); do
        kill_tree "$child"
    done
    kill "$pid" 2>/dev/null || true
}

stop_port() {
    local port="$1" name="$2" pids pid
    pids="$(lsof -ti "tcp:$port" -sTCP:LISTEN 2>/dev/null || true)"
    if [ -z "$pids" ]; then
        echo "    $name (port $port) is not running."
        return
    fi
    for pid in $pids; do
        echo "    Stopping $name (port $port, PID $pid)..."
        kill_tree "$pid"
    done
    sleep 2
    # force-kill anything still listening
    pids="$(lsof -ti "tcp:$port" -sTCP:LISTEN 2>/dev/null || true)"
    for pid in $pids; do
        kill -9 "$pid" 2>/dev/null || true
    done
}

cyan "Stopping frontend and backend..."
if ! command -v lsof >/dev/null 2>&1; then
    echo "WARNING: 'lsof' not found; cannot stop frontend/backend by port." >&2
else
    stop_port 5173 "Frontend"
    stop_port 8080 "Backend"
fi

cyan "Stopping Gradle daemons..."
if [ -f "$BACKEND/gradlew" ]; then
    (cd "$BACKEND" && bash ./gradlew --stop >/dev/null 2>&1) || true
fi

if [ "${1:-}" != "--stop-database" ] && [ "${1:-}" != "--remove-data" ]; then
    cyan "Database containers left running (use --stop-database to stop them)."
elif command -v docker >/dev/null 2>&1; then
    cyan "Stopping database (docker compose down)..."
    down_args=()
    if [ "${1:-}" = "--remove-data" ]; then down_args=(-v); fi
    (cd "$BACKEND" && docker compose down ${down_args[@]+"${down_args[@]}"}) || \
        echo "WARNING: docker compose down failed (is Docker Desktop running?)." >&2
else
    echo "WARNING: 'docker' was not found on PATH; database containers were not stopped." >&2
fi

cyan "Done."
