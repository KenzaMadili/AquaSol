# Frontend : page Solar Energy (AQUA-80)

Page `/solar` du frontend React. Elle affiche la production solaire, l'énergie produite sur une
période et l'historique d'une installation, à partir du `solar-service` (AQUA-22 à 24).

## Accès

| Élément | Valeur |
|---------|--------|
| Route | `/solar` (protégée, dans `AppLayout`) |
| Lien de menu | « Solar », visible pour les rôles `AGRICULTEUR` et `ADMIN` |
| Chargement | `React.lazy` + `Suspense` : Recharts n'est téléchargé qu'à l'ouverture de la page |

Masquer le lien n'est qu'un confort. La sécurité reste assurée par le backend : un autre rôle
reçoit un 403, et la page affiche « You do not have permission to perform this action. ».

## APIs consommées (via le gateway, port 8080)

| Fonction (`services/solarApi.js`) | Endpoint | DTO |
|-----------------------------------|----------|-----|
| `getSolarProduction(id)` | `GET /api/solar/installations/{id}/production` | `SolarProductionResponseDTO` |
| `getSolarAvailability(id, { from, to })` | `GET /api/solar/installations/{id}/availability` | `SolarAvailabilityResponseDTO` |
| `getSolarHistoryPage(id, { from, to, page, size, sort })` | `GET /api/solar/installations/{id}/history` | `SolarHistoryResponseDTO` |
| `getSolarHistory(id, { from, to })` | plusieurs appels à `/history` | idem, pages fusionnées |

- L'identifiant est encodé avec `encodeURIComponent`, et les paramètres passent par `URLSearchParams`.
- `getSolarHistory` charge les pages de 200 mesures (le maximum du backend), triées de la plus récente
  à la plus ancienne, puis les remet dans l'ordre chronologique. Le chargement s'arrête à 10 pages
  (2000 mesures). Au-delà, la page signale « X of Y measurements shown (most recent) ».
- Le token et la gestion 401/403 viennent du client commun `apiRequest`.

## Indicateurs affichés

| Carte | Donnée | Unité | Signification |
|-------|--------|-------|---------------|
| Current production | `currentPower` | `powerUnit` (W) | Puissance instantanée des panneaux |
| Current production | `energyProduced` | `energyUnit` (Wh) | Énergie produite pendant le **dernier intervalle** de mesure |
| Energy over the period | `producedEnergy` | `unit` (Wh) | Somme de l'énergie produite sur la période |
| Energy over the period | `consumedEnergy`, `storedEnergy` | `unit` | « Not available » tant que le backend renvoie `null` |
| Energy over the period | `availableEnergy` | `unit` | Affichée seulement si le backend la fournit, sinon message lié à `calculationStatus` |

Règles suivies :
- Les unités affichées sont celles renvoyées par le backend, jamais écrites en dur (`utils/measure.js`).
- Puissance (W) et énergie (Wh) sont toujours séparées et expliquées.
- **Aucune énergie nette n'est calculée côté frontend.** Aujourd'hui le backend renvoie
  `NET_UNAVAILABLE_NO_CONSUMPTION_OR_STORAGE_DATA`, et la page affiche « Not calculable ».
- `0 W` la nuit est une vraie mesure, signalée par « No production right now (night or no sunlight) ».
  Elle n'est pas confondue avec une donnée absente (« — »).

## Historique et graphique

- Périodes : 6 h, 24 h (par défaut), 3 jours, 7 jours.
- Le simulateur avance de 15 minutes simulées toutes les 5 secondes réelles. Les périodes sont donc
  comptées **depuis la dernière mesure** (`measuredAt`), pas depuis l'horloge réelle.
- `to` est envoyé **tel que renvoyé par le backend**. Convertir en `Date` JavaScript tronquerait
  les microsecondes stockées par PostgreSQL et exclurait la dernière mesure (bug trouvé en test réel).
- Le graphique (Recharts) trace la puissance. Son axe du temps est numérique : chaque point est placé à
  sa vraie date, et un trou de données reste visible.
