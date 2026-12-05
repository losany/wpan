$ErrorActionPreference = "Continue"
$base = "http://127.0.0.1:8080"
function Req($method, $url, $headers, $body, $ct) {
  try {
    $p = @{ Uri = $url; Method = $method; UseBasicParsing = $true; TimeoutSec = 15 }
    if ($headers) { $p.Headers = $headers }
    if ($body) { $p.Body = [System.Text.Encoding]::UTF8.GetBytes($body) }
    if ($ct) { $p.ContentType = $ct }
    $r = Invoke-WebRequest @p
    return @{ code = [int]$r.StatusCode; body = $r.Content }
  } catch {
    $resp = $_.Exception.Response
    if ($resp) { $sr = New-Object System.IO.StreamReader($resp.GetResponseStream()); $t = $sr.ReadToEnd(); if ($t.Length -gt 200) { $t = $t.Substring(0,200) }; return @{ code = [int]$resp.StatusCode; body = $t } }
    return @{ code = -1; body = $_.Exception.Message }
  }
}
function Show($n, $r) { $b = ($r.body -replace "\s+", " "); if ($b.Length -gt 150) { $b = $b.Substring(0,150) + "..." }; Write-Output ("{0,-46} {1,-4} {2}" -f $n, $r.code, $b) }

$suf = Get-Random -Maximum 99999
$u1 = "seca$suf"; $u2 = "secb$suf"
$p1 = "pass123456"

$r1 = Req "POST" "$base/api/auth/register" $null ('{"username":"' + $u1 + '","password":"' + $p1 + '"}') "application/json"
$r2 = Req "POST" "$base/api/auth/register" $null ('{"username":"' + $u2 + '","password":"' + $p1 + '"}') "application/json"
$tok1 = ($r1.body | ConvertFrom-Json).token
$tok2 = ($r2.body | ConvertFrom-Json).token
Write-Output ("[setup] registered " + $u1 + " / " + $u2 + "  tok1len=" + $tok1.Length)

$h1 = @{ Authorization = "Bearer $tok1" }
$h2 = @{ Authorization = "Bearer $tok2" }

Show "A1 u1 list own root"           (Req "GET" "$base/api/files?path=" $h1 $null $null)
Show "A2 u1 list asUser=u2 (IDOR)"   (Req "GET" ("$base/api/files?path=&asUser=" + $u2) $h1 $null $null)
Show "A3 u1 list path=../$u2"        (Req "GET" ("$base/api/files?path=..%2F" + $u2) $h1 $null $null)
Show "A4 u1 list path=../../users/$u2" (Req "GET" ("$base/api/files?path=..%2F..%2Fusers%2F" + $u2) $h1 $null $null)
Show "A5 u1 list path=../../.."     (Req "GET" "$base/api/files?path=..%2F..%2F.." $h1 $null $null)
Show "A6 u1 folder into u2 (write)" (Req "POST" "$base/api/files/folder" $h1 ('{"path":"../' + $u2 + '","name":"pwned"}') "application/json")
Show "A7 u1 admin settings"         (Req "GET" "$base/api/admin/settings" $h1 $null $null)
Show "A8 u1 create admin user"      (Req "POST" "$base/api/admin/users" $h1 '{"username":"eviladmin","password":"pass123456","role":"ADMIN"}' "application/json")
Show "A9 u1 api key list (own only)" (Req "GET" "$base/api/apikeys" $h1 $null $null)
Show "A10 u1 read u2 via asUser+path" (Req "GET" ("$base/api/files?path=..%2F" + $u2 + "&asUser=" + $u2) $h1 $null $null)

# 上传到别人目录（越权写）
$up = & curl.exe -s -H "Authorization: Bearer $tok1" -F "file=@console/public/favicon.png;type=image/png" ("$base/api/files/upload?path=..%2F" + $u2)
$upTxt = ($up -join " "); if ($upTxt.Length -gt 200) { $upTxt = $upTxt.Substring(0,200) }
Write-Output ("A11 u1 upload into u2 dir                  " + $upTxt)

Write-Output ("CLEANUP_USERS=" + $u1 + "," + $u2)
