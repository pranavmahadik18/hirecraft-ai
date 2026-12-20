$ErrorActionPreference = 'Stop'

function Invoke-Api([string] $Method, [string] $Path, [string] $Token, $Body = $null) {
    $headers = @{}
    if ($Token) { $headers.Authorization = "Bearer $Token" }
    $parameters = @{
        Uri = "$baseUrl$Path"
        Method = $Method
        Headers = $headers
        TimeoutSec = 180
        UseBasicParsing = $true
    }
    if ($null -ne $Body) {
        $parameters.ContentType = 'application/json'
        $parameters.Body = $Body | ConvertTo-Json -Depth 30 -Compress
    }
    try {
        return Invoke-RestMethod @parameters
    } catch {
        $message = $_.Exception.Message
        if ($_.Exception.Response) {
            $reader = [IO.StreamReader]::new($_.Exception.Response.GetResponseStream())
            $message = $reader.ReadToEnd()
            $reader.Dispose()
        }
        throw "API $Method $Path failed: $message"
    }
}

function Invoke-DocumentAnalysis([string] $Path, [string] $Filename, [string] $MimeType, [string] $Token, [string] $JobDescription) {
    $client = New-Object System.Net.Http.HttpClient
    $multipart = New-Object System.Net.Http.MultipartFormDataContent
    try {
        $client.Timeout = [TimeSpan]::FromSeconds(180)
        $client.DefaultRequestHeaders.Authorization =
            [System.Net.Http.Headers.AuthenticationHeaderValue]::new('Bearer', $Token)
        $bytes = [IO.File]::ReadAllBytes($Path)
        $file = [System.Net.Http.ByteArrayContent]::new($bytes)
        $file.Headers.ContentType = [System.Net.Http.Headers.MediaTypeHeaderValue]::Parse($MimeType)
        $multipart.Add($file, 'resume', $Filename)
        $multipart.Add([System.Net.Http.StringContent]::new($JobDescription), 'jobDescription')
        $multipart.Add([System.Net.Http.StringContent]::new('Java Backend Developer'), 'jobTitle')
        $response = $client.PostAsync("$baseUrl/api/ats/analyze", $multipart).GetAwaiter().GetResult()
        $json = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
        if (-not $response.IsSuccessStatusCode) {
            throw "ATS analysis for $Filename failed with HTTP $([int]$response.StatusCode): $json"
        }
        return $json | ConvertFrom-Json
    } finally {
        $multipart.Dispose()
        $client.Dispose()
    }
}

if ($env:HIRECRAFT_API_URL) {
    $baseCandidates = @($env:HIRECRAFT_API_URL.TrimEnd('/'))
} else {
    $baseCandidates = @('http://localhost:8181', 'http://localhost:8080', 'http://localhost:8082', 'http://localhost:8083')
}
$baseUrl = $null
foreach ($candidate in $baseCandidates) {
    try {
        $candidateHealth = Invoke-RestMethod -Uri "$candidate/api/health" -TimeoutSec 3
        if ($candidateHealth.status -eq 'ok') {
            $baseUrl = $candidate
            break
        }
    } catch {
        continue
    }
}
if (-not $baseUrl) {
    throw 'Could not find a running HireCraft API. Configure locally, start it with npm run dev, then rerun this script in another terminal.'
}
Write-Host "[PASS] Spring Boot health at $baseUrl"

$suffix = [guid]::NewGuid().ToString('N')
$email = "live-check-$suffix@example.test"
$password = 'Local-live-check-' + $suffix.Substring(0, 12)
$registration = Invoke-Api 'POST' '/api/auth/register' $null @{
    name = 'HireCraft Live Check'
    email = $email
    password = $password
}
if (-not $registration.token) { throw 'Registration did not return a JWT.' }
$login = Invoke-Api 'POST' '/api/auth/login' $null @{ email = $email; password = $password }
if (-not $login.token) { throw 'Login did not return a JWT.' }
$token = $login.token
$profile = Invoke-Api 'GET' '/api/auth/me' $token
if ($profile.email -ne $email) { throw 'JWT profile did not match the newly registered account.' }
Write-Host '[PASS] MySQL registration, password login, and JWT-protected profile'

$interview = Invoke-Api 'POST' '/api/interviews' $token @{
    role = 'Java Developer'
    level = 'Fresher'
    category = 'Technical'
    difficulty = 'Easy'
}
if (-not $interview._id -or $interview.questions.Count -lt 3) {
    throw 'Gemini did not generate a usable set of interview questions.'
}
Write-Host "[PASS] Live Gemini interview question generation ($($interview.questions.Count) questions)"
$answerText = 'For this practice example, I would first clarify the requirements, then describe a small project, explain the trade-offs I considered, and test the behavior before improving it.'
foreach ($question in $interview.questions) {
    $answer = Invoke-Api 'POST' "/api/interviews/$($interview._id)/answer" $token @{ answer = $answerText }
    if ($null -eq $answer.evaluation.relevance -or $null -eq $answer.evaluation.technicalAccuracy -or
            $null -eq $answer.evaluation.communication -or [string]::IsNullOrWhiteSpace($answer.evaluation.improvedAnswer)) {
        throw 'Live Gemini answer evaluation did not include required feedback fields.'
    }
}
$report = Invoke-Api 'POST' "/api/interviews/$($interview._id)/complete" $token @{}
if ($null -eq $report.report.overallScore -or $report.report.recommendations.Count -eq 0) {
    throw 'Live Gemini interview report is incomplete.'
}
Write-Host "[PASS] Live Gemini answer evaluation and final report (score $($report.report.overallScore)/100)"

