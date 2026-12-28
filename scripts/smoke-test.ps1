# Checks the running platform from the outside, through the gateway: works for start-all.ps1 and Docker Compose.
. "$PSScriptRoot\env.ps1"
. "$PSScriptRoot\api.ps1"
$script:failures = 0
function Assert-Equal($What, $Expected, $Actual) {
    if ("$Expected" -eq "$Actual") { "ok    $What" } else { "FAIL  ${What}: expected $Expected, got $Actual"; $script:failures++ }
}

$admin = Wait-Api
$run = [guid]::NewGuid().ToString('N').Substring(0, 8)
$password = "smoke-$run"
$citizenEmail = "smoke-citizen-$run@example.com"
$responderEmail = "smoke-responder-$run@example.com"
Add-User $citizenEmail $password 'Smoke Citizen' | Out-Null
$responderId = Add-User $responderEmail $password 'Smoke Responder'
Assert-Equal 'admin makes a user a responder' 200 (Invoke-Api PUT "/api/users/$responderId/role" $admin @{ role = 'RESPONDER' }).Status
$citizen = Get-Token $citizenEmail $password
$responder = Get-Token $responderEmail $password

$before = (Invoke-Api GET '/api/analytics/summary' $responder).Body
Assert-Equal 'no token is refused' 401 (Invoke-Api GET '/api/alerts/mine').Status
$alert = Invoke-Api POST '/api/alerts' $citizen @{ type = 'FIRE'; severity = 'HIGH'; description = 'Smoke test'; lat = 36.8065; lng = 10.1815 }
Assert-Equal 'citizen reports an alert' 201 $alert.Status
$path = "/api/alerts/$($alert.Body.id)"
$nearby = Invoke-Api GET '/api/alerts/nearby?lat=36.8065&lng=10.1815&radiusKm=1' $responder
Assert-Equal 'responder finds it nearby' $true (@($nearby.Body | ForEach-Object { $_.alert.id }) -contains $alert.Body.id)
Assert-Equal 'citizen cannot acknowledge' 403 (Invoke-Api POST "$path/acknowledge" $citizen).Status
Assert-Equal 'responder cannot resolve it yet' 409 (Invoke-Api POST "$path/resolve" $responder).Status
Assert-Equal 'responder acknowledges' 'ACKNOWLEDGED' (Invoke-Api POST "$path/acknowledge" $responder).Body.status
Assert-Equal 'responder resolves' 'RESOLVED' (Invoke-Api POST "$path/resolve" $responder).Body.status

# The events travel through RabbitMQ, so the statistics follow a moment later.
foreach ($i in 1..20) {
    $after = (Invoke-Api GET '/api/analytics/summary' $responder).Body
    if ($after.byStatus.RESOLVED -gt $before.byStatus.RESOLVED) { break }
    Start-Sleep -Seconds 1
}
Assert-Equal 'analytics counts one more alert' ($before.total + 1) $after.total
Assert-Equal 'analytics counts one more resolved alert' ($before.byStatus.RESOLVED + 1) $after.byStatus.RESOLVED
Assert-Equal 'citizen cannot see analytics' 403 (Invoke-Api GET '/api/analytics/summary' $citizen).Status

# With Docker the app runs behind nginx: signing in must work from every address of this PC.
if (Get-NetTCPConnection -LocalPort 3000 -State Listen -ErrorAction SilentlyContinue) {
    foreach ($address in 'http://localhost:3000', 'http://127.0.0.1:3000') {
        $login = @{ email = $citizenEmail; password = $password } | ConvertTo-Json
        $status = try {
            (Invoke-WebRequest "$address/api/auth/login" -Method POST -Body $login -ContentType 'application/json' `
                -Headers @{ Origin = $address } -UseBasicParsing -TimeoutSec 20).StatusCode
        } catch { [int]$_.Exception.Response.StatusCode }
        Assert-Equal "sign in from $address" 200 $status
    }
}

if ($script:failures) { "$($script:failures) checks failed."; exit 1 }
'Smoke test passed.'
