#!/usr/bin/env pwsh
# Windows/PowerShell counterpart of build.sh: same steps, same output layout.
#   main -> build\classes   test -> build\test-classes, then headless SelfTest.
$ErrorActionPreference = 'Stop'
Set-Location -LiteralPath $PSScriptRoot

# ---- environment check -----------------------------------------------------
if (-not (Get-Command javac -ErrorAction SilentlyContinue) -or
    -not (Get-Command java  -ErrorAction SilentlyContinue)) {
    Write-Host 'error: JDK not found. Install JDK 17+ and put java/javac on PATH.' -ForegroundColor Red
    Write-Host '  winget install --id EclipseAdoptium.Temurin.17.JDK'
    Write-Host '  Ubuntu: sudo apt install openjdk-17-jdk'
    exit 1
}

$versionText = (& javac -version 2>&1) -join ' '
if ($versionText -notmatch 'javac\s+(\d+)') {
    Write-Host "error: could not parse javac version: $versionText" -ForegroundColor Red
    exit 1
}
if ([int]$Matches[1] -lt 17) {
    Write-Host "error: JDK 17+ required (found: $versionText)." -ForegroundColor Red
    exit 1
}
Write-Host "Using $versionText"

$srcMain = 'src\main\java'
$srcTest = 'tests'
$out     = 'build\classes'
$testOut = 'build\test-classes'

foreach ($dir in @($out, $testOut)) {
    if (Test-Path -LiteralPath $dir) { Remove-Item -Recurse -Force -LiteralPath $dir }
    New-Item -ItemType Directory -Force -Path $dir | Out-Null
}
New-Item -ItemType Directory -Force -Path 'build' | Out-Null

# ---- main ------------------------------------------------------------------
$mainSources = @(Get-ChildItem -LiteralPath $srcMain -Recurse -Filter *.java |
                 Sort-Object FullName | ForEach-Object { $_.FullName })
# --release 17 pins language/API level so JDK 17 on Ubuntu and JDK 21/25 on
# Windows produce bytecode with identical semantics.
& javac --release 17 -Xlint:all -Werror -d $out @mainSources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
Write-Host "Compiled main OK -> $out"

# ---- test ------------------------------------------------------------------
$testSources = @()
if (Test-Path -LiteralPath $srcTest) {
    $testSources = @(Get-ChildItem -LiteralPath $srcTest -Recurse -Filter *.java |
                     Sort-Object FullName | ForEach-Object { $_.FullName })
}
if ($testSources.Count -gt 0) {
    & javac --release 17 -Xlint:all -Werror -cp $out -d $testOut @testSources
    if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }
    Write-Host "Compiled test OK -> $testOut"
    # headless core verification
    & java -cp "$out;$testOut" com.threedjava.SelfTest
    exit $LASTEXITCODE
} else {
    Write-Host 'No tests found.'
}
