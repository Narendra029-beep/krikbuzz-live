# Optional user-invoked registration. Creates real verification runs, never empty commits.
# This depends on this Windows computer being on and the local application running.
param([string]$BaseUrl = 'http://localhost:8080')
$ErrorActionPreference = 'Stop'
$timezone = Get-TimeZone
if ($timezone.Id -ne 'India Standard Time') {
    throw 'This schedule is specified for Asia/Kolkata. Set Windows to India Standard Time or create equivalent local-time tasks explicitly.'
}
$verify = Join-Path $PSScriptRoot 'verify.ps1'
$powershell = (Get-Command pwsh.exe -ErrorAction SilentlyContinue).Source
if (-not $powershell) { $powershell = (Get-Command powershell.exe).Source }
foreach ($day in 23..26) {
    $at = [datetime]::new(2026, 12, $day, 20, 0, 0)
    if ($at -le (Get-Date)) { continue }
    $action = New-ScheduledTaskAction -Execute $powershell -Argument "-NoProfile -WindowStyle Hidden -File `"$verify`" -BaseUrl `"$BaseUrl`"" -WorkingDirectory (Split-Path -Parent $PSScriptRoot)
    $trigger = New-ScheduledTaskTrigger -Once -At $at
    $settings = New-ScheduledTaskSettingsSet -StartWhenAvailable -ExecutionTimeLimit (New-TimeSpan -Minutes 45)
    Register-ScheduledTask -TaskName "Krikbuzz-Verification-202612$day" -Description 'Genuine application tests and load verification; review artifacts and make meaningful fixes manually.' -Action $action -Trigger $trigger -Settings $settings -Force | Out-Null
    Write-Host "Registered real verification for $at IST. Requires this computer and application to remain running."
}
