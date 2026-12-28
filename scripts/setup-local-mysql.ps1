<#
.SYNOPSIS
    Initialize and start the project-local MySQL 8 instance (port 3307) and create the database.

.DESCRIPTION
    - Data is stored under .local\mysql\data, isolated from any MySQL already installed on this PC.
    - Creates the dorm_repair database, sys_user table, demo accounts and the limited dorm_app account.
    - Safe to re-run: existing tables and accounts are preserved.
    - The script never connects to, stops, or modifies the MySQL Windows service.

.EXAMPLE
    powershell -ExecutionPolicy Bypass -File .\scripts\setup-local-mysql.ps1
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
$rootPasswordFile = Join-Path $localDir 'root-password.txt'
$sqlDir = Join-Path $projectRoot 'sql'

# Local development credentials. Change them here and in sql\create_app_user.sql together if needed.
$rootPassword = 'DormRepairRoot@3307'
$appUser = 'dorm_app'
$appPassword = 'DormRepair@3307'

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

function Set-MySqlPasswordEnvironment {
    param([string]$Password)
    if ($Password) {
        $env:MYSQL_PWD = $Password
    } else {
        Remove-Item Env:MYSQL_PWD -ErrorAction SilentlyContinue
    }
}

function Restore-EnvironmentValue {
    param([string]$Name, $Value)
    if ($null -ne $Value) {
        Set-Item -Path "Env:$Name" -Value $Value
    } else {
        Remove-Item -Path "Env:$Name" -ErrorAction SilentlyContinue
    }
}

function Invoke-RootSqlFile {
    param([string]$File, [string]$Password)
    if (-not (Test-Path $File)) {
        throw "SQL file not found: $File"
    }
    $sqlText = [System.IO.File]::ReadAllText($File, [System.Text.Encoding]::UTF8)
    $previousPassword = $env:MYSQL_PWD
    try {
        Set-MySqlPasswordEnvironment -Password $Password
        $baseName = [System.IO.Path]::GetFileNameWithoutExtension($File)
        $outFile = Join-Path $logDir ("sql-{0}.out" -f $baseName)
        $errFile = Join-Path $logDir ("sql-{0}.err" -f $baseName)

        # Use .NET Process so stdin can be fed as UTF-8 and paths containing spaces work.
        $startInfo = New-Object System.Diagnostics.ProcessStartInfo
        $startInfo.FileName = $mysql
        $startInfo.Arguments = "--default-character-set=utf8mb4 -h 127.0.0.1 -P $Port -u root"
        $startInfo.UseShellExecute = $false
        $startInfo.CreateNoWindow = $true
        $startInfo.RedirectStandardInput = $true
        $startInfo.RedirectStandardOutput = $true
        $startInfo.RedirectStandardError = $true
        $startInfo.StandardOutputEncoding = [System.Text.Encoding]::UTF8
        $startInfo.StandardErrorEncoding = [System.Text.Encoding]::UTF8

        $process = New-Object System.Diagnostics.Process
        $process.StartInfo = $startInfo
        [void]$process.Start()
        $stdoutTask = $process.StandardOutput.ReadToEndAsync()
        $stderrTask = $process.StandardError.ReadToEndAsync()
        # Write raw UTF-8 bytes so Chinese comments and seed data are not garbled on Windows PowerShell 5.1.
        $sqlBytes = [System.Text.Encoding]::UTF8.GetBytes($sqlText)
        $process.StandardInput.BaseStream.Write($sqlBytes, 0, $sqlBytes.Length)
        $process.StandardInput.BaseStream.Flush()
        $process.StandardInput.Close()
        $process.WaitForExit()
        $stdoutText = $stdoutTask.Result
        $stderrText = $stderrTask.Result
        if ($stdoutText) { [System.IO.File]::WriteAllText($outFile, $stdoutText, [System.Text.Encoding]::UTF8) }
        if ($stderrText) { [System.IO.File]::WriteAllText($errFile, $stderrText, [System.Text.Encoding]::UTF8) }
        $exitCode = $process.ExitCode
        $process.Dispose()
        if ($exitCode -ne 0) {
            if (-not $stderrText) { $stderrText = 'No error output was captured.' }
            throw "MySQL failed while executing $File (exit code $exitCode): $stderrText"
        }
    } finally {
        Restore-EnvironmentValue -Name 'MYSQL_PWD' -Value $previousPassword
    }
}

