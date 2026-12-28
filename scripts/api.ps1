# Helpers for the scripts that call the API through the gateway. Load env.ps1 first.
$Gateway = 'http://localhost:8080'
if (-not $env:ADMIN_EMAIL -or -not $env:ADMIN_PASSWORD) {
    throw 'Set ADMIN_EMAIL and ADMIN_PASSWORD in .env (copy .env.example), then restart the services.'
}

# Returns the status code and the parsed body, also when the answer is an error.
function Invoke-Api($Method, $Path, $Token, $Body) {
    $request = @{ Uri = "$Gateway$Path"; Method = $Method; UseBasicParsing = $true; TimeoutSec = 20; Headers = @{} }
    if ($Token) { $request.Headers.Authorization = "Bearer $Token" }
    if ($Body) {
        $request.ContentType = 'application/json; charset=utf-8'
        $request.Body = [Text.Encoding]::UTF8.GetBytes(($Body | ConvertTo-Json))
    }
    try {
        $response = Invoke-WebRequest @request
        @{ Status = [int]$response.StatusCode; Body = ($response.Content | ConvertFrom-Json) }
    } catch {
        if (-not $_.Exception.Response) { return @{ Status = 0; Body = $null } }
        @{ Status = [int]$_.Exception.Response.StatusCode; Body = $null }
    }
}

function Get-Token($Email, $Password) {
    (Invoke-Api POST '/api/auth/login' $null @{ email = $Email; password = $Password }).Body.accessToken
}

# Right after a start, the gateway needs a few seconds to find every service.
function Wait-Api {
    $deadline = (Get-Date).AddMinutes(2)
    while ((Get-Date) -lt $deadline) {
        $token = Get-Token $env:ADMIN_EMAIL $env:ADMIN_PASSWORD
        if ($token -and (Invoke-Api GET '/api/alerts/mine' $token).Status -eq 200 -and
                (Invoke-Api GET '/api/analytics/summary' $token).Status -eq 200) { return $token }
        Start-Sleep -Seconds 2
    }
    throw "The API did not answer on $Gateway, or the administrator in .env cannot sign in."
}

# Creates the user if needed and returns their id.
function Add-User($Email, $Password, $FullName) {
    Invoke-Api POST '/api/auth/register' $null @{ email = $Email; password = $Password; fullName = $FullName } | Out-Null
    $me = Invoke-Api GET '/api/users/me' (Get-Token $Email $Password)
    if ($me.Status -ne 200) { throw "Could not create $Email, or it exists with another password." }
    $me.Body.id
}
