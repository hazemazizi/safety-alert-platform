# Shared by the other scripts: finds JDK 25, reads .env, sets the memory limits.
# Changes this terminal only, not your system settings.
$ErrorActionPreference = 'Stop'
$Root = Split-Path $PSScriptRoot -Parent
if (-not ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\release") -and
        (Select-String -Path "$env:JAVA_HOME\release" -Pattern 'JAVA_VERSION="25' -Quiet))) {
    $jdk = Get-ChildItem "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Java" -Directory -Filter 'jdk-25*' -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending | Select-Object -First 1
    if (-not $jdk) { throw 'JDK 25 was not found. Install it or set JAVA_HOME.' }
    $env:JAVA_HOME = $jdk.FullName
}

# Every Java service gets the same small memory limits.
$JavaOptions = '-Xmx160m', '-Xss512k', '-XX:+UseSerialGC', '-XX:TieredStopAtLevel=1'

# Values in .env never replace a variable that is already set.
if (Test-Path "$Root\.env") {
    foreach ($line in Get-Content "$Root\.env") {
        if ($line -match '^\s*([A-Z_]+)=(.*)$' -and -not (Test-Path "env:$($Matches[1])")) {
            Set-Item "env:$($Matches[1])" $Matches[2].Trim()
        }
    }
}
