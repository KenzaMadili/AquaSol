# Scripts de démarrage local

Tous les scripts se lancent depuis la racine du projet, dans PowerShell.

| Script | Rôle |
|--------|------|
| `.\scripts\start-all.ps1` | Construit et démarre les 10 services avec Docker, dans le bon ordre (RabbitMQ d'abord, gateway à la fin). Un service sans `.env` est ignoré avec un avertissement. |
| `.\scripts\stop-all.ps1` | Arrête tous les services en gardant les données. Avec `-ResetData`, supprime aussi les bases (données de test seulement). |
| `.\scripts\seed-demo.ps1` | Crée les données de démo via le gateway : compte `farmer@aquasol.com`, une ferme à Marrakech, deux parcelles, une culture, puis rattache la cuve simulée. Il peut être relancé sans créer de doublons. |

Les mots de passe sont demandés au clavier (`Read-Host -AsSecureString`) : ils ne s'affichent pas et ne sont écrits nulle part.

Ordre conseillé pour une démo :

1. Remplir le `.env` de chaque service (à partir de son `.env.example`, jamais commité).
2. `.\scripts\start-all.ps1`
3. `.\scripts\seed-demo.ps1`, puis mettre `SOLAR_FARM_ID` (affiché à la fin) dans `simulation-service\.env` et relancer le simulateur.
4. `cd frontend ; npm run dev`, puis se connecter en `farmer@aquasol.com` (agriculteur) ou `admin@aquasol.com` (administration).

Pour une démo accélérée (une journée en 8 minutes), décommenter les lignes `SOLAR_*` et `WATER_*` du `.env` du simulation-service.
