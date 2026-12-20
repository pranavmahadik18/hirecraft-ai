$ErrorActionPreference = 'Stop'

$baseUrl = 'http://localhost:5173'
$email = 'pranavmahadik2005@gmail.com'
$password = Read-Host "Existing HireCraft password for $email (input is hidden)" -AsSecureString
$passwordPlain = $null
$requestBody = $null
$token = $null

function ConvertTo-PlainText([securestring] $Value) {
    $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($Value)
    try {
        return [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer)
    } finally {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
    }
}

try {
    $passwordPlain = ConvertTo-PlainText $password
    $requestBody = @{
        email = $email
        password = $passwordPlain
    } | ConvertTo-Json -Compress

    $login = Invoke-RestMethod -Uri "$baseUrl/api/auth/login" -Method Post `
        -ContentType 'application/json' -Body $requestBody -TimeoutSec 15
    if ([string]::IsNullOrWhiteSpace($login.token)) {
        throw 'Login response did not contain a token.'
    }
    $token = $login.token

    $profile = Invoke-RestMethod -Uri "$baseUrl/api/auth/me" -Method Get `
        -Headers @{ Authorization = "Bearer $token" } -TimeoutSec 15
    if ($profile.email -ine $email) {
        throw 'The authenticated profile did not match the requested account.'
    }

    Write-Host '[PASS] Existing account login through the frontend proxy.'
    Write-Host '[PASS] GET /api/auth/me returned the expected account.'
} catch {
    $status = $null
    if ($_.Exception.Response -and $_.Exception.Response.StatusCode) {
        $status = [int] $_.Exception.Response.StatusCode
    }
    if ($status) {
        throw "Authentication verification failed with HTTP $status. Password and token values were not logged."
    }
    throw 'Authentication verification failed. Password and token values were not logged.'
} finally {
    if ($password) { $password.Dispose() }
    $passwordPlain = $null
    $requestBody = $null
    $token = $null
}
