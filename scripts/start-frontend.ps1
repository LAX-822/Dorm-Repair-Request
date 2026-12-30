<#
【代码分类】总体架构与全组联调统筹脚本 —— 成员 1（组长）负责
【核心功能】按需安装前端依赖并启动 Vite 前端开发服务脚本。

.SYNOPSIS
    Install frontend dependencies when needed and start the Vite dev server (blocking, Ctrl+C to stop).

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\start-frontend.ps1
#>
[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$frontendDir = Join-Path $projectRoot 'frontend'

if (-not (Test-Path (Join-Path $frontendDir 'package.json'))) {
    throw "Frontend project not found: $frontendDir"
}

$npmCommand = Get-Command 'npm.cmd' -ErrorAction SilentlyContinue
if (-not $npmCommand) { $npmCommand = Get-Command 'npm' -ErrorAction SilentlyContinue }
if (-not $npmCommand) {
    throw 'npm was not found. Install Node.js 18 or newer and make sure it is on PATH.'
}
$npmPath = if ($npmCommand.Source) { $npmCommand.Source } else { $npmCommand.Definition }

Push-Location $frontendDir
try {
    if (-not (Test-Path (Join-Path $frontendDir 'node_modules'))) {
        Write-Host 'node_modules not found. Running npm install...'
        & $npmPath install
        if ($LASTEXITCODE -ne 0) {
            throw "npm install failed with exit code $LASTEXITCODE."
        }
    }

    Write-Host 'Starting the Vite dev server at http://127.0.0.1:5173 ...'
    Write-Host 'Press Ctrl+C to stop the frontend.'
    & $npmPath run dev
    $exitCode = $LASTEXITCODE
} finally {
    Pop-Location
}

if ($exitCode -ne 0) {
    Write-Error "The frontend dev server exited with code $exitCode."
}
