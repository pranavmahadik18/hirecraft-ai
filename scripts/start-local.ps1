$ErrorActionPreference = 'Stop'

function Set-CurrentUserOnlyAcl([string] $Path, [switch] $Directory) {
    $currentUser = [Security.Principal.WindowsIdentity]::GetCurrent().User
    $item = Get-Item -LiteralPath $Path
    $acl = $item.GetAccessControl([Security.AccessControl.AccessControlSections]::Access)
    $acl.SetAccessRuleProtection($true, $false)

    foreach ($existing in @($acl.GetAccessRules($true, $false, [Security.Principal.SecurityIdentifier]))) {
        [void]$acl.RemoveAccessRuleSpecific($existing)
    }

    if ($Directory) {
        $inheritance = [System.Security.AccessControl.InheritanceFlags]::ContainerInherit -bor
                [System.Security.AccessControl.InheritanceFlags]::ObjectInherit
        $rule = [System.Security.AccessControl.FileSystemAccessRule]::new(
            $currentUser,
            [System.Security.AccessControl.FileSystemRights]::FullControl,
            $inheritance,
            [System.Security.AccessControl.PropagationFlags]::None,
            [System.Security.AccessControl.AccessControlType]::Allow)
    } else {
        $rule = [System.Security.AccessControl.FileSystemAccessRule]::new(
            $currentUser,
            [System.Security.AccessControl.FileSystemRights]::FullControl,
            [System.Security.AccessControl.AccessControlType]::Allow)
    }

    $acl.AddAccessRule($rule)
    $item.SetAccessControl($acl)
}

function ConvertTo-PlainText([securestring] $Value) {
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Value)
    try {
        return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    }
}