$resumeContent = @{
    personal = @{
        name = 'HireCraft Demo Candidate'
        email = $email
        phone = '555-0100'
        location = 'Local test profile'
        linkedin = ''
        website = ''
        role = 'Java Developer'
        summary = ''
    }
    education = @(@{ school = 'Sample Technical Institute'; degree = 'Computer Science'; dates = '2024-2026'; details = 'Integration-test sample data' })
    skills = 'Java, Spring Boot, REST APIs, SQL'
    experience = @(@{ company = 'Sample Workshop'; role = 'Project Contributor'; dates = '2025'; bullets = @('Built a Java REST endpoint for a sample inventory application.') })
    projects = @(@{ name = 'Sample Inventory API'; tech = 'Java, Spring Boot, MySQL'; bullets = @('Created REST endpoints and connected them to a relational database.') })
    certifications = ''
    achievements = ''
}
$summary = Invoke-Api 'POST' '/api/resumes/ai/summary' $token @{
    role = 'Java Developer'
    details = 'Built a Java REST endpoint for a sample inventory application. Created REST endpoints and connected them to a relational database. Skills include Java, Spring Boot, REST APIs, and SQL.'
}
if ([string]::IsNullOrWhiteSpace($summary.summary)) { throw 'Live Gemini resume summary was empty.' }
$resumeContent.personal.summary = $summary.summary
$improved = Invoke-Api 'POST' '/api/resumes/ai/improve' $token @{
    role = 'Java Developer'
    bullets = @('Built a Java REST endpoint for a sample inventory application.')
}
if ($improved.bullets.Count -ne 1 -or [string]::IsNullOrWhiteSpace($improved.bullets[0])) {
    throw 'Live Gemini resume bullet improvement was empty or had the wrong shape.'
}
$resumeContent.experience[0].bullets = $improved.bullets
$resume = Invoke-Api 'POST' '/api/resumes' $token @{
    title = 'HireCraft live integration sample'
    template = 'classic'
    content = $resumeContent
}
Write-Host '[PASS] Live Gemini resume summary and bullet improvement; saved resume to MySQL'

$tempDir = Join-Path $env:TEMP ('hirecraft-live-' + $suffix)
New-Item -ItemType Directory -Path $tempDir | Out-Null
try {
    $exportBody = @{ title = 'HireCraft live integration sample'; template = 'classic'; content = $resumeContent } |
        ConvertTo-Json -Depth 30 -Compress
    foreach ($format in @('pdf', 'docx')) {
        $path = Join-Path $tempDir "resume.$format"
        Invoke-WebRequest -Uri "$baseUrl/api/resumes/export?format=$format" -Method Post `
            -Headers @{ Authorization = "Bearer $token" } -ContentType 'application/json' `
            -Body $exportBody -OutFile $path -TimeoutSec 60 -UseBasicParsing
        $bytes = [IO.File]::ReadAllBytes($path)
        if ($format -eq 'pdf' -and [Text.Encoding]::ASCII.GetString($bytes, 0, 4) -ne '%PDF') {
            throw 'PDF download did not contain a PDF signature.'
        }
        if ($format -eq 'docx' -and ($bytes[0] -ne 0x50 -or $bytes[1] -ne 0x4B)) {
            throw 'DOCX download did not contain a ZIP/DOCX signature.'
        }
    }
    Write-Host '[PASS] PDFBox PDF and Apache POI DOCX downloads'

    $job = 'Build Java services with Spring Boot, SQL, REST APIs, unit tests, and CI/CD pipelines. Collaborate with product and engineering teams to design reliable backend features.'
    $pdfAnalysis = Invoke-DocumentAnalysis (Join-Path $tempDir 'resume.pdf') 'resume.pdf' 'application/pdf' $token $job
    $docxAnalysis = Invoke-DocumentAnalysis (Join-Path $tempDir 'resume.docx') 'resume.docx' 'application/vnd.openxmlformats-officedocument.wordprocessingml.document' $token $job
    foreach ($result in @($pdfAnalysis, $docxAnalysis)) {
        if ($null -eq $result.score -or $null -eq $result.scoreBreakdown -or $null -eq $result.matchedSkills) {
            throw 'Live Gemini ATS analysis returned incomplete results.'
        }
        Write-Host "[PASS] Live Gemini ATS analysis for $($result.fileName) (estimated fit $($result.score)/100)"
    }
} finally {
    if (Test-Path $tempDir) { Remove-Item -LiteralPath $tempDir -Recurse -Force }
}

$interviewHistory = Invoke-Api 'GET' '/api/interviews/history' $token
$resumeHistory = Invoke-Api 'GET' '/api/resumes' $token
$atsHistory = Invoke-Api 'GET' '/api/ats/history' $token
if ($interviewHistory.Count -lt 1 -or $resumeHistory.Count -lt 1 -or $atsHistory.Count -lt 2) {
    throw 'Expected live verification records were not persisted in MySQL.'
}
Write-Host '[PASS] MySQL persistence verified for interviews, resumes, and both ATS document formats'
Write-Host "Live test account: $email"
Write-Host 'The generated test account and its records remain in MySQL for inspection; the temporary document files were removed.'
Write-Host 'All live checks passed. These checks used MySQL and real Gemini API requests.'
