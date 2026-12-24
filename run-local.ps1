param(
    [switch]$Desktop,
    [int]$Port = 8082
)
$ErrorActionPreference = "Stop"
$workspace = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$tools = Join-Path $workspace "work\tools"
$jdk = Join-Path $tools "jdk\jdk-21.0.8+9"
$h2 = Join-Path $tools "h2.jar"
$mysql = Join-Path $tools "mysql.jar"
if (!(Test-Path "$jdk\bin\javac.exe") -or !(Test-Path $h2) -or !(Test-Path $mysql)) {
    throw "Local Java tools are missing. See README.md for Maven setup."
}
Push-Location $PSScriptRoot
try {
    New-Item -ItemType Directory -Force "target\classes" | Out-Null
    $sources = (Get-ChildItem "src\main\java" -Recurse -Filter *.java).FullName
    & "$jdk\bin\javac.exe" --release 17 -encoding UTF-8 -d "target\classes" $sources
    if ($LASTEXITCODE -ne 0) { throw "Java compilation failed." }
    Copy-Item "src\main\resources\*" "target\classes" -Force
    $cp = "target\classes;$h2;$mysql"
    if ($Desktop) {
        & "$jdk\bin\java.exe" -cp $cp org.disaster.Main
    } else {
        $env:DISASTER_PORT = "$Port"
        Write-Host "Open http://127.0.0.1:$Port/"
        & "$jdk\bin\java.exe" -cp $cp org.disaster.Main --web
    }
} finally {
    Pop-Location
}
