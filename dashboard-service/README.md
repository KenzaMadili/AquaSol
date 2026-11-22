# Dashboard Service (AQUA-39)

API d'agrégation (**Backend for Frontend**) du tableau de bord : **un seul appel** `GET /api/dashboard` renvoie
la synthèse de l'exploitation de l'agriculteur (exploitation, eau, solaire, météo, irrigation, alertes).
Le frontend n'appelle donc pas chaque microservice. Port **8088**.

> Ce service n'a **ni base de données ni logique métier** : il interroge les API des autres services avec le JWT
> de l'utilisateur et assemble la réponse (pattern *API composition*).

## API

| Méthode | Route | Rôle | Description |
|---------|-------|------|-------------|
| GET | `/api/dashboard` | AGRICULTEUR | Synthèse de l'exploitation de l'utilisateur |

Paramètre facultatif : `farmId`. Il n'est accepté **que s'il fait partie des exploitations de l'utilisateur**
(sinon `403`). Sans `farmId` : l'exploitation de plus petit identifiant.

Codes : `200`, `400` (`farmId` mal formé), `401` (token absent ou invalide), `403` (admin, ou exploitation qui n'est
pas à l'utilisateur), `404` (l'utilisateur n'a aucune exploitation), `503` (Farm Service injoignable).
Swagger UI : http://localhost:8088/swagger-ui.html

## Réponse

```json
{
  "generatedAt": "2026-11-21T10:00:00Z",
  "farmSummary": {
    "id": 5, "name": "Ferme A", "location": "Marrakech", "areaHectares": 12.5,
    "parcels": { "status": "AVAILABLE",
                 "data": [ { "id": 1, "name": "Parcelle 1", "areaHectares": 3.2 } ] }
  },
  "waterSummary": { "status": "AVAILABLE", "asOf": "2026-11-21T09:59:00Z",
    "data": { "tankId": "tank-1", "levelPercent": 42.5, "levelLiters": 425.0, "capacityLiters": 1000.0,
              "criticalLevelPercent": 20.0, "belowCriticalLevel": false,
              "availableLiters": 380.0, "consumptionLitersPerHour": 30.0 } },
  "solarSummary": { "status": "STALE", "reason": "OLDER_THAN_15_MINUTES", "asOf": "2026-11-21T09:30:00Z",
    "data": { "installationId": "solar-system-1", "currentPower": 1250.0, "powerUnit": "W",
              "lastIntervalEnergy": 104.2, "energyUnit": "Wh", "measuredAt": "2026-11-21T09:30:00Z" } },
  "weatherSummary": { "status": "AVAILABLE", "asOf": "2026-11-21T09:55:00Z",
    "data": { "location": "Marrakech, Morocco", "temperature": 25.0, "humidity": 40, "windSpeed": 12.0,
              "precipitation": 0.0, "weatherCondition": "Sunny", "observedAt": "2026-11-21T09:55:00Z",
              "source": "WeatherAPI.com" } },
  "irrigationSummary": { "status": "UNAVAILABLE", "reason": "SERVICE_NOT_DEPLOYED" },
  "recentAlerts": { "status": "AVAILABLE",
    "data": [ { "id": 12, "alertType": "WATER_LEVEL_CRITICAL", "severity": "CRITICAL",
                "message": "Niveau d'eau critique : 8 % du réservoir",
                "createdAt": "2026-11-21T09:58:00Z", "status": "NEW" } ] },
  "dataAvailability": { "parcels": "AVAILABLE", "waterSummary": "AVAILABLE", "solarSummary": "STALE",
                        "weatherSummary": "AVAILABLE", "irrigationSummary": "UNAVAILABLE",
                        "recentAlerts": "AVAILABLE" }
}
```

### Statuts d'une section : jamais de valeur inventée

| `status` | Sens | Le frontend affiche |
|----------|------|---------------------|
| `AVAILABLE` | Donnée reçue et récente | La valeur |
| `STALE` | Donnée reçue mais plus ancienne que le seuil | La valeur **avec sa date** (`asOf`) |
| `NO_DATA` | Le service répond, mais n'a pas encore de donnée | « Pas encore de donnée » |
| `UNAVAILABLE` | Service en panne, trop lent, absent ou non configuré | « Indisponible » |

Quand `status` n'est pas `AVAILABLE`, `reason` donne la cause :

| `reason` | Cause |
|----------|-------|
| `UNREACHABLE` | Service arrêté, injoignable, trop lent (délai de lecture) ou réponse illisible |
| `TIMEOUT` | La section a dépassé son délai maximal |
| `ERROR` | Le service a répondu par une erreur (500...) |
| `REFUSED` | Le service a refusé l'accès (401 ou 403) |
| `NO_DATA_FROM_SERVICE` / `NO_MEASUREMENT` | Le service n'a pas de donnée / pas de mesure |
| `OLDER_THAN_<n>_MINUTES` | Donnée plus ancienne que le seuil de fraîcheur |
| `NOT_CONFIGURED` | Solaire : aucune installation configurée |
| `SERVICE_NOT_DEPLOYED` | Irrigation : le service n'existe pas encore |

**Aucune alerte** est un état valide : `recentAlerts` est alors `AVAILABLE` avec une liste vide.

## Principes de conception

- **L'exploitation vient du Farm Service**, avec le JWT de l'utilisateur (`GET /api/farms` ne renvoie que les siennes).
  Le Dashboard ne fait jamais confiance à un `farmId` fourni librement.
- **Une seule panne est fatale** : le Farm Service (`503`), car sans lui on ne sait pas quelle exploitation afficher.
  Toute autre panne devient une section `UNAVAILABLE`, et le reste de la réponse est servi.
- **Appels en parallèle**, un seul niveau (aucun appel dans un appel). Chaque appel a un délai de connexion (1 s) et de
  lecture (2 s), et chaque section un délai maximal (2,5 s) : le total reste sous les **3 secondes** exigées.
- **Pas d'appels en cascade** : les parcelles sont listées sans leurs cultures (une cascade d'un appel par parcelle serait
  trop coûteuse). À reprendre si le Farm Service expose un résumé des cultures.
