# Simulation Service - AquaSol

Genere des donnees d'eau simulees, les publie sur RabbitMQ et les expose en REST.
Le **Water Service** consomme ces evenements et reste proprietaire de sa donnee.

## Lancer en local

```bash
# 1. RabbitMQ
docker run -d --name rabbitmq -p 5672:5672 -p 15672:15672 rabbitmq:3-management

# 2. Service (port 8087)
mvn spring-boot:run

# 3. Tests
mvn test
```

Ou tout en Docker : `docker compose up --build`

- API : http://localhost:8087/api/simulation/water/current
- Sante : http://localhost:8087/actuator/health
- RabbitMQ : http://localhost:15672 (guest / guest) -> Queues -> `simulation.water.debug` -> Get messages

## Format des donnees

```json
{
  "tankId": "tank-1",
  "timestamp": "2026-11-04T10:15:00Z",
  "capacityLiters": 10000,
  "levelLiters": 6420.5,
  "levelPercent": 64.2,
  "availableLiters": 5420.5,
  "consumptionLitersPerHour": 180.3
}
```

Contraintes :
- `0 <= levelLiters <= capacityLiters`
- `levelPercent = levelLiters / capacityLiters * 100`
- `availableLiters = max(0, levelLiters - reserve)` (reserve = 10 % de la capacite)
- `consumptionLitersPerHour >= 0`
- `timestamp` : ISO-8601, UTC

## Convention RabbitMQ

| Element | Valeur |
|---|---|
| Exchange (topic, durable) | `simulation.exchange` |
| Routing key eau | `simulation.water` |
| Routing key | Queue de debug (TTL 60 s, max 100 messages) |
| `simulation.water` | `simulation.water.debug` |
| `simulation.solar` | `simulation.solar.debug` |
| `simulation.weather` | `simulation.weather.debug` |
| `simulation.soil` | `simulation.soil.debug` |

Chaque microservice consommateur declare **sa propre queue** liee a `simulation.exchange`
avec la routing key de son domaine. Le payload JSON est le contrat; les consommateurs
doivent le mapper vers leur propre DTO et ne pas dependre du nom de classe Java du producteur.

## Fonctionnement de la simulation

Un tick toutes les 5 s (`simulation.water.tick-interval-ms`), chaque tick = 15 minutes simulees.
`nouveau niveau = ancien niveau + apport pompe - consommation`, borne entre 0 et la capacite.
- consommation = base x profil horaire (pics matin/soir, creux la nuit) x bruit +/-15 %
- pompe : demarre sous 30 %, s'arrete a 80 % (cycle en dents de scie)

Tous les parametres sont dans `src/main/resources/application.yml`.
Identifiants RabbitMQ : variables d'environnement `RABBITMQ_USER` / `RABBITMQ_PASSWORD`.

## Structure

```
config/   RabbitConfig (exchange, queue debug, JSON), SimulationConfig (Clock, Random)
water/    WaterReading (format), WaterProperties, WaterSimulator (logique),
          WaterEventPublisher (RabbitMQ), WaterScheduler (periodique), WaterController (REST)
```

Les simulations eau, solaire, meteo et humidite du sol sont implementees dans ce service.
Leurs endpoints REST sont `GET /api/simulation/water/current`,
`GET /api/simulation/solar/current`, `POST /api/simulation/weather/generate`,
et `GET /api/simulation/soil/moisture` ainsi que `POST /api/simulation/soil/generate`.

## Simulation solaire

La simulation solaire expose la derniere mesure sur `GET /api/simulation/solar/current`
et publie chaque tick sur `simulation.exchange` avec la cle `simulation.solar`.
Un consommateur peut declarer sa propre queue sur cette cle; la queue locale de
debug est `simulation.solar.debug`.

```json
{
  "systemId": "solar-system-1",
  "farmId": 23,
  "powerWatts": 4200.0,
  "availableEnergyWh": 1050.0,
  "timestamp": "2026-11-07T12:00:00Z"
}
```

`availableEnergyWh` represente l'energie produite pendant l'intervalle simule
(`powerWatts x step-minutes / 60`). La puissance suit une courbe journaliere en
demi-sinus UTC entre 06:00 et 18:00, avec une variation de production de 0 a 10 %.
Les parametres sont sous `simulation.solar` dans `application.yml`.
`farm-id` est obligatoire (`SOLAR_FARM_ID`) et identifie l'exploitation associee a cette installation.
