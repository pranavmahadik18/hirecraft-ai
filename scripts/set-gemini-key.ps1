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

function Test-GeminiKey([string] $Key) {
    $encoded = [Uri]::EscapeDataString($Key)
    $checks = @(
        @{ Mode = 'header (x-goog-api-key)'; Uri = 'https://generativelanguage.googleapis.com/v1beta/models'; Headers = @{ 'x-goog-api-key' = $Key } },
        @{ Mode = 'query (?key=)'; Uri = "https://generativelanguage.googleapis.com/v1beta/models?key=$encoded"; Headers = @{} }
    )
    foreach ($check in $checks) {
        try {
            $resp = Invoke-RestMethod -Uri $check.Uri -Method Get -Headers $check.Headers -TimeoutSec 20
            $flashModels = @($resp.models | Where-Object { $_.name -match 'gemini.*flash' } | Select-Object -First 5 -ExpandProperty name)
            return @{ Ok = $true; Mode = $check.Mode; Models = $flashModels }
        } catch {
            $body = ''
            if ($_.Exception.Response) {
                try {
                    $reader = [IO.StreamReader]::new($_.Exception.Response.GetResponseStream())
                    $body = $reader.ReadToEnd()
                    $reader.Dispose()
                } catch {}
            }
            $lastError = "$($_.Exception.Message) $body"
        }
    }
    return @{ Ok = $false; Error = $lastError }
}

Write-Host 'Step 1: Copy your active Gemini API key from Google AI Studio (click the Copy icon).'
Write-Host 'Step 2: Come back here and press ENTER (do NOT paste the key into chat).'
[void](Read-Host 'Press ENTER once the key is copied to your clipboard')

$raw = Get-Clipboard -Raw
$key = if ($null -eq $raw) { '' } else { $raw.Trim().Trim('"').Trim("'") }
if ([string]::IsNullOrWhiteSpace($key)) {
    throw 'Your clipboard is empty. Click the Copy icon in Google AI Studio and rerun this script.'
}

$prefix = if ($key.StartsWith('AIza')) { 'AIza...' } elseif ($key.StartsWith('AQ.')) { 'AQ....' } else { 'OTHER' }
Write-Host "Clipboard check -> Length: $($key.Length) | Prefix: $prefix"
if ($key -match '\s') {
    throw 'The copied text contains spaces/newlines, so it is not a single API key. Click the Copy icon next to the key in Google AI Studio and try again.'
}

Write-Host 'Verifying key directly with Google Gemini API (your key is never printed)...'
$test = Test-GeminiKey $key
if (-not $test.Ok) {
    $safeMsg = $test.Error.Replace($key, '[REDACTED]')
    throw "Google rejected this key: $safeMsg"
}

Write-Host "[PASS] Key accepted via $($test.Mode)!"
if ($test.Models.Count -gt 0) {
    Write-Host "Sample Flash models available: $($test.Models -join ', ')"
}

$secretDirectory = Join-Path $env:LOCALAPPDATA 'HireCraft'
$secretFile = Join-Path $secretDirectory 'local-secrets.json'
if (-not (Test-Path -LiteralPath $secretDirectory)) {
    New-Item -ItemType Directory -Path $secretDirectory | Out-Null
    Set-CurrentUserOnlyAcl $secretDirectory -Directory
}

$existing = [ordered]@{ version = 1 }
if (Test-Path -LiteralPath $secretFile) {
    $parsed = Get-Content -Raw -LiteralPath $secretFile | ConvertFrom-Json
    foreach ($prop in $parsed.PSObject.Properties) {
        $existing[$prop.Name] = $prop.Value
    }
}

$secureKey = ConvertTo-SecureString -String $key -AsPlainText -Force
try {
    $existing['geminiApiKey'] = ConvertFrom-SecureString -SecureString $secureKey
} finally {
    $secureKey.Dispose()
    $key = $null
}

$json = $existing | ConvertTo-Json
[IO.File]::WriteAllText($secretFile, $json, [Text.UTF8Encoding]::new($false))
Set-CurrentUserOnlyAcl $secretFile
Set-Clipboard -Value $null

Write-Host '[PASS] Saved encrypted with Windows DPAPI in %LOCALAPPDATA%\HireCraft\local-secrets.json and cleared clipboard.'
Write-Host 'Now restart the backend with: .\scripts\start-local.ps1'