function Invoke-RootSqlText {
    param([string]$Sql, [string]$Password)
    $previousPassword = $env:MYSQL_PWD
    $previousErrorAction = $ErrorActionPreference
    try {
        Set-MySqlPasswordEnvironment -Password $Password
        $ErrorActionPreference = 'Continue'
        $output = & $mysql --default-character-set=utf8mb4 -h 127.0.0.1 -P $Port -u root -e $Sql 2>&1
        $exitCode = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $previousErrorAction
        Restore-EnvironmentValue -Name 'MYSQL_PWD' -Value $previousPassword
    }
    if ($exitCode -ne 0) {
        throw "MySQL command failed: $output"
    }
}

function Test-RootLogin {
    param([string]$Password)
    $previousPassword = $env:MYSQL_PWD
    $previousErrorAction = $ErrorActionPreference
    try {
        Set-MySqlPasswordEnvironment -Password $Password
        $ErrorActionPreference = 'Continue'
        & $mysql -h 127.0.0.1 -P $Port -u root -e 'SELECT 1;' *> $null
        return ($LASTEXITCODE -eq 0)
    } finally {
        $ErrorActionPreference = $previousErrorAction
        Restore-EnvironmentValue -Name 'MYSQL_PWD' -Value $previousPassword
    }
}

function Wait-RootLogin {
    param([string]$Password, [int]$TimeoutSeconds = 30)
    $deadline = (Get-Date).AddSeconds($TimeoutSeconds)
    while ((Get-Date) -lt $deadline) {
        if (Test-RootLogin -Password $Password) {
            return $true
        }
        Start-Sleep -Milliseconds 500
    }
    return $false
}

function Start-LocalMySqlProcess {
    if (Test-LocalPort -PortNumber $Port) {
        Write-Host "MySQL is already listening on 127.0.0.1:$Port."
        return
    }
    $argumentLine = '--defaults-file=".local/mysql/my.ini"'
    Start-Process -FilePath $mysqld -ArgumentList $argumentLine -WorkingDirectory $projectRoot -WindowStyle Hidden | Out-Null
    for ($i = 0; $i -lt 60; $i++) {
        Start-Sleep -Milliseconds 500
        if (Test-LocalPort -PortNumber $Port) {
            Write-Host "MySQL is listening on 127.0.0.1:$Port."
            return
        }
    }
    $logFile = Join-Path $logDir 'mysqld.err'
    $details = ''
    if (Test-Path $logFile) {
        $details = (Get-Content -Path $logFile -Tail 20 -ErrorAction SilentlyContinue) -join [Environment]::NewLine
    }
    throw "MySQL did not start in time. See $logFile`n$details"
}

# ---------------------------------------------------------------------------
# Resolve tools and prepare directories
# ---------------------------------------------------------------------------
$MySqlBaseDir = Resolve-MySqlBaseDir -Preferred $MySqlBaseDir
$mysqld = Join-Path $MySqlBaseDir 'bin\mysqld.exe'
$mysql = Join-Path $MySqlBaseDir 'bin\mysql.exe'
$mysqladmin = Join-Path $MySqlBaseDir 'bin\mysqladmin.exe'

New-Item -ItemType Directory -Force -Path $localDir, $dataDir, $logDir | Out-Null

$iniContent = @"
[mysqld]
basedir=$($MySqlBaseDir -replace '\\', '/')
datadir=$($dataDir -replace '\\', '/')
port=$Port
bind-address=127.0.0.1
mysqlx=0
character-set-server=utf8mb4
collation-server=utf8mb4_unicode_ci
default-time-zone=+08:00
skip-log-bin
innodb_buffer_pool_size=128M
log-error=$($logDir -replace '\\', '/')/mysqld.err
pid-file=$($localDir -replace '\\', '/')/mysqld.pid
"@
$ansiCodePage = [System.Globalization.CultureInfo]::CurrentCulture.TextInfo.ANSICodePage
$iniEncoding = [System.Text.Encoding]::GetEncoding($ansiCodePage)
[System.IO.File]::WriteAllText($iniPath, $iniContent + "`r`n", $iniEncoding)

$freshInstance = -not (Test-Path (Join-Path $dataDir 'mysql'))
$storedRootPassword = $null
if (Test-Path $rootPasswordFile) {
    $storedRootPassword = (Get-Content -Path $rootPasswordFile -Raw).Trim()
}

