<#
【代码分类】总体架构与全组联调统筹脚本 —— 成员 1（组长）负责
【核心功能】一键按顺序启动本地 MySQL、Spring Boot 后端与 Vite 前端开发服务。

.SYNOPSIS
    Start local MySQL, the Spring Boot backend and the Vite dev server for development.

.DESCRIPTION
    - MySQL runs hidden on 127.0.0.1:3307.
    - Backend and frontend open in separate PowerShell windows so their logs stay visible.
    - Services that are already listening on the expected ports are left untouched.
    - Close the backend/frontend windows (or press Ctrl+C in them) to stop those services.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\start-all.ps1
#>
[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot

function Test-LocalPort {
    param([int]$PortNumber, [int]$TimeoutMilliseconds = 300)
    $client = New-Object System.Net.Sockets.TcpClient
    try {
        $async = $client.BeginConnect('127.0.0.1', $PortNumber, $null, $null)
        if (-not $async.AsyncWaitHandle.WaitOne($TimeoutMilliseconds)) {
            return $false
        }
        $client.EndConnect($async)
        return $true
    } catch {
        return $false
    } finally {
        $client.Close()
    }
}

function Start-ScriptWindow {
    param([string]$ShellPath, [string]$ScriptPath)
    $arguments = @('-NoExit', '-NoLogo', '-ExecutionPolicy', 'Bypass', '-File', ('"' + $ScriptPath + '"'))
    Start-Process -FilePath $ShellPath -ArgumentList $arguments | Out-Null
}

function Wait-ForPort {
    param([int]$PortNumber, [int]$TimeoutSeconds)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-LocalPort -PortNumber $PortNumber) {
            return $true
        }
        Start-Sleep -Milliseconds 500
    }
    return $false
}

# 1) Project-local MySQL
if (-not (Test-LocalPort -PortNumber 3307)) {
    Write-Host 'Starting project-local MySQL...'
    & (Join-Path $PSScriptRoot 'start-local-mysql.ps1')
    if (-not (Test-LocalPort -PortNumber 3307)) {
        throw 'Local MySQL did not start. Run scripts\setup-local-mysql.ps1 for diagnostics.'
    }
} else {
    Write-Host 'MySQL is already listening on 127.0.0.1:3307.'
}

$shell = $null
$pwshCommand = Get-Command 'pwsh.exe' -ErrorAction SilentlyContinue
if ($pwshCommand) {
    $shell = $pwshCommand.Source
} else {
    $powershellCommand = Get-Command 'powershell.exe' -ErrorAction SilentlyContinue
    if ($powershellCommand) { $shell = $powershellCommand.Source }
}
if (-not $shell) {
    throw 'Neither pwsh.exe nor powershell.exe was found on PATH.'
}

# 2) Backend on 8080 and frontend on 5173
$backendWasRunning = Test-LocalPort -PortNumber 8080
$frontendWasRunning = Test-LocalPort -PortNumber 5173

if (-not $backendWasRunning) {
    Write-Host 'Opening a new window for the backend (mvn spring-boot:run)...'
    Start-ScriptWindow -ShellPath $shell -ScriptPath (Join-Path $PSScriptRoot 'start-backend.ps1')
} else {
    Write-Host 'Backend is already listening on 127.0.0.1:8080.'
}

if (-not $frontendWasRunning) {
    Write-Host 'Opening a new window for the frontend (npm run dev)...'
    Start-ScriptWindow -ShellPath $shell -ScriptPath (Join-Path $PSScriptRoot 'start-frontend.ps1')
} else {
    Write-Host 'Frontend is already listening on 127.0.0.1:5173.'
}

if (-not $backendWasRunning) {
    if (-not (Wait-ForPort -PortNumber 8080 -TimeoutSeconds 120)) {
        throw 'The backend did not start on port 8080 in time. Check the new backend window for errors.'
    }
}
if (-not $frontendWasRunning) {
    if (-not (Wait-ForPort -PortNumber 5173 -TimeoutSeconds 90)) {
        throw 'The frontend did not start on port 5173 in time. Check the new frontend window for errors.'
    }
}

Write-Host ''
Write-Host 'DormCare is ready.' -ForegroundColor Green
Write-Host '  Frontend : http://127.0.0.1:5173'
Write-Host '  Backend  : http://127.0.0.1:8080 (health check: /api/health)'
Write-Host '  Database : 127.0.0.1:3307 / dorm_repair'
Write-Host ''
Write-Host 'Demo accounts:'
Write-Host '  Admin   : admin    / admin123'
Write-Host '  Student : 20241001 / 123456'
Write-Host '  Worker  : W1001    / 123456'
