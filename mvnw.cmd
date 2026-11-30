@REM Licensed to the Apache Software Foundation (ASF) under one
@REM FitMirror AR Maven Wrapper Script (Windows, space-safe paths)
@echo off
setlocal EnableDelayedExpansion

set "WRAPPER_DIR=%~dp0.mvn\wrapper"
set "PROPS_FILE=%WRAPPER_DIR%\maven-wrapper.properties"
set "MAVEN_URL=https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/3.9.9/apache-maven-3.9.9-bin.zip"

if exist "%PROPS_FILE%" (
    for /f "usebackq tokens=1,* delims==" %%A in ("%PROPS_FILE%") do (
        if "%%A"=="distributionUrl" set "MAVEN_URL=%%B"
    )
)

where mvn >nul 2>nul
if %ERRORLEVEL%==0 (
    mvn %*
    exit /b %ERRORLEVEL%
)

set "MVN_BASE=%USERPROFILE%\.m2\wrapper\dists\apache-maven-3.9.9"
set "MVN_BIN=%MVN_BASE%\apache-maven-3.9.9\bin\mvn.cmd"

if not exist "%MVN_BIN%" (
    echo Downloading Apache Maven 3.9.9 for FitMirror AR...
    powershell -NoProfile -ExecutionPolicy Bypass -Command ^
        "$ErrorActionPreference='Stop';" ^
        "$base = Join-Path $env:USERPROFILE '.m2\wrapper\dists\apache-maven-3.9.9';" ^
        "New-Item -ItemType Directory -Force -Path $base | Out-Null;" ^
        "$zip = Join-Path $base 'apache-maven-3.9.9-bin.zip';" ^
        "Invoke-WebRequest -Uri '%MAVEN_URL%' -OutFile $zip -UseBasicParsing;" ^
        "Expand-Archive -Path $zip -DestinationPath $base -Force;" ^
        "Remove-Item $zip -Force"
    if not exist "%MVN_BIN%" (
        echo Failed to download Maven. Ensure internet access or install Maven on PATH.
        exit /b 1
    )
)

call "%MVN_BIN%" %*
exit /b %ERRORLEVEL%
