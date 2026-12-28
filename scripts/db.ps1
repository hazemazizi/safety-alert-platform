# Manages a private PostgreSQL for development on port 5433, stored in .data\postgres.
# Usage: scripts\db.ps1 start | stop
param([Parameter(Mandatory)][ValidateSet('start', 'stop')][string]$Action)
$ErrorActionPreference = 'Stop'
$Root = Split-Path $PSScriptRoot -Parent
$Data = Join-Path $Root '.data\postgres'
$Port = 5433

$bin = if ($env:PG_BIN) { $env:PG_BIN } else { "$env:ProgramFiles\PostgreSQL\18\bin" }
if (-not (Test-Path "$bin\pg_ctl.exe")) { throw "PostgreSQL 18 was not found in $bin. Set PG_BIN to its bin folder." }

& "$bin\pg_ctl.exe" status -D $Data | Out-Null
$running = $LASTEXITCODE -eq 0

if ($Action -eq 'stop') {
    if ($running) { & "$bin\pg_ctl.exe" stop -D $Data -m fast } else { 'Database is not running.' }
    return
}

$env:PGPASSWORD = 'postgres'
if (-not (Test-Path "$Data\PG_VERSION")) {
    New-Item -ItemType Directory -Force (Split-Path $Data) | Out-Null
    $pwFile = Join-Path $Root '.data\pw.tmp'
    [IO.File]::WriteAllText($pwFile, $env:PGPASSWORD)
    try {
        & "$bin\initdb.exe" -D $Data -U postgres -E UTF8 --locale=C --auth=scram-sha-256 "--pwfile=$pwFile" | Out-Null
        if ($LASTEXITCODE -ne 0) { throw 'initdb failed.' }
    } finally { Remove-Item $pwFile }
    # Small memory footprint; listens on this computer only.
    Add-Content "$Data\postgresql.conf" -Encoding ascii -Value @(
        "port = $Port", "listen_addresses = 'localhost'", 'shared_buffers = 32MB', 'max_connections = 40')
}

if (-not $running) {
    $log = Join-Path $Root '.data\postgres.log'
    Start-Process "$bin\pg_ctl.exe" -WindowStyle Hidden -ArgumentList "start -D `"$Data`" -l `"$log`""
    foreach ($i in 1..60) {
        & "$bin\pg_isready.exe" -h localhost -p $Port -q
        if ($LASTEXITCODE -eq 0) { break }
        Start-Sleep -Milliseconds 500
    }
    if ($LASTEXITCODE -ne 0) { throw "Database did not start. See $log" }
}

# One database and one login per service: no service can read another's data.
foreach ($service in 'user', 'alert', 'analytics') {
    $psql = @('-h', 'localhost', '-p', $Port, '-U', 'postgres', '-v', 'ON_ERROR_STOP=1', '-qtA')
    $exists = & "$bin\psql.exe" @psql -c "SELECT 1 FROM pg_database WHERE datname = '${service}_db'"
    if ($LASTEXITCODE -ne 0) { throw 'Could not query the database.' }
    if ($exists -ne '1') {
        & "$bin\psql.exe" @psql -c "CREATE ROLE ${service}_service LOGIN PASSWORD '${service}_service'" `
            -c "CREATE DATABASE ${service}_db OWNER ${service}_service" `
            -c "REVOKE CONNECT ON DATABASE ${service}_db FROM PUBLIC"
        if ($LASTEXITCODE -ne 0) { throw "Could not create ${service}_db." }
    }
}
"Database is ready on localhost:$Port"
