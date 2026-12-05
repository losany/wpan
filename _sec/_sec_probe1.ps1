$ErrorActionPreference = "Continue"
$base = "http://127.0.0.1:8080"
function Req($method, $url, $headers, $body, $ct) {
  try {
    $p = @{ Uri = $url; Method = $method; UseBasicParsing = $true; TimeoutSec = 10 }
    if ($headers) { $p.Headers = $headers }
    if ($body) { $p.Body = $body }
    if ($ct) { $p.ContentType = $ct }
    $r = Invoke-WebRequest @p
    return @{ code = [int]$r.StatusCode; body = $r.Content }
  } catch {
    $resp = $_.Exception.Response
    if ($resp) {
      $sr = New-Object System.IO.StreamReader($resp.GetResponseStream())
      $t = $sr.ReadToEnd(); if ($t.Length -gt 160) { $t = $t.Substring(0,160) }
      return @{ code = [int]$resp.StatusCode; body = $t }
    }
    return @{ code = -1; body = $_.Exception.Message }
  }
}
function Show($name, $r) {
  $b = $r.body -replace "\s+", " "
  if ($b.Length -gt 120) { $b = $b.Substring(0,120) + "..." }
  Write-Output ("{0,-42} {1,-4} {2}" -f $name, $r.code, $b)
}

Show "GET  /api/list (no auth)"        (Req "GET" "$base/api/list" $null $null $null)
Show "GET  /api/link?name=x (no auth)" (Req "GET" "$base/api/link?name=x&dir=" $null $null $null)
Show "GET  /api/health (no auth)"      (Req "GET" "$base/api/health" $null $null $null)
Show "GET  /api/open/me (no key)"      (Req "GET" "$base/api/open/me" $null $null $null)
Show "GET  /api/open/files (no key)"   (Req "GET" "$base/api/open/files" $null $null $null)
Show "GET  /api/files (no auth)"       (Req "GET" "$base/api/files" $null $null $null)
Show "GET  /api/admin/settings (no)"   (Req "GET" "$base/api/admin/settings" $null $null $null)
Show "GET  /api/admin/users (no)"      (Req "GET" "$base/api/admin/users" $null $null $null)
Show "GET  /api/apikeys (no auth)"     (Req "GET" "$base/api/apikeys" $null $null $null)
Show "GET  /api/auth/me (no auth)"     (Req "GET" "$base/api/auth/me" $null $null $null)
Show "POST /api/setup/init (repeat)"   (Req "POST" "$base/api/setup/init" $null '{"adminUsername":"x","adminPassword":"yyy123"}' "application/json")
Show "GET  /api/setup/status (no auth)" (Req "GET" "$base/api/setup/status" $null $null $null)
Show "GET  /view/nope.png?t= (no t)"   (Req "GET" "$base/view/nope.png" $null $null $null)
Show "GET  /view/nope.png?t=wpan"      (Req "GET" "$base/view/nope.png?t=wpan" $null $null $null)
Show "GET  /api/share/info?p=x"        (Req "GET" "$base/api/share/info?p=x" $null $null $null)
Show "GET  /api/announcements"         (Req "GET" "$base/api/announcements" $null $null $null)
Show "GET  /api/version"               (Req "GET" "$base/api/version" $null $null $null)
Show "GET  /api/avatar/1"              (Req "GET" "$base/api/avatar/1" $null $null $null)
Show "GET  /api/wps/status (no auth)"  (Req "GET" "$base/api/wps/status" $null $null $null)
Show "GET  /api/files/quota (no auth)" (Req "GET" "$base/api/files/quota" $null $null $null)
Show "POST /api/upload (no auth, curl)" @{ code = (& curl.exe -s -o NUL -w "%{http_code}" -F "file=@console/public/favicon.png;type=image/png" "$base/api/upload"); body = "(curl)" }
