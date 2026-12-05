@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

echo ============================================
echo   Hutch - start
echo ============================================

python -c "import sys; sys.exit(0)" >nul 2>&1
if exist "application-local.yml" (
    echo [ok] application-local.yml found
) else (
    echo [warn] application-local.yml not found - copy application-local.example.yml and fill in your secrets
)

if not exist "target\hutch.jar" (
    echo [build] packaging ...
    call mvn -B -q -DskipTests package
)

echo [run] http://localhost:8080/
start "" javaw -jar "target\hutch.jar" --server.port=8080
timeout /t 6 /nobreak >nul
start "" http://localhost:8080/
endlocal
