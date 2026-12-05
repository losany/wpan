$ErrorActionPreference = "Continue"
$base = "http://127.0.0.1:8080"
$out = Join-Path (Get-Location) "_sec_regress.out.txt"
$lines = New-Object System.Collections.ArrayList
function Log($s) { [void]$lines.Add($s); Write-Host $s }
function R($m,$u,$h,$b,$ct) {
  try { $p=@{Uri=$u;Method=$m;UseBasicParsing=$true;TimeoutSec=15}; if($h){$p.Headers=$h}; if($b){$p.Body=[Text.Encoding]::UTF8.GetBytes($b)}; if($ct){$p.ContentType=$ct}
    $r=Invoke-WebRequest @p; return @{c=[int]$r.StatusCode;b=$r.Content;h=$r.Headers} }
  catch { $x=$_.Exception.Response; if($x){ $sr=New-Object IO.StreamReader($x.GetResponseStream()); $t=$sr.ReadToEnd(); if($t.Length -gt 120){$t=$t.Substring(0,120)}; return @{c=[int]$x.StatusCode;b=$t;h=$null} }; return @{c=-1;b=$_.Exception.Message;h=$null} }
}
function S($n,$r){ $b=($r.b -replace "\s+"," "); if($b.Length -gt 100){$b=$b.Substring(0,100)+"..."}; Log ("{0,-40} {1,-4} {2}" -f $n,$r.c,$b) }

Log "== anonymous =="
S "R1 GET  /api/list"       (R "GET"  "$base/api/list" $null $null $null)
S "R2 GET  /api/link"       (R "GET"  "$base/api/link?name=favicon.png" $null $null $null)
$up = & curl.exe -s -o NUL -w "%{http_code}" -F "file=@console/public/favicon.png;type=image/png" "$base/api/upload"
S "R3 POST /api/upload"     @{c=$up;b="(curl)"}
S "R11 GET /api/files"      (R "GET" "$base/api/files" $null $null $null)
S "R10 GET /api/open/me"    (R "GET" "$base/api/open/me" $null $null $null)
S "R9  GET /api/setup/status" (R "GET" "$base/api/setup/status" $null $null $null)
S "R12 GET /api/public/config" (R "GET" "$base/api/public/config" $null $null $null)

Log "== svg headers =="
$v = R "GET" "$base/view/_xss_probe.svg?t=wpan" $null $null $null
S "R4  /view/x.svg" $v
if ($v.h) {
  Log ("  CT  = " + $v.h["Content-Type"])
  Log ("  CD  = " + $v.h["Content-Disposition"])
  Log ("  XC  = " + $v.h["X-Content-Type-Options"])
  Log ("  CSP = " + $v.h["Content-Security-Policy"])
}

Log "== authed =="
$l = R "POST" "$base/api/auth/login" $null '{"username":"seca97998","password":"pass123456"}' "application/json"
$h1 = @{ Authorization = "Bearer " + ($l.b | ConvertFrom-Json).token }
S "R5 GET  /api/list (user)"        (R "GET" "$base/api/list" $h1 $null $null)
S "R6 GET  /api/files?path=../x"    (R "GET" "$base/api/files?path=..%2Fx" $h1 $null $null)
S "R7 GET  /api/admin/settings user"(R "GET" "$base/api/admin/settings" $h1 $null $null)
$la = R "POST" "$base/api/auth/login" $null '{"username":"admin","password":"admin123"}' "application/json"
$ha = @{ Authorization = "Bearer " + ($la.b | ConvertFrom-Json).token }
S "R8 GET  /api/admin/settings adm" (R "GET" "$base/api/admin/settings" $ha $null $null)

Log "== register throttle =="
$codes = @()
for ($i=0; $i -lt 12; $i++) { $codes += (R "POST" "$base/api/auth/register" $null '{"username":"seca97998","password":"pass123456"}' "application/json").c }
Log ("  codes = " + ($codes -join ","))

[IO.File]::WriteAllLines($out, $lines, (New-Object Text.UTF8Encoding($false)))