if ($freshInstance) {
    $existingItems = @(Get-ChildItem -Path $dataDir -Force -ErrorAction SilentlyContinue)
    if ($existingItems.Count -gt 0) {
        throw "The data directory exists but is not an initialized MySQL data directory: $dataDir. Move or remove it manually, then re-run this script."
    }

    Write-Host '[1/4] Initializing a new MySQL data directory...'
    $initializeLog = Join-Path $logDir 'initialize.log'
    $previousErrorAction = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        & $mysqld --no-defaults --initialize-insecure "--basedir=$MySqlBaseDir" "--datadir=$dataDir" --console *> $initializeLog
        $initializeExitCode = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $previousErrorAction
    }
    if ($initializeExitCode -ne 0) {
        throw "MySQL data directory initialization failed. See $initializeLog"
    }

    Write-Host '[2/4] Starting MySQL and creating the database...'
    Start-LocalMySqlProcess
    if (-not (Wait-RootLogin -Password '' -TimeoutSeconds 30)) {
        throw "MySQL started, but the initial root login failed. See $(Join-Path $logDir 'mysqld.err')."
    }

    Invoke-RootSqlFile -File (Join-Path $sqlDir 'create_app_user.sql') -Password ''
    Invoke-RootSqlFile -File (Join-Path $sqlDir 'dorm_repair.sql') -Password ''

    Write-Host '[3/4] Setting the local root password...'
    Invoke-RootSqlText -Password '' -Sql "ALTER USER 'root'@'localhost' IDENTIFIED BY '$rootPassword';"
    [System.IO.File]::WriteAllText($rootPasswordFile, $rootPassword + "`r`n", [System.Text.Encoding]::ASCII)
    $storedRootPassword = $rootPassword
} else {
    Write-Host '[1/2] Existing local data directory found; starting MySQL...'
    Start-LocalMySqlProcess

    if ($null -eq $storedRootPassword) {
        # The previous initialization may have been interrupted before the root password was saved.
        if (Wait-RootLogin -Password '' -TimeoutSeconds 5) {
            Invoke-RootSqlText -Password '' -Sql "ALTER USER 'root'@'localhost' IDENTIFIED BY '$rootPassword';"
            [System.IO.File]::WriteAllText($rootPasswordFile, $rootPassword + "`r`n", [System.Text.Encoding]::ASCII)
            $storedRootPassword = $rootPassword
        } else {
            throw "The local root password file is missing and root cannot log in with an empty password. Check $rootPasswordFile."
        }
    } elseif (-not (Wait-RootLogin -Password $storedRootPassword -TimeoutSeconds 20)) {
        throw "Cannot log in as root with the password stored in $rootPasswordFile. The local instance may be corrupted or the password was changed manually."
    }

    Write-Host '[2/2] Applying idempotent database scripts...'
    Invoke-RootSqlFile -File (Join-Path $sqlDir 'create_app_user.sql') -Password $storedRootPassword
    Invoke-RootSqlFile -File (Join-Path $sqlDir 'dorm_repair.sql') -Password $storedRootPassword
}

# Verify the application account can read the seeded users.
$previousPassword = $env:MYSQL_PWD
$previousErrorAction = $ErrorActionPreference
try {
    Set-MySqlPasswordEnvironment -Password $appPassword
    $ErrorActionPreference = 'Continue'
    $userCount = & $mysql -h 127.0.0.1 -P $Port -u $appUser -D dorm_repair -N -B -e 'SELECT COUNT(*) FROM sys_user;' 2>&1
    $verifyExitCode = $LASTEXITCODE
} finally {
    $ErrorActionPreference = $previousErrorAction
    Restore-EnvironmentValue -Name 'MYSQL_PWD' -Value $previousPassword
}
if ($verifyExitCode -ne 0) {
    throw "The database was initialized, but the application account could not query sys_user: $userCount"
}

Write-Host ''
Write-Host 'Local MySQL is ready.' -ForegroundColor Green
Write-Host "  Endpoint       : 127.0.0.1:$Port"
Write-Host '  Database       : dorm_repair'
Write-Host "  App account    : $appUser / $appPassword"
Write-Host "  Root password  : saved in $rootPasswordFile"
Write-Host "  Seeded users   : $userCount"
Write-Host 'Next: start the backend (scripts\start-backend.ps1) and frontend (scripts\start-frontend.ps1).'
