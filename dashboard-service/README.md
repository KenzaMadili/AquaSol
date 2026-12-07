# Dashboard Service (AQUA-39)

API d'agrégation Backend for Frontend : un appel `GET /api/dashboard` assemble les indicateurs d'une exploitation
pour le frontend AQUA-74. Le service ne possède aucune base de données et n'accède jamais aux bases des autres
microservices. Il transmet le JWT aux APIs sources et ne retourne que des DTO de synthèse. Port local : **8089**.

## Contenu recommandé pour un tableau de bord complet

Le contrat expose les éléments qui aident un agriculteur à comprendre rapidement l'état de sa ferme, avec le détail
nécessaire pour agir :

- **En-tête de ferme** : nom, emplacement, surface totale et liste des parcelles.
- **Eau** : niveau et capacité du réservoir, seuil critique, volume disponible et consommation horaire. L'état critique
  doit être visuellement prioritaire. Tant que Water Service ne relie pas un tank à une ferme, l'API marque cette section
  `PARTIAL` (`TANK_NOT_FARM_SCOPED`) afin que le frontend ne la présente pas comme une mesure certifiée de la ferme.
- **Solaire** : puissance actuelle et énergie de l'intervalle, agrégées pour toutes les installations rattachées à la
  ferme sélectionnée, plus le détail et la fraîcheur de chaque installation.
- **Météo actuelle** : température, condition, humidité, vent, précipitations, source et heure d'observation.
- **Irrigation** : nombre d'opérations au statut `RUNNING`, nombre au statut `SCHEDULED`, et cinq opérations
  récentes avec parcelle, pompe, statut et horaires/durée disponibles.
- **Alertes récentes** : les cinq plus récentes avec type, gravité, message, date et statut. Le frontend devrait mettre
  les alertes `CRITICAL` en évidence et garder les autres accessibles.
- **Fraîcheur et disponibilité** : chaque section indique si elle est à jour, ancienne, partielle, vide ou indisponible.

Ce contrat fournit les données pour ces cartes et listes; le frontend décide de leur disposition et de leur style. Les
comptages d'alertes par gravité et la prochaine heure programmée exacte nécessitent des contrats sources dédiés et ne
sont pas inventés à partir des cinq derniers éléments.

## API

| Méthode | Route | Rôle | Description |
|---------|-------|------|-------------|
| GET | `/api/dashboard` | AGRICULTEUR | Synthèse de l'exploitation sélectionnée |

`farmId` est facultatif. Le Dashboard demande d'abord les fermes du JWT au Farm Service, puis n'accepte que l'une
d'elles. Sans paramètre, il choisit la ferme de plus petit identifiant. Codes : `200`, `400` (identifiant mal formé),
`401` (token absent/invalide), `403` (rôle ou ferme refusé), `404` (aucune ferme), `503` (Farm Service indisponible).

Exemple abrégé :

```json
{
  "generatedAt": "2026-11-24T10:00:00Z",
  "farmSummary": {
    "id": 5, "name": "Ferme A", "location": "Marrakech", "areaHectares": 12.5,
    "parcels": { "status": "AVAILABLE", "data": [{ "id": 1, "name": "Parcelle 1", "areaHectares": 3.2 }] }
  },
  "waterSummary": { "status": "PARTIAL", "reason": "AVAILABILITY_UNREACHABLE_AND_TANK_NOT_FARM_SCOPED",
    "data": { "tankId": "tank-1", "levelPercent": 42.5, "belowCriticalLevel": false,
              "availableLiters": null, "consumptionLitersPerHour": null } },
  "solarSummary": { "status": "AVAILABLE", "data": {
    "installationCount": 1, "currentPower": 1250.0, "powerUnit": "W",
    "lastIntervalEnergy": 104.2, "energyUnit": "Wh",
    "installations": [{ "installationId": "solar-system-1", "status": "AVAILABLE" }] } },
  "weatherSummary": { "status": "AVAILABLE", "data": { "temperature": 25.0, "weatherCondition": "Sunny" } },
  "irrigationSummary": { "status": "AVAILABLE", "data": {
    "runningCount": 1, "scheduledCount": 2,
    "recentOperations": [{ "parcelId": 12, "status": "RUNNING", "startedAt": "2026-11-24T09:45:00" }] } },
  "recentAlerts": { "status": "AVAILABLE", "data": [] },
  "dataAvailability": { "parcels": "AVAILABLE", "waterSummary": "PARTIAL", "solarSummary": "AVAILABLE",
                        "weatherSummary": "AVAILABLE", "irrigationSummary": "AVAILABLE", "recentAlerts": "AVAILABLE" }
}
```

