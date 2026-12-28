# Runs all tests: the services (they start their own temporary PostgreSQL), then the frontend.
. "$PSScriptRoot\env.ps1"
Push-Location $Root
try {
    & .\mvnw.cmd verify
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Set-Location frontend
    if (-not (Test-Path node_modules)) { npm.cmd ci }
    npm.cmd test
    exit $LASTEXITCODE
} finally { Pop-Location }
