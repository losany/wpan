@echo off
setlocal enabledelayedexpansion
cd /d "%~dp0"

set PORT=8080
if not "%~1"=="" set PORT=%~1

echo ============================================
echo  WPS ?????  port=%PORT%
echo ============================================

rem ---- ?????? ----
set OCCUPIED=0
for /f "tokens=5" %%p in ('netstat -ano ^| findstr ":%PORT% " ^| findstr LISTENING') do (
    set OCCUPIED=1
    set OLD_PID=%%p
)

if "!OCCUPIED!"=="1" (
    echo [!] ?? %PORT% ? pid=!OLD_PID! ??
    for /f "tokens=1 delims=," %%n in ('tasklist /FI "PID eq !OLD_PID!" /FO CSV /NH') do set PNAME=%%~n
    echo     ???: !PNAME!
    echo     auto stopping old instance...
    call stop.bat %PORT% >nul 2>&1
    timeout /t 2 /nobreak >nul
)

rem ---- ?? jar ----
if not exist "target\wps-imgbed.jar" (
    echo [!] ??? target\wps-imgbed.jar????...
    call mvn -B clean package -DskipTests
    if errorlevel 1 (
        echo [X] ????
        exit /b 1
    )
)

rem ---- ?? MySQL / Redis ----
echo.
echo ????:
powershell -NoProfile -Command "if (Test-NetConnection -ComputerName localhost -Port 3306 -InformationLevel Quiet -WarningAction SilentlyContinue) { Write-Host '  MySQL 3306  OK' -ForegroundColor Green } else { Write-Host '  MySQL 3306  ???' -ForegroundColor Red }"
powershell -NoProfile -Command "if (Test-NetConnection -ComputerName localhost -Port 6379 -InformationLevel Quiet -WarningAction SilentlyContinue) { Write-Host '  Redis 6379  OK' -ForegroundColor Green } else { Write-Host '  Redis 6379  ???' -ForegroundColor Yellow }"

echo.
echo ???...  http://localhost:%PORT%
echo ????     http://localhost:%PORT%/druid/   (admin/admin)
echo ? Ctrl+C ??
echo.

java -Xms512m -Xmx2g -XX:+UseG1GC -XX:MaxGCPauseMillis=200 -XX:+HeapDumpOnOutOfMemoryError -jar target\wps-imgbed.jar --server.port=%PORT%

endlocal