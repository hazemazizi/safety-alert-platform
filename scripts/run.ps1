# Builds and runs one service with a small memory limit.
# Usage: scripts\run.ps1 user-service
param([Parameter(Mandatory)][ValidateSet('user-service', 'discovery-service', 'config-service', 'api-gateway', 'alert-service', 'analytics-service')][string]$Service)
. "$PSScriptRoot\env.ps1"
Push-Location $Root
try {
    & .\mvnw.cmd -q -pl $Service -am package -DskipTests
    if ($LASTEXITCODE -ne 0) { throw 'Build failed.' }
    $jar = Get-ChildItem "$Service\target\$Service-*.jar" | Select-Object -First 1
    & "$env:JAVA_HOME\bin\java.exe" -Xmx160m -Xss512k -XX:+UseSerialGC -XX:TieredStopAtLevel=1 -jar $jar.FullName
} finally { Pop-Location }