- **Pas de cache** pour l'instant : le Weather Service cache déjà sa propre donnée, et les autres doivent être fraîches.
- Le JWT de l'utilisateur est **transmis tel quel** : chaque service revalide lui-même l'autorisation.

## Services interrogés

| Section | Service | Route appelée |
|---------|---------|---------------|
| Exploitation, parcelles | Farm Service | `GET /api/farms`, `GET /api/farms/{id}/parcels` |
| Eau | Water Service | `GET /api/water/level`, `GET /api/water/availability` |
| Solaire | Solar Service | `GET /api/solar/installations/{id}/production` |
| Météo | Weather Service | `GET /api/weather/current?farmId=` |
| Alertes | Notification Service | `GET /api/alerts?size=5` |
| Irrigation | *(aucun pour l'instant)* | |

## Configuration

| Variable | Défaut | Rôle |
|----------|--------|------|
| `JWT_SECRET` | *(obligatoire)* | Identique au User Service |
| `FARM_SERVICE_URL` | `http://localhost:8082` | |
| `WATER_SERVICE_URL` | `http://localhost:8083` | |
| `WEATHER_SERVICE_URL` | `http://localhost:8084` | |
| `SOLAR_SERVICE_URL` | `http://localhost:8085` | |
| `NOTIFICATION_SERVICE_URL` | `http://localhost:8086` | |
| `SOLAR_INSTALLATION_ID` | `solar-system-1` | Installation solaire affichée (voir ci-dessous) |

Les délais et seuils de fraîcheur (eau 15 min, solaire 15 min, météo 120 min) sont dans `application.yml`.

## Lancer en local

1. Lancer les services à agréger (ceux qui manquent apparaissent comme `UNAVAILABLE`, ce n'est pas bloquant).
2. Copier `.env.example` vers `.env` et renseigner `JWT_SECRET`.
3. `docker compose up -d --build`
4. Se connecter (`POST /api/auth/login`) puis `GET http://localhost:8088/api/dashboard` avec le token.

## Tests

`mvn -B verify` :
- **unitaires** (`DashboardServiceTest`) : agrégation valide, service indisponible, réponse vide, donnée ancienne ou
  absente, délai dépassé, choix de l'exploitation, transmission du token ;
- **intégration** (`DashboardApiTest`) : vrais clients HTTP face à de faux services (serveur HTTP local) : réponse
  globale, panne d'un seul service, délai de lecture, 401, 403, 404, 503, `farmId` d'un autre utilisateur.

## Limites actuelles et points à valider

- **Solaire** : le Solar Service exige un `installationId` et ne sait pas le retrouver à partir d'une exploitation.
  En attendant une route `GET /api/solar/installations?farmId=`, l'installation est **configurée** (`SOLAR_INSTALLATION_ID`).
- **Eau** : le Water Service gère un seul réservoir, non rattaché à une exploitation. Il est affiché tel quel.
- **Irrigation** : aucun service d'irrigation dans `develop` ; la section est `UNAVAILABLE` (`SERVICE_NOT_DEPLOYED`).
  Le contrat `IrrigationSummaryDTO` (`pumpStatus`, `lastIrrigationAt`) est réservé pour la suite.
- **Admin** : refusé (`403`), car le Farm Service lui refuse `/api/farms`. La matrice de permissions lui donne la lecture
  seule du tableau de bord : à trancher avec l'équipe.
- **Frontend (AQUA-74)** : la liste des indicateurs et les noms de champs sont à valider avec la personne qui fait
  le tableau de bord.
- **Passerelle** : ajouter la route `/api/dashboard/**` vers `:8088` dans `api-gateway`.
