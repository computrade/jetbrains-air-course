# Stops the Vite frontend (5173) and the Spring Boot backend (8080).
# The database containers (Postgres, pgAdmin) are left running, so the next start-all is quick.
# Usage:  .\stop-all.ps1                 (or double-click stop-all.bat)
#         .\stop-all.ps1 -StopDatabase   also stops the database containers (docker compose down)
#         .\stop-all.ps1 -RemoveData     also stops them and deletes the database volume (docker compose down -v)

param([switch]$StopDatabase, [switch]$RemoveData)

$ErrorActionPreference = 'Continue'
$root    = Split-Path -Parent $PSScriptRoot
$backend = Join-Path $root 'backend'

function Stop-PortListener($port, $name) {
    $pids = @(Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue |
              Select-Object -ExpandProperty OwningProcess -Unique | Where-Object { $_ -gt 0 })
    if ($pids.Count -eq 0) {
        Write-Host "    $name (port $port) is not running." -ForegroundColor DarkGray
        return
    }
    foreach ($p in $pids) {
        Write-Host "    Stopping $name (port $port, PID $p)..."
        taskkill /PID $p /T /F | Out-Null
    }
}

Write-Host '==> Stopping frontend and backend...' -ForegroundColor Cyan
Stop-PortListener 5173 'Frontend'
Stop-PortListener 8080 'Backend'

Write-Host '==> Stopping Gradle daemons...' -ForegroundColor Cyan
Push-Location $backend
try { & (Join-Path $backend 'gradlew.bat') --stop | Out-Null } catch { } finally { Pop-Location }

if (-not ($StopDatabase -or $RemoveData)) {
    Write-Host '==> Database containers left running (use -StopDatabase to stop them).' -ForegroundColor Cyan
} elseif (Get-Command docker -ErrorAction SilentlyContinue) {
    Write-Host '==> Stopping database (docker compose down)...' -ForegroundColor Cyan
    Push-Location $backend
    try {
        if ($RemoveData) { docker compose down -v } else { docker compose down }
        if ($LASTEXITCODE -ne 0) { Write-Warning 'docker compose down failed (is Docker Desktop running?).' }
    } finally { Pop-Location }
} else {
    Write-Warning "'docker' was not found on PATH; database containers were not stopped."
}

Write-Host '==> Done.' -ForegroundColor Green
