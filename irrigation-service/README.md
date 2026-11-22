# Irrigation Service

Service de gestion des pompes, des irrigations, des programmations et des recommandations explicables. Les recommandations restent consultatives jusqu'à confirmation explicite.

## APIs des recommandations

Toutes les routes requièrent un JWT de rôle `AGRICULTEUR`.

| Méthode | Route | Résultat |
|---|---|---|
| POST | `/api/irrigation/recommendations` | Génère et persiste une recommandation à partir de `{"parcelId": 12}` (201). |
| GET | `/api/irrigation/recommendations?parcelId=12` | Liste les recommandations accessibles, par parcelle si demandé. |
| GET | `/api/irrigation/recommendations/{id}` | Retourne la décision enregistrée et les données utilisées ; ne recalcule rien. |
| POST | `/api/irrigation/recommendations/{id}/apply` | Applique après confirmation : `{"confirmation":true,"executionMode":"IMMEDIATE"}` ou `{"confirmation":true,"executionMode":"SCHEDULED","scheduledAt":"2030-01-01T15:00:00Z"}`. |

Codes notables : 400 requête invalide/confirmation absente, 401 non authentifié, 403 rôle insuffisant, 404 ressource absente ou inaccessible, 409 décision non applicable/déjà appliquée/conflit, 422 paramètres validés insuffisants, 503 service indispensable indisponible. La documentation Swagger est exposée sur `/swagger-ui.html`, OpenAPI sur `/v3/api-docs`.

## Données et décision

La parcelle est résolue dans les exploitations de l'utilisateur via Farm (`GET /api/farms`, puis `GET /api/farms/{farmId}/parcels/{parcelId}`). L'humidité vient du contrat actuel de Simulation (`GET /api/simulation/soil/moisture/{parcelId}` : `parcelId`, `moisturePercent`, `generatedAt`). La prévision vient de Weather (`GET /api/weather/forecast?farmId=...` : `retrievedAt`, `forecastItems`, `precipitationProbability`, `precipitationAmount`, `weatherCondition`). Les instantanés horodatés sont persistés avec la recommandation.

Règles explicables :

1. Une humidité absente, future ou plus ancienne que la durée maximale configurée rend la décision `INSUFFICIENT_DATA`.
2. Sans `soil-moisture-threshold-percent`, la décision est `INSUFFICIENT_DATA`. Aucun seuil agronomique n'est présumé : il doit être fourni et validé par l'équipe (idéalement selon la culture/sol, information qui n'existe pas dans le contrat Farm actuel).
3. Une humidité inférieure au seuil validé recommande l'irrigation ; une humidité égale ou supérieure ne la recommande pas.
4. La météo est enregistrée et présentée comme contexte. Elle ne diffère la décision que si les deux paramètres validés `rain-probability-threshold-percent` et `rain-precipitation-threshold-mm` sont activés ; la première échéance future doit atteindre les deux seuils.
5. Le volume n'est calculé que si `millimeters-per-moisture-deficit-point` est validé : `déficit en points × mm par point × superficie (ha) × 10 000` (1 mm sur 1 ha vaut 10 000 L). La durée n'est calculée que si le débit de pompe validé est également configuré : `ceil(volume L / débit L/min)`.
6. Les valeurs de seuil, dosage et débit n'ont volontairement aucun défaut. Tant qu'elles ne sont pas validées et configurées, aucune action physique ne peut être appliquée. Les durées maximales d'ancienneté (2 h pour le sol, 3 h pour la météo par défaut) sont des limites techniques configurables, pas des seuils agronomiques.

Paramètres Spring configurables via `AQUASOL_RECOMMENDATION_*` ou les propriétés `aquasol.recommendation.*`. Le modèle Farm ne fournit actuellement pas de seuil par culture et le service Soil persistant n'est pas présent ; le service consomme donc le point de lecture de Simulation existant. Une panne du service de sol indispensable renvoie 503 ; une absence de mesure (404) est persistée comme résultat non calculable. La météo indisponible est tolérée si la règle de pluie n'est pas activée, sinon elle rend le calcul non fiable.

## Application avec confirmation

- L'application immédiate réutilise le démarrage existant et enregistre la durée recommandée. Le scheduler arrête la pompe à l'échéance (réessai toutes les 5 secondes si l'arrêt échoue).
- Le mode `SCHEDULED` réutilise le service de programmation existant.
- L'application exige `confirmation: true`, une recommandation `READY` qui recommande effectivement l'irrigation et une durée calculée. Un verrou pessimiste sur la recommandation empêche les doubles applications concurrentes.
- La ligne de recommandation conserve le statut, l'ID d'irrigation ou de programmation et l'heure d'application.

## Développement et vérification

```bash
mvn -f irrigation-service/pom.xml verify
```

JUnit 5/Mockito couvre le moteur pur, l'orchestration et les pannes des clients ; MockMvc couvre l'authentification/autorisation HTTP ; `@DataJpaTest` vérifie la persistance H2 ; le test PostgreSQL Testcontainers s'exécute quand Docker est disponible et est ignoré automatiquement sinon. JaCoCo produit `irrigation-service/target/site/jacoco/index.html`.

Port local : 8088. Le gateway route `/api/irrigation/**` et `/api/irrigations/**` vers ce port.
