# Water Service - AquaSol (AQUA-19, AQUA-20, AQUA-21)

Microservice qui **recoit** les mesures d'eau simulees (RabbitMQ), les **stocke** dans sa propre base
PostgreSQL et les **expose** en lecture seule a l'agriculteur (et a l'admin en lecture seule).

- Spring Boot **4.1.1**, Java **17**
- Il est proprietaire de ses donnees : le Simulation Service les genere, mais ne les conserve pas.

```
Simulation Service --(RabbitMQ : simulation.exchange / simulation.water)--> Water Service --> PostgreSQL (waterdb)
                                                                                 ^
                                                          REST + JWT (Dashboard, frontend) -+
```

## Lancer en local

1. Lancer d'abord le **Simulation Service** (il fournit RabbitMQ sur les ports 5672 / 15672 et publie les mesures).
2. Ici :

```bash
cp .env.example .env     # remplir DB_PASSWORD, JWT_SECRET (fourni par Kenza), RABBITMQ_USER/PASSWORD
docker compose up --build
```

- API : http://localhost:8083/api/water/...
- Swagger UI : http://localhost:8083/swagger-ui.html (bouton **Authorize** -> coller le token, sans "Bearer")
- Sante : http://localhost:8083/actuator/health
- PostgreSQL (hote) : localhost:5435

Tests (aucun secret, base ni RabbitMQ necessaires : H2 en memoire, ecoute RabbitMQ desactivee) :

```bash
mvn test
```

## API (lecture seule, AGRICULTEUR et ADMIN)

| Ticket | Methode | URL | Description |
|---|---|---|---|
| AQUA-19 | GET | `/api/water/level` | Niveau actuel du reservoir (litres, pourcentage) |
| AQUA-20 | GET | `/api/water/availability` | Eau disponible, debit de consommation, consommation des 24 h |
| AQUA-21 | GET | `/api/water/history?from=&to=&limit=` | Historique chronologique (defaut : 24 h avant la derniere mesure, 100 points, max 1000) |

`/api/water/level` renvoie aussi `criticalLevelPercent` (seuil critique, **20 %** par defaut, modifiable avec la variable
`WATER_CRITICAL_LEVEL_PERCENT`) et `belowCriticalLevel` (`true` si `levelPercent` est strictement inferieur au seuil).
Le seuil est defini ici, une seule fois : le frontend et le Notification Service s'y referent.

Parametre facultatif `tankId` sur les trois : sans lui, on prend le reservoir de la mesure la plus recente
(un reservoir unique pour la plateforme, comme dans la simulation actuelle).
`from` et `to` : ISO-8601, ex. `2026-11-12T08:00:00Z`. Les temps sont ceux de la **simulation**.

Codes : `200`, `400` parametre invalide, `401` pas de token / token invalide, `403` autre methode que GET,
`404` aucune mesure recue pour le moment (ou reservoir inconnu).

Historique : si la periode contient plus de mesures que `limit` (defaut 100, max 1000), les points renvoyes sont
**repartis regulierement sur toute la periode** (premier et dernier inclus) ; `sampled` vaut alors `true` et
`totalInPeriod` donne le nombre reel de mesures. Avec une mesure toutes les 5 s, 24 h = 17 280 mesures : un graphique
sur 24 h demande donc par exemple `limit=500`.

`consumedLitersLast24h` = integrale du debit (methode des trapezes) entre **toutes** les mesures des 24 h precedant la derniere (lues par pages de 2 000, aucune limite sur leur nombre).

## Message RabbitMQ attendu

Exchange `simulation.exchange` (topic, durable), cle `simulation.water`. Le Water Service cree **sa propre queue**
`water.measurements` liee a cette cle.

```json
{ "tankId": "tank-1", "timestamp": "2026-11-12T08:00:00Z", "capacityLiters": 1000.0,
  "levelLiters": 500.0, "levelPercent": 50.0, "availableLiters": 400.0, "consumptionLitersPerHour": 30.0 }
```

Controles a la reception : champs obligatoires, `0 <= level <= capacite`, `0 <= percent <= 100`,
`available <= level`, `consommation >= 0`. Un message invalide est **rejete sans etre re-essaye** ;
un message recu deux fois (meme reservoir, meme instant) n'est enregistre qu'une fois.

## Structure

```
ingest/       WaterMessage, WaterIngestService (validation + sauvegarde), WaterMeasurementListener (RabbitMQ)
measurement/  WaterMeasurement (entite), WaterMeasurementRepository
api/          WaterController, WaterQueryService, reponses JSON
config/       RabbitConfig (queue + liaison)
security/     verification du JWT (meme code que le Farm Service)
common/       GlobalExceptionHandler, ApiError, OpenApiConfig
```

## Variables d'environnement

| Variable | Role |
|---|---|
| `JWT_SECRET` | secret HMAC partage avec le User Service (obligatoire) |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | base PostgreSQL du Water Service |
| `RABBITMQ_HOST`, `RABBITMQ_PORT`, `RABBITMQ_USER`, `RABBITMQ_PASSWORD` | acces RabbitMQ |

## Limites connues
- Pas de purge des anciennes mesures (une mesure toutes les 5 s en simulation) : prevoir une retention plus tard.
- Un seul reservoir logique pour la plateforme ; le rattachement a une exploitation n'est pas defini par le cahier des charges.
