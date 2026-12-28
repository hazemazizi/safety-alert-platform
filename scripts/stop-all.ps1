# Stops everything that scripts\start-all.ps1 started.
$Root = Split-Path $PSScriptRoot -Parent
foreach ($file in Get-ChildItem "$Root\.data\run\*.pid" -ErrorAction SilentlyContinue) {
    $name = $file.BaseName
    # Windows reuses process ids, so check that this one is still our service.
    $process = Get-CimInstance Win32_Process -Filter "ProcessId = $(Get-Content $file)"
    if ($process -and $process.CommandLine -like "*$name-*.jar*") {
        Stop-Process -Id $process.ProcessId -Force
        "$name is stopped."
    }
    Remove-Item $file
}
& "$PSScriptRoot\rabbitmq.ps1" stop
& "$PSScriptRoot\db.ps1" stop
