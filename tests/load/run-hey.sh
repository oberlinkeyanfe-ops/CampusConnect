#!/usr/bin/env bash
# Rafale de requetes concurrentes avec hey : ./run-hey.sh [requetes] [concurrence]
set -euo pipefail
N=${1:-10000}
C=${2:-500}
SERVICE=${SERVICE:-http://localhost:8082}
OUT="$(cd "$(dirname "$0")" && pwd)/reports"
mkdir -p "$OUT"
TOKEN=$(curl -s -X POST "$SERVICE/api/demo/token" -H 'Content-Type: application/json' \
  -d '{"userId":"00000000-0000-4000-8000-000000000002"}' | sed -E 's/.*"accessToken":"([^"]+)".*/\1/')
echo "== Liste des etudiants";   hey -n "$N" -c "$C" -H "Authorization: Bearer $TOKEN" "$SERVICE/api/students?size=15" | tee "$OUT/hey-liste.txt"
echo "== Recherche par matricule"; hey -n "$N" -c "$C" -H "Authorization: Bearer $TOKEN" "$SERVICE/api/students/matricule/26CC00004" | tee "$OUT/hey-matricule.txt"
echo "== Referentiel CMM";       hey -n "$N" -c "$C" "$SERVICE/api/students/cmm/model" | tee "$OUT/hey-cmm.txt"
