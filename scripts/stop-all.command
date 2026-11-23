#!/usr/bin/env bash
# macOS double-click launcher for stop-all.sh
cd "$(dirname "$0")"
exec bash ./stop-all.sh "$@"
