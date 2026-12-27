# Runs RabbitMQ for development in Docker (Docker Desktop must be running).
# Management page: http://localhost:15672, user guest, password guest.
# Usage: scripts\rabbitmq.ps1 start | stop
param([Parameter(Mandatory)][ValidateSet('start', 'stop')][string]$Action)
$Name = 'safetyalert-rabbitmq'

if (-not (docker ps -aq -f "name=^$Name$")) {
    if ($LASTEXITCODE -ne 0) { throw 'Docker is not running. Start Docker Desktop first.' }
    if ($Action -eq 'stop') { 'RabbitMQ is not running.'; return }
    # Reachable from this computer only.
    docker run -d --name $Name --hostname $Name --memory 384m `
        -p 127.0.0.1:5672:5672 -p 127.0.0.1:15672:15672 rabbitmq:4-management-alpine | Out-Null
} else {
    docker $Action $Name | Out-Null
}
if ($LASTEXITCODE -ne 0) { throw "Could not $Action RabbitMQ." }
if ($Action -eq 'stop') { 'RabbitMQ is stopped.'; return }

# Asks from outside: running a RabbitMQ command in the container this early, as root, would create its
# cookie file with the wrong owner and stop it from starting.
foreach ($i in 1..60) {
    try {
        Invoke-WebRequest 'http://127.0.0.1:15672' -UseBasicParsing -TimeoutSec 3 | Out-Null
        'RabbitMQ is ready on localhost:5672'
        return
    } catch { Start-Sleep -Seconds 1 }
}
throw "RabbitMQ did not start. See: docker logs $Name"
