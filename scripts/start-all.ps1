# Starts the whole stack: Postgres (docker compose), Spring Boot backend, Vite frontend.
# Usage:  .\start-all.ps1          (or double-click start-all.bat)
# Stop:   Ctrl+C  (stops frontend and backend; the database containers keep running,
#         use `docker compose down` in backend\ to stop them)

$ErrorActionPreference = 'Stop'
$root     = Split-Path -Parent $PSScriptRoot
$backend  = Join-Path $root 'backend'
$frontend = Join-Path $root 'frontend'

function Wait-ForPort($port, $timeoutSec, $name) {
    $deadline = (Get-Date).AddSeconds($timeoutSec)
    while ((Get-Date) -lt $deadline) {
        try {
            $c = New-Object System.Net.Sockets.TcpClient
            $c.Connect('localhost', $port)
            $c.Close()
            return $true
        } catch { Start-Sleep -Seconds 2 }
    }
    Write-Warning "$name did not open port $port within $timeoutSec seconds."
    return $false
}

# --- Prerequisites ---
foreach ($cmd in 'docker', 'npm') {
    if (-not (Get-Command $cmd -ErrorAction SilentlyContinue)) {
        throw "'$cmd' was not found on PATH. Please install it first."
    }
}

# --- Database ---
Write-Host '==> Starting database (docker compose)...' -ForegroundColor Cyan
Push-Location $backend
try {
    docker compose up -d
    if ($LASTEXITCODE -ne 0) { throw 'docker compose up failed (is Docker Desktop running?).' }
} finally { Pop-Location }

# --- Frontend dependencies ---
if (-not (Test-Path (Join-Path $frontend 'node_modules'))) {
    Write-Host '==> Installing frontend dependencies (npm install)...' -ForegroundColor Cyan
    Push-Location $frontend
    try { npm install; if ($LASTEXITCODE -ne 0) { throw 'npm install failed.' } } finally { Pop-Location }
}

# --- Backend (background, same console) ---
Write-Host '==> Starting backend (gradlew bootRun) on http://localhost:8080 ...' -ForegroundColor Cyan
$be = Start-Process -FilePath (Join-Path $backend 'gradlew.bat') -ArgumentList 'bootRun' `
        -WorkingDirectory $backend -NoNewWindow -PassThru

try {
    Wait-ForPort 8080 300 'Backend' | Out-Null

    # --- Frontend (foreground) ---
    Write-Host '==> Starting frontend (vite) on http://localhost:5173 ...' -ForegroundColor Cyan
    Push-Location $frontend
    try { npm run dev } finally { Pop-Location }
}
finally {
    Write-Host '==> Shutting down backend...' -ForegroundColor Cyan
    if ($be -and -not $be.HasExited) {
        taskkill /PID $be.Id /T /F | Out-Null
    }
}
