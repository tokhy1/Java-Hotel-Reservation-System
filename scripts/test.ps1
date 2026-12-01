$ErrorActionPreference = "Stop"

if (-not $env:JAVA_HOME) {
    throw "JAVA_HOME is not set. Install JDK 17 and set JAVA_HOME first."
}

Push-Location (Join-Path $PSScriptRoot "..")
try {
    & .\mvnw.cmd clean test
    exit $LASTEXITCODE
} finally {
    Pop-Location
}
