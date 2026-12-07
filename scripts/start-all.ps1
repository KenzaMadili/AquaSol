# Demarre tous les services AquaSol avec Docker, dans le bon ordre.
# Usage (depuis la racine du projet) : .\scripts\start-all.ps1
# Prerequis : Docker Desktop lance, et un fichier .env dans chaque service (copie de son .env.example).

$ErrorActionPreference = "Stop"                                  # arrete le script a la premiere erreur
$root = Split-Path -Parent $PSScriptRoot                         # dossier racine du projet (parent de scripts)

# Ordre : RabbitMQ (dans simulation-service) d'abord, puis les services dont dependent les autres, le gateway a la fin
$services = @(
    "simulation-service",    # RabbitMQ + simulateur (eau, solaire, sol, meteo simulee)
    "user-service",          # comptes et connexion (JWT)
    "farm-service",          # fermes, parcelles, cultures
    "water-service",         # cuve
    "solar-service",         # production solaire
    "weather-service",       # vraie meteo (cle WeatherAPI dans son .env)
    "notification-service",  # alertes
    "irrigation-service",    # recommandations, pompes, sol
    "dashboard-service",     # tableau de bord (BFF) et etat des services
    "api-gateway"            # point d'entree unique du frontend (port 8080)
)

docker info --format "{{.ServerVersion}}" *> $null               # verifie que Docker repond
if ($LASTEXITCODE -ne 0) { throw "Docker ne repond pas : lancez Docker Desktop puis relancez ce script." }

foreach ($service in $services) {
    $dir = Join-Path $root $service                              # dossier du service
    if (-not (Test-Path (Join-Path $dir ".env"))) {              # sans .env, le service ne peut pas demarrer
        Write-Warning "$service : pas de fichier .env (copiez .env.example vers .env et remplissez-le). Service ignore."
        continue
    }
    Write-Host "==> $service" -ForegroundColor Cyan               # affiche le service en cours
    Push-Location $dir                                           # entre dans le dossier du service
    try {
        docker compose up -d --build                             # construit l'image et demarre les conteneurs en arriere-plan
        if ($LASTEXITCODE -ne 0) { throw "Echec du demarrage de $service" }
    } finally {
        Pop-Location                                             # revient au dossier precedent, meme en cas d'erreur
    }
}

Write-Host ""
Write-Host "Tous les services sont lances. Frontend : cd frontend ; npm run dev  (http://localhost:5173)" -ForegroundColor Green
Write-Host "Verifier l'etat : docker ps --format 'table {{.Names}}\t{{.Status}}'"
