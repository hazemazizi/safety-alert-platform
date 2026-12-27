# Finds JDK 25 for this terminal only; does not change your system settings.
$ErrorActionPreference = 'Stop'
$Root = Split-Path $PSScriptRoot -Parent
if (-not ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\release") -and
        (Select-String -Path "$env:JAVA_HOME\release" -Pattern 'JAVA_VERSION="25' -Quiet))) {
    $jdk = Get-ChildItem "$env:ProgramFiles\Eclipse Adoptium", "$env:ProgramFiles\Java" -Directory -Filter 'jdk-25*' -ErrorAction SilentlyContinue |
        Sort-Object Name -Descending | Select-Object -First 1
    if (-not $jdk) { throw 'JDK 25 was not found. Install it or set JAVA_HOME.' }
    $env:JAVA_HOME = $jdk.FullName
}
