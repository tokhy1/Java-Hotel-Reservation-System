$ErrorActionPreference = "Continue"

$failed = $false

function Write-Check($name, $ok, $detail) {
    if ($ok) {
        Write-Host "[OK]   $name - $detail" -ForegroundColor Green
    } else {
        Write-Host "[FAIL] $name - $detail" -ForegroundColor Red
        $script:failed = $true
    }
}

if (-not $env:JAVA_HOME) {
    $userJavaHome = [Environment]::GetEnvironmentVariable("JAVA_HOME", "User")
    if ($userJavaHome) {
        $env:JAVA_HOME = $userJavaHome
    }
}

$javaHome = $env:JAVA_HOME
$javaExe = if ($javaHome) { Join-Path $javaHome "bin\java.exe" } else { $null }
$javacExe = if ($javaHome) { Join-Path $javaHome "bin\javac.exe" } else { $null }
$javaExists = $javaExe -and (Test-Path $javaExe)
$javacExists = $javacExe -and (Test-Path $javacExe)

$javaVersionOk = $false
$javaDetail = "JAVA_HOME is not set to a JDK 17 installation."
if ($javaExists) {
    $versionOutput = (& $javaExe -version 2>&1 | Out-String)
    $javaDetail = ($versionOutput -split "`r?`n" | Where-Object { $_ -match '\S' } | Select-Object -First 1).Trim()
    $javaVersionOk = $versionOutput -match 'version "17(\.|")'
    if (-not $javacExists) {
        $javaDetail = "$javaDetail (javac is missing; JAVA_HOME must point to a JDK, not a JRE)"
    }
}
Write-Check "JDK 17" ($javaExists -and $javacExists -and $javaVersionOk) $javaDetail

$mvnw = Join-Path $PSScriptRoot "..\mvnw.cmd"
$mvnOk = Test-Path $mvnw
$mvnDetail = if ($mvnOk) { "Maven Wrapper found at mvnw.cmd." } else { "mvnw.cmd is missing." }
Write-Check "Maven Wrapper" $mvnOk $mvnDetail

$gitOk = $null -ne (Get-Command git -ErrorAction SilentlyContinue)
$gitDetail = if ($gitOk) { (git --version) } else { "Git is not installed or not on PATH." }
Write-Check "Git" $gitOk $gitDetail

$schema = Join-Path $PSScriptRoot "..\sql\schema.sql"
$schemaOk = Test-Path $schema
Write-Check "Shared schema" $schemaOk $(if ($schemaOk) { "sql/schema.sql found." } else { "sql/schema.sql is missing." })

if ($failed) {
    Write-Host ""
    Write-Host "Environment is not ready. See README.md for installation instructions." -ForegroundColor Yellow
    exit 1
}

Write-Host ""
Write-Host "Environment looks ready. Run .\mvnw.cmd test to verify the build." -ForegroundColor Green
