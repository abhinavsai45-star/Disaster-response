$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
mvn compile exec:java
exit $LASTEXITCODE

