# Rafale de requetes concurrentes avec hey (go install github.com/rakyll/hey@latest)
#   .\run-hey.ps1                  -> 10 000 requetes, 500 connexions simultanees
param([int]$Requests = 10000, [int]$Concurrency = 500, [string]$Service = "http://localhost:8082")
$token = (Invoke-RestMethod -Method Post -Uri "$Service/api/demo/token" -ContentType "application/json" `
  -Body '{"userId":"00000000-0000-4000-8000-000000000002"}').accessToken
$out = Join-Path $PSScriptRoot "reports"
New-Item -ItemType Directory -Force -Path $out | Out-Null
Write-Host "== Liste des etudiants"
hey -n $Requests -c $Concurrency -H "Authorization: Bearer $token" "$Service/api/students?size=15" | Tee-Object (Join-Path $out "hey-liste.txt")
Write-Host "== Recherche par matricule"
hey -n $Requests -c $Concurrency -H "Authorization: Bearer $token" "$Service/api/students/matricule/26CC00004" | Tee-Object (Join-Path $out "hey-matricule.txt")
Write-Host "== Referentiel CMM (public)"
hey -n $Requests -c $Concurrency "$Service/api/students/cmm/model" | Tee-Object (Join-Path $out "hey-cmm.txt")
