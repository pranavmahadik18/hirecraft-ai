$ErrorActionPreference = 'Stop'

function ConvertTo-PlainText([securestring] $Value) {
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Value)
    try {
        return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    }
}

function Escape-MySqlOption([string] $Value) {
    return $Value.Replace('\', '\\').Replace('"', '\"')
}

function New-MySqlOptionFile([string] $Path, [string] $User, [string] $Password) {
    $contents = "[client]`r`nuser=$User`r`npassword=`"$(Escape-MySqlOption $Password)`"`r`nhost=127.0.0.1`r`nprotocol=tcp`r`n"
    [IO.File]::WriteAllText($Path, $contents, [Text.Encoding]::ASCII)
    $item = Get-Item -LiteralPath $Path
    $acl = $item.GetAccessControl([Security.AccessControl.AccessControlSections]::Access)
    $acl.SetAccessRuleProtection($true, $false)
    foreach ($existing in @($acl.GetAccessRules($true, $false, [Security.Principal.SecurityIdentifier]))) {
        [void]$acl.RemoveAccessRuleSpecific($existing)
    }
    $identity = [Security.Principal.WindowsIdentity]::GetCurrent().User
    $rule = [System.Security.AccessControl.FileSystemAccessRule]::new(
        $identity,
        [System.Security.AccessControl.FileSystemRights]::FullControl,
        [System.Security.AccessControl.AccessControlType]::Allow)
    $acl.AddAccessRule($rule)
    $item.SetAccessControl($acl)
}

function Invoke-MySql([string] $Executable, [string] $OptionFile, [string] $Sql) {
    $startInfo = New-Object Diagnostics.ProcessStartInfo
    $startInfo.FileName = $Executable
    $startInfo.Arguments = "--defaults-extra-file=`"$OptionFile`" --batch --skip-column-names"
    $startInfo.UseShellExecute = $false
    $startInfo.CreateNoWindow = $true
    $startInfo.RedirectStandardInput = $true
    $startInfo.RedirectStandardOutput = $true
    $startInfo.RedirectStandardError = $true
    $process = New-Object Diagnostics.Process
    $process.StartInfo = $startInfo
    [void]$process.Start()
    $process.StandardInput.WriteLine($Sql)
    $process.StandardInput.Close()
    $stdout = $process.StandardOutput.ReadToEnd()
    $stderr = $process.StandardError.ReadToEnd()
    $process.WaitForExit()
    if ($process.ExitCode -ne 0) {
        throw "MySQL rejected the connection or setup statement. Check the administrator account and MySQL privileges. $($stderr.Trim())"
    }
    return $stdout.Trim()
}

if (-not (Test-NetConnection -ComputerName 127.0.0.1 -Port 3306 -InformationLevel Quiet)) {
    throw 'MySQL is not reachable at 127.0.0.1:3306. Start the MySQL80 service and retry.'
}

$mysql = (Get-Command mysql.exe -ErrorAction SilentlyContinue).Source
if (-not $mysql) {
    $candidate = Join-Path $env:ProgramFiles 'MySQL\MySQL Server 8.0\bin\mysql.exe'
    if (Test-Path $candidate) { $mysql = $candidate }
}
if (-not $mysql) {
    $candidate = Join-Path $env:ProgramFiles 'MySQL\mysql.exe'
    if (Test-Path $candidate) { $mysql = $candidate }
}
if (-not $mysql) {
    throw 'mysql.exe was not found. Install the MySQL command-line client or add it to PATH.'
}

$dbUser = Read-Host 'MySQL username (default root)'
if ([string]::IsNullOrWhiteSpace($dbUser)) { $dbUser = 'root' }
if ($dbUser -notmatch '^[A-Za-z0-9_]{1,32}$') { throw 'Use a MySQL username with letters, digits, or underscores only.' }
$dbPassword = ConvertTo-PlainText (Read-Host 'MySQL password' -AsSecureString)

$jwtBytes = New-Object byte[] 48
$rng = [Security.Cryptography.RandomNumberGenerator]::Create()
try { $rng.GetBytes($jwtBytes) } finally { $rng.Dispose() }
$jwtSecret = [Convert]::ToBase64String($jwtBytes).TrimEnd('=').Replace('+', 'C').Replace('/', 'D')

$mysqlOptions = Join-Path $env:TEMP ('hirecraft-mysql-' + [guid]::NewGuid().ToString('N') + '.cnf')
try {
    New-MySqlOptionFile $mysqlOptions $dbUser $dbPassword
    $databaseCheck = Invoke-MySql $mysql $mysqlOptions @"
CREATE DATABASE IF NOT EXISTS hirecraft CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE hirecraft;
SELECT DATABASE();
"@
    if ($databaseCheck -ne 'hirecraft') { throw 'The MySQL account could not select the hirecraft database.' }
} finally {
    if (Test-Path $mysqlOptions) { Remove-Item -LiteralPath $mysqlOptions -Force }
}

$env:DB_URL = 'jdbc:mysql://localhost:3306/hirecraft'
$env:DB_USERNAME = $dbUser
$env:DB_PASSWORD = $dbPassword
$dbPassword = $null

$geminiSecure = Read-Host 'Enter Gemini API key' -AsSecureString
$geminiKey = ConvertTo-PlainText $geminiSecure
$geminiSecure.Dispose()
if ([string]::IsNullOrWhiteSpace($geminiKey) -or $geminiKey.Length -lt 20) {
    $clipboardKey = (Get-Clipboard -Raw).Trim()
    if (-not [string]::IsNullOrWhiteSpace($clipboardKey) -and $clipboardKey.Length -ge 20) {
        $useClipboard = Read-Host 'The secure prompt received too little input. Use the complete key from your clipboard? (Y/N)'
        if ($useClipboard -match '^[Yy]$') { $geminiKey = $clipboardKey }
    }
    $clipboardKey = $null
}
if ([string]::IsNullOrWhiteSpace($geminiKey) -or $geminiKey.Length -lt 20) {
    $geminiKey = $null
    throw 'The Gemini key looks too short. Copy the complete new key and retry.'
}

$env:JWT_SECRET = $jwtSecret
$env:GEMINI_API_KEY = $geminiKey

$env:GEMINI_MODEL = 'gemini-3.5-flash-lite'
$env:CLIENT_ORIGIN = 'http://localhost:5173'
$candidatePorts = @(8181, 8080, 8082, 8083)
$selectedPort = $null
foreach ($candidatePort in $candidatePorts) {
    if (-not (Test-NetConnection 127.0.0.1 -Port $candidatePort -InformationLevel Quiet)) {
        $selectedPort = $candidatePort
        break
    }
}
if ($null -eq $selectedPort) { throw 'Ports 8181, 8080, 8082, and 8083 are busy. Free one and rerun configuration.' }
$env:SERVER_PORT = [string]$selectedPort
$env:HIRECRAFT_API_URL = "http://localhost:$selectedPort"
$env:API_PROXY_TARGET = $env:HIRECRAFT_API_URL
$geminiKey = $null

Write-Host 'The hirecraft database exists and the MySQL login was verified.'
Write-Host 'For local development, the configured MySQL account is used directly. Use a least-privilege account outside local development.'
Write-Host 'Credentials are set only in this PowerShell process; no secret file was created.'
Write-Host "HireCraft API will use port $selectedPort."
Write-Host 'Start the app in this same terminal with: npm run dev'
Write-Host 'When Spring is ready, run in another terminal: .\scripts\verify-live.ps1'
