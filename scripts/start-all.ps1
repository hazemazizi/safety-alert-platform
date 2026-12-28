# Builds everything, then starts the database, RabbitMQ and all services, each after the previous one is healthy.
# The services keep running in the background; their output is in logs\. Stop them with scripts\stop-all.ps1.
. "$PSScriptRoot\env.ps1"
$Services = [ordered]@{
    'config-service' = 8888; 'discovery-service' = 8761; 'user-service' = 8081
    'alert-service' = 8082; 'analytics-service' = 8083; 'api-gateway' = 8080
}

Push-Location $Root
try {
    foreach ($port in $Services.Values) {
        if (Get-NetTCPConnection -State Listen -LocalPort $port -ErrorAction SilentlyContinue) {
            throw "Port $port is already in use. Run scripts\stop-all.ps1, or stop the program that uses it."
        }
    }
    New-Item -ItemType Directory -Force logs, .data\run | Out-Null
    'Building...'
    & .\mvnw.cmd -q package -DskipTests
    if ($LASTEXITCODE -ne 0) { throw 'Build failed.' }

    & "$PSScriptRoot\db.ps1" start
    & "$PSScriptRoot\rabbitmq.ps1" start

    foreach ($name in $Services.Keys) {
        $jar = (Get-ChildItem "$name\target\$name-*.jar" | Select-Object -First 1).FullName
        $process = Start-Process "$env:JAVA_HOME\bin\java.exe" -ArgumentList ($JavaOptions + '-jar', "`"$jar`"") `
            -WindowStyle Hidden -PassThru -RedirectStandardOutput "logs\$name.log" -RedirectStandardError "logs\$name.err.log"
        Set-Content ".data\run\$name.pid" $process.Id

        $deadline = (Get-Date).AddMinutes(2)
        while ($true) {
            try {
                Invoke-WebRequest "http://localhost:$($Services[$name])/actuator/health" -UseBasicParsing -TimeoutSec 5 | Out-Null
                break
            } catch { }
            if ($process.HasExited -or (Get-Date) -gt $deadline) { throw "$name did not start. See logs\$name.log" }
            Start-Sleep -Seconds 1
        }
        "$name is ready on http://localhost:$($Services[$name])"
    }
    'Everything is running. The entry point is http://localhost:8080'
} finally { Pop-Location }
