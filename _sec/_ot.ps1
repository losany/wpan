$ErrorActionPreference = "Continue"
$base = "http://127.0.0.1:8080"
$o = New-Object System.Collections.ArrayList
function P($s) { [void]$o.Add($s) }
$adm = (Invoke-RestMethod -Uri "$base/api/auth/login" -Method Post -ContentType "application/json" -Body (@{username="admin";password="admin123"}|ConvertTo-Json -Compress)).token
$h = @{ Authorization = "Bearer $adm" }

& curl.exe -s -o NUL -F "file=@_t1.docx;filename=_t1.docx" -H "Authorization: Bearer $adm" "$base/api/files/upload?path="
[IO.File]::WriteAllText("$PWD\_t2.docx", "VERSION-2 saved from editor", (New-Object Text.UTF8Encoding($false)))
& curl.exe -s -o NUL -F "file=@_t2.docx;filename=_t2.docx" -H "Authorization: Bearer $adm" "$base/api/files/upload?path="

$e1 = Invoke-RestMethod -Uri "$base/api/office/edit?path=&name=_t1.docx" -Headers $h
P ("[1] edit           provider=" + $e1.provider + " ok=" + $e1.ok + " docType=" + $e1.docType)
P ("[2] docKey         " + $e1.docKey)
P ("[3] fileUrl        " + $e1.fileUrl.Substring(0, [Math]::Min(96, $e1.fileUrl.Length)) + "...")

$body1 = & curl.exe -s $e1.fileUrl
P ("[4] stream body    " + $body1)

$bad = $e1.fileUrl -replace "&s=[^&]+", "&s=deadbeef"
P ("[5] bad signature  " + (& curl.exe -s -o NUL -w "%{http_code}" $bad))
$exp = Invoke-RestMethod -Uri "$base/api/office/edit?path=&name=_t1.docx" -Headers $h
$expUrl = $exp.fileUrl -replace "&e=\d+", "&e=1"
P ("[6] expired link   " + (& curl.exe -s -o NUL -w "%{http_code}" $expUrl))
P ("[7] no auth edit   " + (& curl.exe -s -o NUL -w "%{http_code}" "$base/api/office/edit?name=_t1.docx"))
P ("[8] traversal      " + (& curl.exe -s -o NUL -w "%{http_code}" -H "Authorization: Bearer $adm" "$base/api/office/edit?path=..%2F..%2Fadmin&name=x.docx"))
P ("[9] bad ext        " + (& curl.exe -s -o NUL -w "%{http_code}" -H "Authorization: Bearer $adm" "$base/api/office/edit?name=x.exe"))

$e2 = Invoke-RestMethod -Uri "$base/api/office/edit?path=&name=_t2.docx" -Headers $h
$cb = @{ status = 2; url = $e2.fileUrl } | ConvertTo-Json -Compress
$cbFile = "$env:TEMP\cb.json"
[IO.File]::WriteAllText($cbFile, $cb, (New-Object Text.UTF8Encoding($false)))
$r = & curl.exe -s -X POST -H "Content-Type: application/json" --data-binary "@$cbFile" $e1.callbackUrl
P ("[10] callback resp " + $r)

$after = & curl.exe -s $e1.fileUrl
P ("[11] after save    " + $after)
$lst = Invoke-RestMethod -Uri "$base/api/files?path=" -Headers $h
P ("[12] files now     " + (($lst.items | ForEach-Object { $_.name + ":" + $_.size }) -join ", "))

& curl.exe -s -o NUL -X DELETE -H "Authorization: Bearer $adm" "$base/api/files?path=&name=_t1.docx"
& curl.exe -s -o NUL -X DELETE -H "Authorization: Bearer $adm" "$base/api/files?path=&name=_t2.docx"
P "[13] cleaned test docx"

[IO.File]::WriteAllLines("$PWD\_office_test.out.txt", $o, (New-Object Text.UTF8Encoding($false)))