### Section status

| Status | Meaning | Frontend behavior |
|--------|---------|-------------------|
| `AVAILABLE` | Complete, recent data | Show normally |
| `STALE` | Data exists but is older than its freshness threshold | Show with its timestamp and stale indicator |
| `PARTIAL` | Some values loaded, one or more values did not | Show loaded values and mark missing indicators |
| `NO_DATA` | Service responded but has no matching measurement/installation | Show an empty state |
| `UNAVAILABLE` | Service failed, timed out, refused access, or is not deployed | Show an unavailable state |

`reason` explains a non-`AVAILABLE` state. `asOf` identifies measurement time when the source provides it. No missing
measurements are replaced with zero or another fabricated value. Solar totals are null unless every installation
returned that measurement; interval energy is also left null when installation timestamps do not align. Per-installation
values and status remain available in the response.

## Aggregation and security

- Farm identity is resolved from the authenticated user's Farm Service response. A supplied `farmId` is checked against
  that response before any farm-scoped call is made.
- Farm, water, solar discovery, weather, irrigation and alert requests run concurrently. Solar production requests
  start concurrently after the Solar Service returns the user's installation list.
- Connect and read timeouts are configured for every HTTP client. Each section also has a total deadline. A downstream
  failure leaves other sections available.
- The Solar Service's installation list includes `farmId`; the Dashboard filters to the selected farm before requesting
  production. Each production request is still authorized by Solar Service against the forwarded JWT.
- Irrigation history is filtered by both the JWT user and selected `farmId` in Irrigation Service.
- `PARTIAL` distinguishes incomplete metrics such as a successful water-level response with a failed availability call.
- No cache is used. Weather freshness is 120 minutes; water and solar freshness are 15 minutes.
- The water service currently exposes a single latest tank measurement without farm ownership metadata. The dashboard
  includes its `tankId` but marks the section `PARTIAL` (`TANK_NOT_FARM_SCOPED`) until a farm-to-tank contract exists.

## Downstream APIs

| Section | Service | Route |
|---------|---------|-------|
| Farm and parcels | Farm Service | `GET /api/farms`, `GET /api/farms/{id}/parcels` |
| Water | Water Service | `GET /api/water/level`, `GET /api/water/availability` |
| Solar discovery and production | Solar Service | `GET /api/solar/installations`, `GET /api/solar/installations/{id}/production` |
| Weather | Weather Service | `GET /api/weather/current?farmId=` |
| Irrigation | Irrigation Service | `GET /api/irrigation/history?farmId=&page=&size=` (also filtered by status) |
| Alerts | Notification Service | `GET /api/alerts?farmId={farmId}&size=5` |

### Santé des microservices (admin)

`GET /api/admin/services/health` retourne les états `UP`/`DOWN` des points `/actuator/health` configurés. Chaque sonde a un délai borné et échoue indépendamment. L'endpoint est réservé au rôle `ADMIN`; les URL sont configurables via `dashboard.health.services.*` (Compose: variables `*_SERVICE_URL`).

## Configuration and local run

| Variable | Default | Purpose |
|----------|---------|---------|
| `JWT_SECRET` | required | Same signing secret as User Service |
| `FARM_SERVICE_URL` | `http://localhost:8082` | Farm Service |
| `WATER_SERVICE_URL` | `http://localhost:8083` | Water Service |
| `WEATHER_SERVICE_URL` | `http://localhost:8084` | Weather Service |
| `SOLAR_SERVICE_URL` | `http://localhost:8085` | Solar Service |
| `NOTIFICATION_SERVICE_URL` | `http://localhost:8086` | Notification Service |
| `IRRIGATION_SERVICE_URL` | `http://localhost:8088` | Irrigation Service |
| `DASHBOARD_SERVICE_URL` | `http://localhost:8089` | Gateway target |

1. Start the downstream services and set `JWT_SECRET` in `.env`.
2. Run `docker compose up -d --build` in this directory.
3. Access `GET http://localhost:8089/api/dashboard` directly, or through the gateway at
   `http://localhost:8080/api/dashboard`.
4. Swagger UI: `http://localhost:8089/swagger-ui.html`.

Run `mvn -B verify` from this module to build and exercise the aggregation tests. The Dashboard CI workflow runs Maven
verification when dashboard-service files change.
