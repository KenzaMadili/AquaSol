# Contrat d'API : Simulation de l'humidité du sol

Module `soil` du `simulation-service`.
Adresse locale : http://localhost:8082
Format : JSON. Les dates sont en ISO-8601 UTC (`2026-11-06T15:30:00Z`).

## Rôle

Génère toutes les 60 secondes une mesure d'humidité du sol simulée pour chaque parcelle,
la publie sur RabbitMQ et garde la dernière valeur de chaque parcelle accessible en REST.
Le simulateur ne stocke rien en base : c'est le Soil Service qui est propriétaire des données.

## Format d'une mesure

```json
{ "parcelId": 1, "moisturePercent": 20.1, "generatedAt": "2026-11-06T15:30:00.365Z" }
```

| Champ | Type | Description |
|-------|------|-------------|
| `parcelId` | nombre | Identifiant de la parcelle (Farm Service) |
| `moisturePercent` | nombre, 1 décimale | Humidité volumétrique du sol, en %, toujours entre 5 et 50 |
| `generatedAt` | date ISO-8601 UTC | Moment de la mesure |

## Endpoints

| Méthode | Chemin | Description |
|---------|--------|-------------|
| GET | /api/simulations/soil/moisture | Dernière mesure de chaque parcelle |
| GET | /api/simulations/soil/moisture/{parcelId} | Dernière mesure d'une parcelle |
| POST | /api/simulations/soil/generate | Génère et publie une mesure par parcelle, sans attendre le cycle |

Codes : 200 succès, 404 aucune mesure pour cette parcelle.

## RabbitMQ

| Élément | Valeur |
|---------|--------|
| Exchange | `aquasol.soil.exchange` (topic, durable) |
| Routing key | `soil.moisture.updated` |
| Queue locale (dev/test) | `aquasol.simulation.soil.generated` |

Messages en JSON (`content_type: application/json`), persistants.

Le Soil Service doit déclarer sa propre queue et la lier à `aquasol.soil.exchange`
avec la routing key `soil.moisture.updated`.

**Attention :** chaque message porte l'en-tête `__TypeId__` avec le nom de la classe Java
du simulateur (`com.aquasol.simulation.soil.dto.SoilMoistureEventDTO`). Le consommateur
doit configurer son convertisseur JSON pour ignorer cet en-tête et utiliser sa propre
classe, sinon la désérialisation échoue. Même chose pour les messages météo et eau.

## Configuration (`application.properties`)

| Propriété | Défaut | Description |
|-----------|--------|-------------|
| `aquasol.simulation.soil.enabled` | `true` | Active la génération automatique |
| `aquasol.simulation.soil.interval-ms` | `60000` | Intervalle entre deux cycles |
| `aquasol.simulation.soil.parcel-ids` | `1,2,3` | Parcelles simulées, provisoire en attendant le Farm Service |

## Modèle de simulation

Chaque parcelle évolue à partir de sa valeur précédente :
- **Départ** : valeur tirée entre 20 et 35 %.
- **Séchage** : à chaque cycle, perte de 0,2 à 0,8 point, plus un bruit de ±0,3 point.
- **Réhumidification** : dans 5 % des cycles, hausse de 5 à 15 points (pluie ou irrigation).
- **Bornes** : la valeur est toujours ramenée entre 5 et 50 %.

Le temps est accéléré pour la démonstration : une heure de simulation correspond
à plusieurs jours réels.

Les valeurs sont gardées en mémoire : un redémarrage du service repart de nouvelles
valeurs initiales.

## Robustesse

Si RabbitMQ est indisponible, l'erreur est journalisée parcelle par parcelle et les
autres parcelles sont quand même traitées. La mesure reste disponible en REST.

## Tests

`mvn -f simulation-service/pom.xml clean test`

12 tests unitaires : association aux parcelles, bornes vérifiées sur 30 000 mesures,
absence de chute brutale, indépendance des parcelles, horodatage, rejet d'un `parcelId`
nul, publication par parcelle, conservation de la dernière mesure, tolérance à une panne
de RabbitMQ.
