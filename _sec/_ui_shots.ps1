$ErrorActionPreference = "Stop"
$base = "http://127.0.0.1:8080"
$edge = "C:\Program Files (x86)\Microsoft\Edge\Application\msedge.exe"
if (!(Test-Path $edge)) { $edge = "C:\Program Files\Microsoft\Edge\Application\msedge.exe" }
$login = Invoke-RestMethod -Uri "$base/api/auth/login" -Method Post -ContentType "application/json" -Body '{"username":"admin","password":"admin123"}'
$h = @{ Authorization = ("Bearer " + $login.token) }

$us = Invoke-RestMethod -Uri "$base/api/admin/users?q=regchk&page=0&size=20" -Headers $h
foreach ($u in $us.items) {
  Invoke-RestMethod -Uri ("$base/api/admin/users/" + $u.id) -Method Delete -Headers $h | Out-Null
  Write-Output ("[clean] deleted " + $u.username + " id=" + $u.id)
}

function Shot($name) {
  $out = Join-Path (Get-Location) $name
  if (Test-Path $out) { Remove-Item $out -Force }
  if (!(Test-Path "$env:TEMP\edge_shot_wpan")) { New-Item -ItemType Directory -Path "$env:TEMP\edge_shot_wpan" | Out-Null }
  & $edge --headless=new --disable-gpu --no-sandbox --hide-scrollbars --window-size=1280,900 --virtual-time-budget=5000 --user-data-dir="$env:TEMP\edge_shot_wpan" --screenshot="$out" "http://127.0.0.1:8080/#/login" | Out-Null
  Start-Sleep -Seconds 1
  if (Test-Path $out) { Write-Output ("[shot] " + $name + " " + (Get-Item $out).Length + " bytes") } else { Write-Output ("[shot] FAIL " + $name) }
}

Shot "_ui_register_on.png"
Invoke-RestMethod -Uri "$base/api/admin/settings" -Method Put -Headers $h -ContentType "application/json" -Body '{"allow_register":"false"}' | Out-Null
Shot "_ui_register_off.png"
Invoke-RestMethod -Uri "$base/api/admin/settings" -Method Put -Headers $h -ContentType "application/json" -Body '{"allow_register":"true"}' | Out-Null
Write-Output "[restore] allow_register=true"
