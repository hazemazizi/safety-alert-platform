# Adds demo users and 30 alerts around Tunis over the last 14 days. The platform must be running.
# Usage: scripts\seed.ps1            (started with start-all.ps1)
#        scripts\seed.ps1 -Docker    (started with Docker Compose)
param([switch]$Docker)
. "$PSScriptRoot\env.ps1"
. "$PSScriptRoot\api.ps1"
if (-not $env:DEMO_PASSWORD) { throw 'Set DEMO_PASSWORD in .env (copy .env.example).' }

$admin = Wait-Api
$env:SEED_REPORTER_ID = Add-User 'citizen@example.com' $env:DEMO_PASSWORD 'Amira Demo'
$env:SEED_RESPONDER_ID = Add-User 'responder@example.com' $env:DEMO_PASSWORD 'Sami Demo'
$changed = Invoke-Api PUT "/api/users/$env:SEED_RESPONDER_ID/role" $admin @{ role = 'RESPONDER' }
if ($changed.Status -ne 200) { throw "Could not make the demo user a responder (status $($changed.Status))." }
$citizen = Get-Token 'citizen@example.com' $env:DEMO_PASSWORD
if (-not (Invoke-Api GET '/api/users/me/contacts' $citizen).Body) {
    Invoke-Api POST '/api/users/me/contacts' $citizen @{ name = 'Leila Demo'; phone = '+216 00 000 001'; relationship = 'Sister' } | Out-Null
    Invoke-Api POST '/api/users/me/contacts' $citizen @{ name = 'Karim Demo'; phone = '+216 00 000 002'; relationship = 'Neighbour' } | Out-Null
}

Push-Location $Root
try {
    if ($Docker) {
        docker compose run --rm --no-deps -e SPRING_PROFILES_ACTIVE=seed -e SEED_REPORTER_ID -e SEED_RESPONDER_ID alert-service
    } else {
        $jar = (Get-ChildItem 'alert-service\target\alert-service-*.jar' | Select-Object -First 1).FullName
        & "$env:JAVA_HOME\bin\java.exe" @JavaOptions -jar $jar --spring.profiles.active=seed
    }
    if ($LASTEXITCODE -ne 0) { throw 'Adding the demo alerts failed.' }
} finally { Pop-Location }
'Demo data is ready. Sign in as citizen@example.com or responder@example.com with DEMO_PASSWORD from .env.'
