#!/usr/bin/env pwsh
# Windows/PowerShell counterpart of run.sh: build if needed, then launch the Swing UI.
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

$classes = 'build\classes'
$mainClass = Join-Path $classes 'com\threedjava\app\Main.class'

if (-not (Test-Path -LiteralPath $mainClass)) {
    & (Join-Path $PSScriptRoot 'build.ps1')
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
}

& java -cp $classes com.threedjava.app.Main @args
exit $LASTEXITCODE
