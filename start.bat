@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

echo ============================================
echo   PanBed - self-hosted object storage
echo ============================================
echo.

if exist "application-local.yml" (
    echo [ok] application-local.yml found
) else (
    if exist "..\application-local.yml" (
        echo [ok] ..\application-local.yml found
    ) else (
        echo [warn] application-local.yml not found
        echo        copy application-local.example.yml and fill in your DB password / tokens
    )
)

if not exist "..\wps_profile.real.json" (
    if not exist "wps_profile.real.json" (
        echo [warn] wps_profile.real.json not found - copy wps_profile.example.json and fill in cookie / csrf
    )
)

if not exist "target\panbed.jar" (
    echo [build] packaging ...
    call mvn -B -q -DskipTests package
    if errorlevel 1 (
        echo [error] build failed
        pause
        exit /b 1
    )
)

echo [run] http://localhost:8080/
start "" javaw -jar "target\panbed.jar" --server.port=8080
timeout /t 8 /nobreak >nul
start "" http://localhost:8080/
endlocal