- Le tableau regroupe les mesures POWER et ENERGY d'un même instant sur une ligne, de la plus récente
  à la plus ancienne, 20 lignes à la fois (« Show more »).

## États gérés

| Situation | Affichage |
|-----------|-----------|
| Chargement | « Loading... », puis « Loading history... » |
| Installation sans aucune mesure (404) | « No solar data yet » |
| Période sans mesure | « No measurements in this period. » |
| Erreur API (500, réseau) | Message en `role="alert"`, les dernières valeurs connues sont conservées |
| 403 | « You do not have permission to perform this action. » |
| 401 | Session effacée, retour à `/login?expired=1` (client commun) |

## Fichiers

| Fichier | Rôle |
|---------|------|
| `src/services/solarApi.js` | Appels au solar-service, pagination de l'historique |
| `src/utils/measure.js` | `formatMeasure(value, unit)` |
| `src/components/SolarProductionCard.jsx` | Carte production actuelle |
| `src/components/SolarAvailabilityCard.jsx` | Carte énergie sur la période |
| `src/components/SolarProductionChart.jsx` | Courbe de puissance |
| `src/components/SolarHistoryTable.jsx` | Tableau de l'historique |
| `src/pages/SolarEnergy.jsx` / `.css` | Page, périodes, actualisation |

## Tests

| Fichier | Tests | Contenu |
|---------|-------|---------|
| `services/solarApi.test.js` | 5 | URL encodée, bornes de période, pagination complète, limite de pages, erreur 404 |
| `utils/measure.test.js` | 4 | Unités, zéro réel, valeur absente, nombre seul |
| `components/SolarCards.test.jsx` | 5 | Puissance et énergie séparées, nuit, valeur absente, énergie nette jamais inventée |
| `components/SolarProductionChart.test.jsx` | 2 | Rendu de la courbe, unité du backend |
| `pages/SolarEnergy.test.jsx` | 8 | Production, disponibilité, historique, 404, période vide, erreur, 403, actualisation, changement de période, précision de `to` |

Les tests d'intégration utilisent MSW avec `onUnhandledRequest: "error"` : une URL mal construite fait
échouer le test.

## Lancer en local

Ordre de démarrage (chaque service avec son `.env`, jamais commité) :

1. `user-service` (8081)
2. `simulation-service` : RabbitMQ (5672, 15672) et simulateur (8087)
3. `solar-service` (8085, base sur 5436)
4. `api-gateway` (8080)
5. `frontend` : `npm run dev` (5173)

Le simulateur et le solar-service doivent utiliser **le même utilisateur RabbitMQ, différent de
`guest`** (`RABBITMQ_USER` / `RABBITMQ_PASSWORD` dans les deux `.env`) : RabbitMQ refuse `guest`
pour les connexions qui passent par `host.docker.internal`. `JWT_SECRET` doit être identique dans le
user-service, le gateway et le solar-service.

Si le solar-service démarre après le simulateur, les mesures publiées entre-temps sont perdues :
la courbe commence plus tard que le début de la période.

## Points ouverts (demandés au responsable du solar-service)

- **Pas d'endpoint qui liste les installations.** La page utilise `KNOWN_INSTALLATIONS = ["solar-system-1"]`
  (valeur de `simulation.solar.system-id`). À remplacer par `GET /api/solar/installations` dès qu'il existera.
- **Pas de filtre par type dans `/history`.** POWER et ENERGY arrivent mélangés, ce qui double le
  volume chargé. Un paramètre `type=POWER|ENERGY` est demandé.
- **Sécurité : aucune vérification de propriétaire.** Tout utilisateur AGRICULTEUR peut lire
  n'importe quelle installation dont il connaît l'identifiant (risque de type IDOR). `farmId` existe
  mais n'est ni vérifié ni renvoyé.
- `withQuery` est dupliquée avec `waterApi.js` (AQUA-79). À déplacer dans `api.js` une fois les deux
  branches fusionnées.
