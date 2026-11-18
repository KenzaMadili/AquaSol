#!/usr/bin/env bash
# AQUA-50 - validation du controle d'acces (matrice de permissions du cahier des charges)
USERS=http://localhost:8081
FARMS=http://localhost:8082
SIM=http://localhost:8087
R=$RANDOM
ok=0; ko=0

code()  { curl -s -o /dev/null -w '%{http_code}' "$@"; }
first_id() { grep -o '"id":[0-9]*' | head -1 | cut -d: -f2; }
login() { curl -s -X POST "$USERS/api/auth/login" -H 'Content-Type: application/json' \
          -d "{\"email\":\"$1\",\"password\":\"$2\"}" | sed -E 's/.*"token":"([^"]+)".*/\1/'; }
check() { # description / attendu (regex) / obtenu
  if [[ "$3" =~ ^($2)$ ]]; then echo "PASS  $1 (attendu $2, obtenu $3)"; ((ok++))
  else echo "FAIL  $1 (attendu $2, obtenu $3)"; ((ko++)); fi
}

# --- Preparation : 1 admin, 2 agriculteurs, 1 ferme appartenant a A
ADMIN=$(login admin@aquasol.com 'Admin123!')
mk() { curl -s -X POST "$USERS/api/users" -H "Authorization: Bearer $ADMIN" \
       -H 'Content-Type: application/json' \
       -d "{\"email\":\"$1\",\"password\":\"Farmer123!\",\"firstName\":\"T\",\"lastName\":\"T\",\"role\":\"AGRICULTEUR\"}"; }
UA=$(mk "a$R@test.com" | first_id)
mk "b$R@test.com" > /dev/null
TA=$(login "a$R@test.com" 'Farmer123!')
TB=$(login "b$R@test.com" 'Farmer123!')
FID=$(curl -s -X POST "$FARMS/api/farms" -H "Authorization: Bearer $TA" \
      -H 'Content-Type: application/json' \
      -d '{"name":"Ferme test","location":"Marrakech","areaHectares":10}' | first_id)
JSON='Content-Type: application/json'

echo "== Sans token / token invalide"
check "GET /api/users/me sans token"        401 "$(code $USERS/api/users/me)"
check "GET /api/farms sans token"           401 "$(code $FARMS/api/farms)"
check "GET /api/farms token invalide"       401 "$(code -H 'Authorization: Bearer abc.def.ghi' $FARMS/api/farms)"

echo "== Agriculteur"
check "Agriculteur : GET /api/farms"               200 "$(code -H "Authorization: Bearer $TA" $FARMS/api/farms)"
check "Agriculteur : GET /api/users/me"            200 "$(code -H "Authorization: Bearer $TA" $USERS/api/users/me)"
check "Agriculteur : GET /api/users/$UA (admin)"   403 "$(code -H "Authorization: Bearer $TA" $USERS/api/users/$UA)"
check "Agriculteur : PUT role (escalade)"          403 "$(code -X PUT -H "Authorization: Bearer $TA" -H "$JSON" -d '{"role":"ADMIN"}' $USERS/api/users/$UA/role)"
check "Agriculteur : PATCH status"                 403 "$(code -X PATCH -H "Authorization: Bearer $TA" -H "$JSON" -d '{"active":false}' $USERS/api/users/$UA/status)"

echo "== Administrateur"
check "Admin : GET /api/users/$UA"                 200 "$(code -H "Authorization: Bearer $ADMIN" $USERS/api/users/$UA)"
check "Admin : GET /api/farms (non autorise)"      403 "$(code -H "Authorization: Bearer $ADMIN" $FARMS/api/farms)"

echo "== Isolation entre agriculteurs"
check "B : GET la ferme de A"     "403|404" "$(code -H "Authorization: Bearer $TB" $FARMS/api/farms/$FID)"
check "B : DELETE la ferme de A"  "403|404" "$(code -X DELETE -H "Authorization: Bearer $TB" $FARMS/api/farms/$FID)"

echo "== Simulation"
check "Simulation sans token"  401 "$(code $SIM/api/simulation/water/current)"

echo; echo "Resultat : $ok PASS, $ko FAIL"; exit $ko