function New-JwtSecret {
    $bytes = New-Object byte[] 48
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    try {
        $rng.GetBytes($bytes)
        return [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
    } finally {
        [Array]::Clear($bytes, 0, $bytes.Length)
        $rng.Dispose()
    }
}

$originalEnvironment = @{}
$environmentNames = @(
    'DB_URL',
    'DB_USERNAME',
    'DB_PASSWORD',
    'JWT_SECRET',
    'GEMINI_API_KEY',
    'SERVER_PORT',
    'CLIENT_ORIGIN'
)
foreach ($name in $environmentNames) {
    $originalEnvironment[$name] = [Environment]::GetEnvironmentVariable($name, 'Process')
}

$secretDirectory = Join-Path $env:LOCALAPPDATA 'HireCraft'
$secretFile = Join-Path $secretDirectory 'local-secrets.json'
$dbPassword = $null
$jwtSecret = $null
$dbPasswordPlain = $null
$jwtSecretPlain = $null
$geminiKey = $null
$geminiKeyPlain = $null
$savedSecrets = $null

try {
    if (-not (Test-NetConnection -ComputerName 127.0.0.1 -Port 3306 -InformationLevel Quiet)) {
        throw 'MySQL is not reachable at 127.0.0.1:3306.'
    }

    if (-not (Test-Path -LiteralPath $secretDirectory)) {
        New-Item -ItemType Directory -Path $secretDirectory | Out-Null
        Set-CurrentUserOnlyAcl $secretDirectory -Directory
    }

    if (Test-Path -LiteralPath $secretFile) {
        Set-CurrentUserOnlyAcl $secretFile
        try {
            $savedSecrets = Get-Content -Raw -LiteralPath $secretFile | ConvertFrom-Json
        } catch {
            throw 'The encrypted local secret store could not be read. It was left unchanged.'
        }
        if ($savedSecrets.version -ne 1 -or
                [string]::IsNullOrWhiteSpace($savedSecrets.dbPassword) -or
                [string]::IsNullOrWhiteSpace($savedSecrets.jwtSecret)) {
            throw 'The encrypted local secret store is incomplete. It was left unchanged.'
        }
    }

    if (-not [string]::IsNullOrEmpty($env:DB_PASSWORD)) {
        $dbPassword = ConvertTo-SecureString -String $env:DB_PASSWORD -AsPlainText -Force
    } elseif ($savedSecrets) {
        try {
            $dbPassword = ConvertTo-SecureString -String $savedSecrets.dbPassword
        } catch {
            throw 'The saved MySQL password could not be decrypted for this Windows account.'
        }
    } else {
        $dbPassword = Read-Host 'MySQL password for root@localhost:3306 (input is hidden)' -AsSecureString
    }

    if (-not [string]::IsNullOrEmpty($env:JWT_SECRET)) {
        $jwtSecret = ConvertTo-SecureString -String $env:JWT_SECRET -AsPlainText -Force
    } elseif ($savedSecrets) {
        try {
            $jwtSecret = ConvertTo-SecureString -String $savedSecrets.jwtSecret
        } catch {
            throw 'The saved JWT secret could not be decrypted for this Windows account.'
        }
    } else {
        $jwtSecretPlain = New-JwtSecret
        $jwtSecret = ConvertTo-SecureString -String $jwtSecretPlain -AsPlainText -Force
    }

    $dbPasswordPlain = ConvertTo-PlainText $dbPassword
    $jwtSecretPlain = ConvertTo-PlainText $jwtSecret
    if ($jwtSecretPlain.Length -lt 32) {
        throw 'JWT_SECRET must be at least 32 characters. No secret was generated over an existing value.'
    }

    $protectedSecretsMap = [ordered]@{
        version = 1
        dbPassword = ConvertFrom-SecureString -SecureString $dbPassword
        jwtSecret = ConvertFrom-SecureString -SecureString $jwtSecret
    }
    if ($savedSecrets -and -not [string]::IsNullOrWhiteSpace($savedSecrets.geminiApiKey)) {
        $protectedSecretsMap['geminiApiKey'] = $savedSecrets.geminiApiKey
    }
    $protectedSecrets = $protectedSecretsMap | ConvertTo-Json
    [IO.File]::WriteAllText(
        $secretFile,
        $protectedSecrets,
        [Text.UTF8Encoding]::new($false))
    Set-CurrentUserOnlyAcl $secretFile

    $apiPort = 8181
    if (-not [string]::IsNullOrWhiteSpace($originalEnvironment.SERVER_PORT)) {
        if (-not [int]::TryParse($originalEnvironment.SERVER_PORT, [ref] $apiPort) -or
                $apiPort -lt 1 -or $apiPort -gt 65535) {
            throw 'SERVER_PORT must be a valid TCP port.'
        }
    }
    if (Get-NetTCPConnection -State Listen -LocalPort $apiPort -ErrorAction SilentlyContinue) {
        throw "The configured backend port $apiPort is already in use."
    }

    if (-not [string]::IsNullOrEmpty($env:GEMINI_API_KEY)) {
        $geminiKeyPlain = $env:GEMINI_API_KEY.Trim().Trim('"').Trim("'")
    } elseif ($savedSecrets -and -not [string]::IsNullOrWhiteSpace($savedSecrets.geminiApiKey)) {
        try {
            $geminiKey = ConvertTo-SecureString -String $savedSecrets.geminiApiKey
            $geminiKeyPlain = ConvertTo-PlainText $geminiKey
        } catch {
            Write-Warning 'The saved Gemini API key could not be decrypted; AI features will be unavailable until you rerun .\scripts\set-gemini-key.ps1.'
        }
    }

    $env:DB_URL = 'jdbc:mysql://localhost:3306/hirecraft'
    $env:DB_USERNAME = 'root'
    $env:DB_PASSWORD = $dbPasswordPlain
    $env:JWT_SECRET = $jwtSecretPlain
    if (-not [string]::IsNullOrWhiteSpace($geminiKeyPlain)) {
        $env:GEMINI_API_KEY = $geminiKeyPlain
    }
    $env:SERVER_PORT = [string] $apiPort
    $env:CLIENT_ORIGIN = 'http://localhost:5173'

    Push-Location (Split-Path -Parent $PSScriptRoot)
    try {
        Write-Host "Starting HireCraft API on port $apiPort."
        if ([string]::IsNullOrWhiteSpace($env:GEMINI_API_KEY)) {
            Write-Host 'Note: GEMINI_API_KEY is not set in this shell. Auth, resumes, and PDF/DOCX exports will work, while AI features need GEMINI_API_KEY.'
        }
        Write-Host 'In a second VS Code terminal, start the frontend with: npm run client:dev'
        npm run server:dev
        if ($LASTEXITCODE -ne 0) {
            throw "HireCraft API exited with code $LASTEXITCODE."
        }
    } finally {
        Pop-Location
    }
} finally {
    foreach ($name in $environmentNames) {
        [Environment]::SetEnvironmentVariable($name, $originalEnvironment[$name], 'Process')
    }
    if ($dbPassword) { $dbPassword.Dispose() }
    if ($jwtSecret) { $jwtSecret.Dispose() }
    if ($geminiKey) { $geminiKey.Dispose() }
    $dbPasswordPlain = $null
    $jwtSecretPlain = $null
    $geminiKeyPlain = $null
    $savedSecrets = $null
}
