$ErrorActionPreference = "Stop"
$base = "http://127.0.0.1:8080"
function PostJson($url, $obj, $headers) {
  Invoke-RestMethod -Uri $url -Method Post -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes(($obj | ConvertTo-Json -Compress))) -Headers $headers
}
$login = PostJson "$base/api/auth/login" @{ username = "admin"; password = "admin123" }
$h = @{ Authorization = ("Bearer " + $login.token) }
Write-Output ("[1] LOGIN_OK user=" + $login.user.username + " role=" + $login.user.role)

Invoke-RestMethod -Uri "$base/api/admin/settings" -Method Put -Headers $h -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes('{"allow_register":"false"}')) | Out-Null
$cfg = Invoke-RestMethod -Uri "$base/api/public/config"
Write-Output ("[2] SWITCH_OFF public.allow_register=" + $cfg.allow_register)

$tmp = "regchk" + (Get-Random -Maximum 99999)
try {
  PostJson "$base/api/auth/register" @{ username = $tmp; password = "test123456" } $null | Out-Null
  Write-Output "[3] REGISTER_UNEXPECTED_OK (BAD)"
} catch {
  $resp = $_.Exception.Response
  $code = [int]$resp.StatusCode
  $sr = New-Object System.IO.StreamReader($resp.GetResponseStream())
  $body = $sr.ReadToEnd()
  Write-Output ("[3] REGISTER_BLOCKED status=" + $code + " body=" + $body)
}

Invoke-RestMethod -Uri "$base/api/admin/settings" -Method Put -Headers $h -ContentType "application/json; charset=utf-8" -Body ([System.Text.Encoding]::UTF8.GetBytes('{"allow_register":"true"}')) | Out-Null
$cfg2 = Invoke-RestMethod -Uri "$base/api/public/config"
Write-Output ("[4] SWITCH_ON public.allow_register=" + $cfg2.allow_register)

$r = PostJson "$base/api/auth/register" @{ username = $tmp; password = "test123456" } $null
Write-Output ("[5] REGISTER_OK user=" + $r.user.username + " role=" + $r.user.role)

$us = Invoke-RestMethod -Uri ("$base/api/admin/users?q=" + $tmp + "&page=0&size=20") -Headers $h
$row = @($us.rows) | Where-Object { $_.username -eq $tmp } | Select-Object -First 1
if ($row) {
  Invoke-RestMethod -Uri ("$base/api/admin/users/" + $row.id) -Method Delete -Headers $h | Out-Null
  Write-Output ("[6] CLEANED test user id=" + $row.id)
} else {
  Write-Output ("[6] CLEANUP_SKIP rows=" + ($us | ConvertTo-Json -Compress))
}
