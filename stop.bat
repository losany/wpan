@echo off
setlocal
cd /d "%~dp0"

set PORT=8080
if not "%~1"=="" set PORT=%~1

echo ============================================
echo  Stopping java on port %PORT%
echo ============================================

powershell -NoProfile -ExecutionPolicy Bypass -Command ^
  "$c = Get-NetTCPConnection -LocalPort %PORT% -State Listen -ErrorAction SilentlyContinue;" ^
  "if (-not $c) { Write-Host '[i] port %PORT% is free'; exit 0 };" ^
  "foreach ($x in $c) {" ^
  "  $p = Get-Process -Id $x.OwningProcess -ErrorAction SilentlyContinue;" ^
  "  if (-not $p) { Write-Host ('[!] pid ' + $x.OwningProcess + ' not found'); continue };" ^
  "  Write-Host ('[*] port %PORT% held by pid ' + $p.Id + ' (' + $p.ProcessName + ')');" ^
  "  if ($p.ProcessName -eq 'java') {" ^
  "    Stop-Process -Id $p.Id -Force; Write-Host '    killed'" ^
  "  } else {" ^
  "    Write-Host '    NOT java, skipped'" ^
  "  }" ^
  "}"

timeout /t 2 /nobreak >nul
exit /b 0
