#!/usr/bin/env bash
# Redéploie AquaSol sur cette machine : dernière version de la branche, reconstruction, vérification.
# Usage : ./scripts/deploy.sh            (branche develop)
#         ./scripts/deploy.sh main       (autre branche)
set -euo pipefail

main() {
  local branch="${1:-develop}"
  cd "$(dirname "$0")/.."

  # 1. Pré-requis : secrets présents, aucune modification locale qui serait écrasée
  [ -f .env ] || { echo "ERREUR : fichier .env absent (copier .env.example et le remplir)"; exit 1; }
  if [ -n "$(git status --porcelain --untracked-files=no)" ]; then
    echo "ERREUR : modifications locales non commitées, redéploiement annulé"; git status --short; exit 1
  fi

  # 2. Dernière version de la branche (avance rapide uniquement : jamais de fusion surprise)
  git fetch origin "$branch"
  git switch "$branch"
  git pull --ff-only origin "$branch"

  # 3. Reconstruit ce qui a changé et relance les conteneurs
  docker compose up -d --build --remove-orphans

  # 4. Vérification de bout en bout : site (nginx) + API (gateway et user-service)
  echo "Attente du démarrage des services (3 min maximum)..."
  for _ in $(seq 1 36); do
    site=$(curl -s -o /dev/null -w "%{http_code}" http://localhost:8000/ || true)
    api=$(curl -s -o /dev/null -w "%{http_code}" -X POST http://localhost:8000/api/auth/login \
          -H "Content-Type: application/json" -d '{"email":"healthcheck@aquasol.local","password":"x"}' || true)
    if [ "$site" = "200" ] && [ "$api" = "401" ]; then
      echo "OK : AquaSol déployé (version $(git rev-parse --short HEAD), branche $branch)"
      docker compose ps --format "table {{.Service}}\t{{.Status}}"
      exit 0
    fi
    sleep 5
  done
  echo "ERREUR : le site ou l'API ne répond pas après 3 minutes (site=$site, api=$api)"
  docker compose ps --format "table {{.Service}}\t{{.Status}}"
  exit 1
}

# Tout le script est lu avant de s'exécuter : le "git pull" peut le mettre à jour sans danger.
main "$@"
