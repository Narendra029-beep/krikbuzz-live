param(
    [string]$BaseUrl = 'http://localhost:8080',
    [switch]$SkipLive,
    [int]$LoadSeconds = 120
)
$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$stamp = (Get-Date).ToUniversalTime().ToString('yyyyMMdd-HHmmss')
$artifacts = Join-Path $projectRoot "artifacts/verification-$stamp"
New-Item -ItemType Directory -Force -Path $artifacts | Out-Null

function Invoke-Checked {
    param([string]$Executable, [string[]]$Arguments, [string]$LogName)
    & $Executable @Arguments 2>&1 | Tee-Object -FilePath (Join-Path $artifacts $LogName)
    if ($LASTEXITCODE -ne 0) { throw "$Executable failed with exit code $LASTEXITCODE; see $artifacts" }
}

Push-Location (Join-Path $projectRoot 'backend')
try { Invoke-Checked '.\mvnw.cmd' @('-B', 'verify') 'backend.log' } finally { Pop-Location }
Push-Location (Join-Path $projectRoot 'frontend')
try {
    Invoke-Checked 'npm.cmd' @('ci') 'npm-ci.log'
    Invoke-Checked 'npm.cmd' @('run', 'lint') 'lint.log'
    Invoke-Checked 'npm.cmd' @('run', 'typecheck') 'typecheck.log'
    Invoke-Checked 'npm.cmd' @('test', '--', '--run') 'frontend-tests.log'
    Invoke-Checked 'npm.cmd' @('run', 'build') 'frontend-build.log'
} finally { Pop-Location }
Push-Location $projectRoot
try {
    Invoke-Checked 'docker' @('compose', 'config', '--quiet') 'compose.log'
    if (-not $SkipLive) {
        Invoke-Checked 'python' @('scripts/api_contract.py', '--base', $BaseUrl, '--output', (Join-Path $artifacts 'api-contract.json')) 'api-contract.log'
        Invoke-Checked 'python' @('scripts/ws_load.py', '--base', $BaseUrl, '--clients', '50', '--duration', "$LoadSeconds", '--output', (Join-Path $artifacts 'ws-load.json')) 'ws-load.log'
    }
    # Genuine verification evidence stays uncommitted until reviewed. No fabricated commits.
    "Completed $(Get-Date -Format o); live checks skipped: $SkipLive" | Set-Content (Join-Path $artifacts 'completed.txt')
} finally { Pop-Location }
Write-Host "Verification evidence: $artifacts"
