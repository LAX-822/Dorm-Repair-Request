<#
【代码分类】总体架构与全组联调统筹脚本 —— 成员 1（组长）负责
【核心功能】启动 Spring Boot 后端服务脚本（支持可选跳过数据库检测）。

.SYNOPSIS
    Start the Spring Boot backend in the current terminal (blocking, Ctrl+C to stop).

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\start-backend.ps1
#>
[CmdletBinding()]
param(
    [switch]$SkipDatabaseCheck
)

$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$backendDir = Join-Path $projectRoot 'backend'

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

if (-not (Test-Path (Join-Path $backendDir 'pom.xml'))) {
    throw "Backend project not found: $backendDir"
}

$mvnCommand = Get-Command 'mvn.cmd' -ErrorAction SilentlyContinue
if (-not $mvnCommand) { $mvnCommand = Get-Command 'mvn' -ErrorAction SilentlyContinue }
if (-not $mvnCommand) {
    throw 'Maven (mvn) was not found. Install Maven 3.9+ and make sure it is on PATH.'
}
if (-not (Get-Command 'java' -ErrorAction SilentlyContinue)) {
    throw 'Java was not found. Install JDK 17 or newer and make sure it is on PATH.'
}

if (-not $SkipDatabaseCheck -and -not $env:DB_URL -and -not (Test-LocalPort -PortNumber 3307)) {
    Write-Warning 'Nothing is listening on 127.0.0.1:3307. Start the local MySQL instance with scripts\start-local-mysql.ps1, or configure DB_URL / DB_USERNAME / DB_PASSWORD for another database.'
}

$mvnPath = if ($mvnCommand.Source) { $mvnCommand.Source } else { $mvnCommand.Definition }

Push-Location $backendDir
try {
    Write-Host 'Starting the Spring Boot backend at http://127.0.0.1:8080 ...'
    Write-Host 'Press Ctrl+C to stop the backend.'
    $localSettings = Join-Path $projectRoot '.local\settings.xml'
    if (Test-Path $localSettings) {
        & $mvnPath -s $localSettings spring-boot:run
    } else {
        & $mvnPath spring-boot:run
    }
    $exitCode = $LASTEXITCODE
} finally {
    Pop-Location
}

if ($exitCode -ne 0) {
    Write-Error "The backend exited with code $exitCode."
}
