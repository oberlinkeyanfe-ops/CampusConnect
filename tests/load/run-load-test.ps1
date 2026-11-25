# Test de charge JMeter (500 utilisateurs simultanes par defaut : 450 etudiants + 50 membres du personnel)
param([int]$Students = 450, [int]$Staff = 50, [int]$RampUp = 20, [string]$TargetHost = "localhost", [int]$Port = 8082)
$out = Join-Path $PSScriptRoot ("reports\run-" + (Get-Date -Format "yyyyMMdd-HHmmss"))
New-Item -ItemType Directory -Force -Path $out | Out-Null
jmeter -n -t (Join-Path $PSScriptRoot "student-service-load-test.jmx") `
  "-Jstudents=$Students" "-Jstaff=$Staff" "-Jrampup=$RampUp" "-Jhost=$TargetHost" "-Jport=$Port" `
  -l (Join-Path $out "results.jtl") -e -o (Join-Path $out "html")
Write-Host "Rapport : $out\html\index.html"
