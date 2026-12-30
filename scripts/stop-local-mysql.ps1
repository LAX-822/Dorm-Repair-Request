<#
【代码分类】数据库设计与数据持久层（便携式 MySQL 脚本）—— 成员 5 负责
【核心功能】安全关闭项目本地隔离 MySQL 8.0 实例（端口 3307），不干扰本机系统 MySQL 服务。

.SYNOPSIS
    Gracefully stop the project-local MySQL instance on port 3307.
    The MySQL Windows service (port 3306) is never touched.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\stop-local-mysql.ps1
#>
[CmdletBinding()]
param(
    [string]$MySqlBaseDir = 'C:\Program Files\MySQL\MySQL Server 8.0',
    [int]$Port = 3307
)

$ErrorActionPreference = 'Stop'

$projectRoot = Split-Path -Parent $PSScriptRoot
$localDir = Join-Path $projectRoot '.local\mysql'
$rootPasswordFile = Join-Path $localDir 'root-password.txt'

function Resolve-MySqlBaseDir {
    param([string]$Preferred)
    if (Test-Path (Join-Path $Preferred 'bin\mysqladmin.exe')) {
        return $Preferred
    }
    $candidates = @()
    if (Test-Path 'C:\Program Files\MySQL') {
        $candidates = Get-ChildItem 'C:\Program Files\MySQL' -Directory -ErrorAction SilentlyContinue |
            Where-Object { Test-Path (Join-Path $_.FullName 'bin\mysqladmin.exe') } |
            Sort-Object Name -Descending
    }
    if ($candidates.Count -gt 0) {
        return $candidates[0].FullName
    }
    throw "MySQL Server (mysqladmin.exe) was not found. Install MySQL 8 or pass -MySqlBaseDir 'C:\Path\To\MySQL'."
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
$mysqladmin = Join-Path $MySqlBaseDir 'bin\mysqladmin.exe'

if (-not (Test-LocalPort -PortNumber $Port)) {
    Write-Host "Local MySQL is not listening on 127.0.0.1:$Port."
    return
}
if (-not (Test-Path $rootPasswordFile)) {
    throw "Root password file not found: $rootPasswordFile. Cannot stop the local instance gracefully."
}

$rootPassword = (Get-Content -Path $rootPasswordFile -Raw).Trim()
$previousPassword = $env:MYSQL_PWD
$previousErrorAction = $ErrorActionPreference
try {
    $env:MYSQL_PWD = $rootPassword
    $ErrorActionPreference = 'Continue'
    $output = & $mysqladmin -h 127.0.0.1 -P $Port -u root shutdown 2>&1
    $exitCode = $LASTEXITCODE
} finally {
    $ErrorActionPreference = $previousErrorAction
    if ($null -ne $previousPassword) {
        $env:MYSQL_PWD = $previousPassword
    } else {
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    }
}

if ($exitCode -ne 0) {
    throw "Could not stop the local MySQL instance: $output"
}

for ($i = 0; $i -lt 30; $i++) {
    Start-Sleep -Milliseconds 300
    if (-not (Test-LocalPort -PortNumber $Port)) {
        Write-Host "Local MySQL stopped (127.0.0.1:$Port is closed)."
        return
    }
}
throw "MySQL was asked to shut down, but port $Port is still listening. Check .local\mysql\logs\mysqld.err."
