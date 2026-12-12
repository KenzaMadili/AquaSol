#!/usr/bin/env bash
# Tests de fumée : le site, l'API et (option) le monitoring répondent-ils comme prévu ?
# Usage : ./scripts/smoke-test.sh [URL_DU_SITE] [--monitoring]
#   ADMIN_PASSWORD=... ./scripts/smoke-test.sh http://localhost --monitoring
set -u
BASE="http://localhost"
MON=0
for a in "$@"; do
  case "$a" in
    --monitoring) MON=1 ;;
    *) BASE="$a" ;;
  esac
done
fail=0

code() { curl -s -o /dev/null -w "%{http_code}" --max-time 10 "$@" || true; }
ok()   { echo "OK   $1"; }
ko()   { echo "FAIL $1 ($2)"; fail=1; }
expect() {        # expect "nom" "code1 code2" "code obtenu"
  for want in $2; do [ "$3" = "$want" ] && { ok "$1"; return; }; done
  ko "$1" "attendu $2, obtenu $3"
}

echo "== Site : $BASE"
expect "le site répond"                         "200"     "$(code "$BASE/")"
expect "mauvais mot de passe refusé"            "401"     "$(code -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' -d '{"email":"x@x.x","password":"x"}')"
expect "l'API sans jeton est protégée"          "401 403" "$(code "$BASE/api/farms")"

if [ -n "${ADMIN_PASSWORD:-}" ]; then
  TOKEN=$(curl -s --max-time 10 -X POST "$BASE/api/auth/login" -H 'Content-Type: application/json' \
          -d "{\"email\":\"${ADMIN_EMAIL:-admin@aquasol.com}\",\"password\":\"$ADMIN_PASSWORD\"}" | sed -n 's/.*"token":"\([^"]*\)".*/\1/p')
  if [ -n "$TOKEN" ]; then
    ok "connexion administrateur"
    expect "profil de l'administrateur"         "200"     "$(code -H "Authorization: Bearer $TOKEN" "$BASE/api/users/me")"
  else
    ko "connexion administrateur" "pas de jeton reçu"
  fi
else
  echo "SKIP connexion administrateur (définir ADMIN_PASSWORD pour la tester)"
fi

if [ "$MON" = 1 ]; then
  echo "== Monitoring (sur cette machine)"
  expect "Prometheus prêt"     "200" "$(code http://127.0.0.1:9090/-/ready)"
  expect "Loki prêt"           "200" "$(code http://127.0.0.1:3100/ready)"
  expect "Alertmanager prêt"   "200" "$(code http://127.0.0.1:9093/-/ready)"
  expect "Grafana en bonne santé" "200" "$(code http://127.0.0.1:3000/api/health)"
  down=$(curl -s --max-time 10 'http://127.0.0.1:9090/api/v1/query?query=count(up==0)' | sed -n 's/.*"value":\[[^,]*,"\([0-9]*\)".*/\1/p')
  if [ -z "$down" ]; then ok "toutes les cibles Prometheus sont UP"; else ko "cibles Prometheus en panne" "$down"; fi
fi

echo
if [ "$fail" = 0 ]; then echo "TOUT EST VERT"; else echo "AU MOINS UN TEST EST ROUGE"; fi
exit $fail
