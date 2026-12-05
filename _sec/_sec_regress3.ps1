$base = "http://127.0.0.1:8080"
$o = New-Object System.Collections.ArrayList
function P($s) { [void]$o.Add($s) }
function C($args2) { $code = (& curl.exe -s -o NUL -w "%{http_code}" @args2); return $code }

P "== ANONYMOUS =="
P ("R1  GET  /api/list              " + (C @("$base/api/list")))
P ("R2  GET  /api/link              " + (C @("$base/api/link?name=favicon.png")))
P ("R3  POST /api/upload            " + (C @("-F","file=@console/public/favicon.png;type=image/png","$base/api/upload")))
P ("R11 GET  /api/files             " + (C @("$base/api/files")))
P ("R10 GET  /api/open/me           " + (C @("$base/api/open/me")))
P ("R12 GET  /api/public/config     " + (C @("$base/api/public/config")))
$st = & curl.exe -s "$base/api/setup/status"
P ("R9  GET  /api/setup/status      " + $st)

P "== SVG HEADERS =="
$hdr = & curl.exe -s -D - -o NUL "$base/view/_xss_probe.svg?t=wpan"
foreach ($line in $hdr) { $l = $line.Trim(); if ($l -match "^(HTTP/|Content-Type|Content-Disposition|X-Content-Type-Options|Content-Security-Policy|X-Cache)") { P ("    " + $l) } }

$login = & curl.exe -s -X POST -H "Content-Type: application/json" -d '{\"username\":\"seca97998\",\"password\":\"pass123456\"}' "$base/api/auth/login"
$tok = ($login | ConvertFrom-Json).token
$adm = & curl.exe -s -X POST -H "Content-Type: application/json" -d '{\"username\":\"admin\",\"password\":\"admin123\"}' "$base/api/auth/login"
$atok = ($adm | ConvertFrom-Json).token

P "== AUTHED =="
P ("R5  GET  /api/list (user)       " + (C @("-H","Authorization: Bearer $tok","$base/api/list")))
P ("R6  GET  /api/files?path=../x   " + (C @("-H","Authorization: Bearer $tok","$base/api/files?path=..%2Fx")))
$r6b = & curl.exe -s -H "Authorization: Bearer $tok" "$base/api/files?path=..%2Fx"
P ("      body: " + $r6b)
P ("R7  GET  /api/admin/settings u  " + (C @("-H","Authorization: Bearer $tok","$base/api/admin/settings")))
P ("R8  GET  /api/admin/settings a  " + (C @("-H","Authorization: Bearer $atok","$base/api/admin/settings")))

P "== REGISTER THROTTLE =="
$codes = @()
for ($i = 0; $i -lt 12; $i++) { $codes += (C @("-X","POST","-H","Content-Type: application/json","-d",'{\"username\":\"seca97998\",\"password\":\"pass123456\"}',"$base/api/auth/register")) }
P ("    12x codes = " + ($codes -join ","))

[IO.File]::WriteAllLines((Join-Path (Get-Location) "_sec_regress.out.txt"), $o, (New-Object Text.UTF8Encoding($false)))
