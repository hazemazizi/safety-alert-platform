# Runs all tests. They start their own temporary PostgreSQL.
. "$PSScriptRoot\env.ps1"
Push-Location $Root
try { & .\mvnw.cmd verify; $code = $LASTEXITCODE } finally { Pop-Location }
exit $code
