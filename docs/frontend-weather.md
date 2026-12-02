# Frontend : page Weather (AQUA-81)

Page `/weather` du frontend React. Elle affiche les conditions météo actuelles et les prévisions
horaires **réelles** d'une exploitation, à partir du `weather-service` (AQUA-25, AQUA-26, AQUA-44).

## Accès

| Élément | Valeur |
|---------|--------|
| Route | `/weather` (protégée, dans `AppLayout`) |
| Lien de menu | « Weather », visible pour le rôle `AGRICULTEUR` (seul rôle accepté par le weather-service) |

## Sécurité : aucune clé côté frontend

- Le frontend **n'appelle jamais le fournisseur météo** (WeatherAPI.com). Il appelle seulement le gateway
  (`/api/weather/...`) avec le JWT de l'utilisateur.
- La clé du fournisseur reste dans le `weather-service` (variable `WEATHER_API_KEY` de son `.env`, jamais
  commité). Elle n'apparaît ni dans le code React, ni dans les requêtes, ni dans les variables `VITE_*`
  (qui seraient visibles par n'importe quel visiteur).
- La propriété de la ferme est vérifiée par le backend : le weather-service transmet le JWT au
  farm-service, qui refuse une ferme appartenant à un autre utilisateur.

Ces trois points sont vérifiés par des tests automatiques (voir plus bas).

## APIs consommées (via le gateway, port 8080)

| Fonction (`services/weatherApi.js`) | Endpoint | DTO |
|-------------------------------------|----------|-----|
| `getFarms()` (`services/farmApi.js`) | `GET /api/farms` | liste des fermes |
| `getCurrentWeather(farmId)` | `GET /api/weather/current?farmId={id}` | `CurrentWeatherResponseDTO` |
| `getWeatherForecast(farmId, { from, to })` | `GET /api/weather/forecast?farmId={id}&from=&to=` | `WeatherForecastResponseDTO` et ses `WeatherForecastDTO` |

Sans `from`/`to`, le backend renvoie les prévisions de maintenant jusqu'à l'horizon du fournisseur (environ 3 jours).

## Ce que la page affiche

**Choix de la ferme** : la météo dépend de la localisation de la ferme (`location`, par exemple
« Marrakech »). La première ferme est sélectionnée par défaut.

**Current weather** (`components/CurrentWeather.jsx`)

| Donnée | Unité |
|--------|-------|
| Lieu et coordonnées (`location`, `latitude`, `longitude`) | — |
| Température | °C |
| Description (`weatherCondition`) | — |
| Humidité | % |
| Vent | km/h |
| Précipitations | mm |
| `observedAt` : heure de la mesure par la station | — |
| `retrievedAt` et `source` : heure de récupération par AquaSol et fournisseur | — |

**Forecast** (`components/WeatherForecast.jsx`) : prévisions horaires regroupées par jour (un bouton par
jour), avec heure, conditions, température, probabilité de pluie, quantité et vent. Les heures sont
affichées dans le fuseau du navigateur.

Les unités ne sont pas renvoyées par les DTO : elles viennent du contrat du README du weather-service et
sont centralisées dans `utils/weather.js` (`WEATHER_UNITS`). Un champ optionnel absent s'affiche « — ».

## Source, fraîcheur et cache

- Chaque carte indique « Real data from WeatherAPI.com, retrieved … » : les données ne sont jamais
  présentées comme simulées, et le backend n'invente aucune météo en cas de panne.
- Le weather-service garde la météo actuelle 10 minutes et les prévisions 60 minutes en cache, mais **ne
  renvoie pas d'indicateur de cache**. La page le déduit : si `retrievedAt` date de plus d'une minute
  au moment où la réponse arrive (`loadedAt`), la donnée vient du cache, et un badge
  « Cached · retrieved X min ago » s'affiche (`isCached`, `minutesAgo` dans `utils/weather.js`).
- Limite : cette déduction suppose que l'horloge du navigateur est juste. Un champ `cached` renvoyé par
  le backend serait plus fiable (demandé au responsable du service).

## États et erreurs gérés

| Situation | Affichage |
|-----------|-----------|
| Chargement | « Loading... », puis « Loading weather... » |
| Aucune ferme | « No farm yet » |
| 422 (ferme sans localisation) | « This farm has no location yet. Add one in My farms to see its weather. » |
| 503 « Weather provider unavailable » | « The weather provider is unavailable right now… » |
| Autre 503 (gateway qui ne joint pas le service, farm-service indisponible) | Message du backend, sans accuser le fournisseur |
| 429 (quota journalier) | « The daily weather request limit has been reached… » |
| 404 (ferme inconnue ou pas à l'utilisateur) | « This farm could not be found. » |
| 500 et autres | Message du backend |
| 401 / 403 | Gérés par le client commun (`apiRequest`) |

Météo actuelle et prévisions sont chargées avec `Promise.allSettled` : si l'une échoue, l'autre reste
affichée. Si les deux échouent pour la même raison, un seul message apparaît. En cas d'erreur, les
dernières valeurs connues de la même ferme sont conservées.

## Fichiers

| Fichier | Rôle |
|---------|------|
| `src/services/weatherApi.js` | Appels au weather-service via le gateway |
| `src/utils/weather.js` | Unités, détection du cache |
| `src/utils/measure.js` | `formatMeasure(value, unit)` (partagé avec Solar) |
| `src/components/CurrentWeather.jsx` | Carte météo actuelle et bloc `WeatherSource` |
| `src/components/WeatherForecast.jsx` | Prévisions horaires par jour |
| `src/pages/Weather.jsx` / `.css` | Page, choix de la ferme, erreurs, actualisation |

## Tests

| Fichier | Tests | Contenu |
|---------|-------|---------|
| `services/weatherApi.test.js` | 5 | URL et `farmId`, plage de prévision, requête sans clé vers le gateway, **aucune adresse ni clé du fournisseur dans le code**, **aucune variable `VITE_*` météo** |
| `utils/weather.test.js` | 3 | Donnée fraîche, donnée en cache et son âge, dates manquantes |
| `components/CurrentWeather.test.jsx` | 4 | Conditions et unités, champs optionnels, source et date de récupération, badge de cache |
| `components/WeatherForecast.test.jsx` | 5 | Prévisions et unités, changement de jour, probabilité absente, liste vide, source et cache |
| `pages/Weather.test.jsx` | 9 | Météo et prévisions via le gateway (sans clé), changement de ferme, 500, fournisseur indisponible, 503 du gateway, prévisions seules en échec (429), 422, aucune ferme, actualisation |

Les tests ne vérifient jamais une heure précise : l'affichage dépend du fuseau, et la CI tourne en UTC.

## Lancer en local

1. `user-service` (8081), `farm-service` (8082), `api-gateway` (8080), chacun avec son `.env`.
2. `weather-service` (8084) avec un `.env` contenant `WEATHER_API_KEY` (clé gratuite sur weatherapi.com) et
   le même `JWT_SECRET` que les autres services. Ne pas recopier `FARM_SERVICE_URL=http://localhost:8082`
   depuis `.env.example` : dans Docker, `localhost` désigne le conteneur lui-même ; la valeur par défaut du
   `docker-compose.yml` (`host.docker.internal:8082`) est la bonne.
3. Une ferme avec une localisation (par exemple « Marrakech »).
4. `frontend` : `npm run dev` (5173).

Saisir la clé avec `Read-Host -AsSecureString` pour qu'elle ne s'affiche jamais, et ne jamais la coller
dans une commande, un fichier suivi par Git ou une capture.

## Points ouverts (demandés au responsable du weather-service)

- Ajouter un champ `cached` dans les réponses, au lieu de le déduire de `retrievedAt`.
- Ajouter les unités dans les DTO, comme le solar-service.
- Corriger `FARM_SERVICE_URL` dans `.env.example` pour l'usage avec Docker.
