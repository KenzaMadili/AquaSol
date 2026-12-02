# Scripts de démarrage local

Tous les scripts se lancent depuis la racine du projet, dans PowerShell.

| Script | Rôle |
|--------|------|
| `create-env.ps1` | Crée les `.env` manquants, génère les secrets communs et demande la clé WeatherAPI sans l’afficher. |
| `.\scripts\start-all.ps1` | Construit et démarre les 10 services avec Docker, dans le bon ordre (RabbitMQ d'abord, gateway à la fin). Un service sans `.env` est ignoré avec un avertissement. |
| `.\scripts\stop-all.ps1` | Arrête tous les services en gardant les données. Avec `-ResetData`, supprime aussi les bases (données de test seulement). |
| `.\scripts\seed-demo.ps1` | Crée les données de démo via le gateway : compte `farmer@aquasol.com`, une ferme à Marrakech, deux parcelles, une culture, puis rattache la cuve simulée. Il peut être relancé sans créer de doublons. |

`create-env.ps1` demande la clé WeatherAPI sans l’afficher, puis génère et enregistre les secrets locaux dans les `.env` ignorés par Git.

Ordre conseillé pour une démo :

1. Lancer `create-env.ps1` pour créer les `.env` et saisir la clé WeatherAPI.
2. `.\scripts\start-all.ps1`
3. `.\scripts\seed-demo.ps1`, puis mettre `SOLAR_FARM_ID` (affiché à la fin) dans `simulation-service\.env` et relancer le simulateur.
4. `cd frontend ; npm run dev`, puis se connecter en `farmer@aquasol.com` (agriculteur) ou `admin@aquasol.com` (administration).

Pour une démo accélérée (une journée en 8 minutes), décommenter les lignes `SOLAR_*` et `WATER_*` du `.env` du simulation-service.
