# Arrete tous les services AquaSol (les donnees des bases sont conservees).
# Usage : .\scripts\stop-all.ps1
# Pour repartir de bases vides (donnees de test seulement) : .\scripts\stop-all.ps1 -ResetData

param([switch]$ResetData)                                        # option -ResetData : supprime aussi les volumes des bases

$root = Split-Path -Parent $PSScriptRoot                         # dossier racine du projet
$services = @("api-gateway", "dashboard-service", "irrigation-service", "notification-service", "weather-service",
              "solar-service", "water-service", "farm-service", "user-service", "simulation-service")   # ordre inverse du demarrage

foreach ($service in $services) {
    $dir = Join-Path $root $service                              # dossier du service
    if (-not (Test-Path (Join-Path $dir "docker-compose.yml"))) { continue }   # ignore un dossier sans compose
    Write-Host "==> $service" -ForegroundColor Cyan
    Push-Location $dir
    try {
        if ($ResetData) { docker compose down -v }               # arrete et supprime les volumes (bases remises a zero)
        else { docker compose down }                             # arrete et supprime seulement les conteneurs
    } finally {
        Pop-Location
    }
}
