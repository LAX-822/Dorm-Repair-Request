<#
【代码分类】数据库设计与数据持久层（便携式 MySQL 脚本）—— 成员 5 负责
【核心功能】启动项目本地隔离 MySQL 8.0 实例（端口 3307），不干扰本机系统 MySQL 服务。

.SYNOPSIS
    Start the project-local MySQL 8 instance on port 3307 without touching the system MySQL service.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\start-local-mysql.ps1
#>
[CmdletBinding()]
param(
    [string]$MySqlBaseDir = 'C:\Program Files\MySQL\MySQL Server 8.0',
    [int]$Port = 3307
)

$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$localDir = Join-Path $projectRoot '.local\mysql'
$dataDir = Join-Path $localDir 'data'
$logDir = Join-Path $localDir 'logs'
$iniPath = Join-Path $localDir 'my.ini'

function Resolve-MySqlBaseDir {
    param([string]$Preferred)
    if (Test-Path (Join-Path $Preferred 'bin\mysqld.exe')) {
        return $Preferred
    }
    $candidates = @()
    if (Test-Path 'C:\Program Files\MySQL') {
        $candidates = Get-ChildItem 'C:\Program Files\MySQL' -Directory -ErrorAction SilentlyContinue |
            Where-Object { Test-Path (Join-Path $_.FullName 'bin\mysqld.exe') } |
            Sort-Object Name -Descending
    }
    if ($candidates.Count -gt 0) {
        return $candidates[0].FullName
    }
    throw "MySQL Server (mysqld.exe) was not found. Install MySQL 8 or pass -MySqlBaseDir 'C:\Path\To\MySQL'."
}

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

$MySqlBaseDir = Resolve-MySqlBaseDir -Preferred $MySqlBaseDir
$mysqld = Join-Path $MySqlBaseDir 'bin\mysqld.exe'

if (Test-LocalPort -PortNumber $Port) {
    Write-Host "MySQL is already listening on 127.0.0.1:$Port."
    return
}

if (-not (Test-Path $iniPath)) {
    throw "Local MySQL configuration not found: $iniPath. Run scripts\setup-local-mysql.ps1 first."
}
if (-not (Test-Path (Join-Path $dataDir 'mysql'))) {
    throw "Local MySQL data directory is not initialized. Run scripts\setup-local-mysql.ps1 first."
}

New-Item -ItemType Directory -Force -Path $logDir | Out-Null
$argumentLine = '--defaults-file="' + $iniPath + '"'
Start-Process -FilePath $mysqld -ArgumentList $argumentLine -WindowStyle Hidden | Out-Null

for ($i = 0; $i -lt 60; $i++) {
    Start-Sleep -Milliseconds 500
    if (Test-LocalPort -PortNumber $Port) {
        Write-Host "Local MySQL started on 127.0.0.1:$Port."
        Write-Host "Data directory: $dataDir"
        return
    }
}

$logFile = Join-Path $logDir 'mysqld.err'
$details = ''
if (Test-Path $logFile) {
    $details = (Get-Content -Path $logFile -Tail 20 -ErrorAction SilentlyContinue) -join [Environment]::NewLine
}
throw "MySQL did not start in time. See $logFile`n$details"
