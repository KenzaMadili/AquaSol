# Simulation Service - AquaSol (AQUA-42 : simulation de l'eau)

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
| Routing keys prevues | `simulation.solar`, `simulation.weather`, `simulation.soil` |
| Queue de debug | `simulation.water.debug` (TTL 60 s, max 100 messages) |

Pour consommer (Water Service) : declarer **sa propre queue** liee a `simulation.exchange` avec la cle `simulation.water`.
Cote consommateur, utiliser son propre DTO et ignorer l'en-tete `__TypeId__`
(`converter.setTypePrecedence(Jackson2JavaTypeMapper.TypePrecedence.INFERRED)`).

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

Pour ajouter solaire/meteo/sol : creer un package `solar/`, `weather/`, `soil/` sur le meme modele
et une routing key `simulation.<domaine>`.
