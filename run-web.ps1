$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot
mvn compile exec:java "-Dexec.args=--web"
exit $LASTEXITCODE

