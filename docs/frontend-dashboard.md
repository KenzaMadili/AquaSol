# Frontend : page Dashboard (AQUA-74)

Page `/dashboard` du frontend React : la page d'accueil de l'agriculteur. Elle présente en un seul écran
une synthèse de son exploitation (ferme, eau, solaire, météo, irrigation, alertes) et des accès rapides
vers chaque module. Toutes les données viennent du `dashboard-service` (AQUA-39).

## Accès

| Élément | Valeur |
|---------|--------|
| Route | `/dashboard` (protégée, dans `AppLayout`) |
| Lien de menu | « Dashboard », en premier, visible pour le rôle `AGRICULTEUR` (seul rôle accepté par le dashboard-service) |
| Page d'accueil | `homePath()` (`services/auth.js`) : `/dashboard` pour un agriculteur, `/profile` pour les autres rôles. Utilisée après la connexion, sur `/login` quand on est déjà connecté, et pour toute adresse inconnue. |

## API consommée

| Fonction | Endpoint | Contrat |
|----------|----------|---------|
| `getDashboard(farmId?)` (`services/dashboardApi.js`) | `GET /api/dashboard?farmId=` via le gateway | `DashboardResponseDTO` |
| `getFarms()` (`services/farmApi.js`) | `GET /api/farms` | Liste des fermes, pour le sélecteur et pour confirmer « aucune ferme » |

Le dashboard-service est un **BFF** (Backend For Frontend) : il interroge lui-même farm, water, solar,
weather, irrigation et notification, en parallèle, avec le JWT de l'utilisateur, et renvoie un seul résumé.
Le frontend n'appelle donc qu'une API. Sans `farmId`, le backend choisit la ferme de plus petit
identifiant, et il refuse toute ferme qui n'appartient pas à l'utilisateur.

## Le contrat : des sections avec un statut

Chaque section a la forme `{ status, reason, asOf, data }`. Les champs vides ne sont pas envoyés : pour
`NO_DATA` et `UNAVAILABLE`, `data` est absent.

| `status` | Affichage |
|----------|-----------|
| `AVAILABLE` | Valeurs normales, badge « Up to date » |
| `STALE` | Valeurs avec leur date, badge « Outdated » |
| `PARTIAL` | Valeurs reçues, « — » pour les manquantes, badge « Partial » et explication |
| `NO_DATA` | « No data yet. » |
| `UNAVAILABLE` | « This information is unavailable right now. », les autres cartes restent affichées |

Les codes `reason` (par exemple `TANK_NOT_FARM_SCOPED`, `TIMEOUT`, `UNREACHABLE`,
`OLDER_THAN_15_MINUTES`) sont traduits en phrases par `reasonMessages()` (`utils/dashboard.js`). Les
raisons combinées avec `_AND_` sont traduites morceau par morceau, et un code inconnu donne un message
générique, jamais le code brut.

Un bandeau indique combien de sections sont incomplètes ou indisponibles (à partir de `dataAvailability`).

## Composants

| Composant | Rôle |
|-----------|------|
| `components/DashboardCard.jsx` | Carte générique et réutilisable : titre, badge de statut, raison, date (`asOf`), lien rapide. Son contenu est une **fonction** appelée seulement si `data` existe, pour ne jamais lire un champ absent. |
| `components/dashboard/FarmSummaryCard.jsx` | Nom, localisation, surface, nombre de parcelles ; lien vers la ferme |
| `components/dashboard/WaterSummaryCard.jsx` | Niveau (%) avec jauge, alerte si critique, volume, disponible, consommation ; lien vers Water |
| `components/dashboard/SolarSummaryCard.jsx` | Puissance (W), énergie du dernier intervalle (Wh), nombre d'installations ; lien vers Solar |
| `components/dashboard/WeatherSummaryCard.jsx` | Température, ciel, humidité, vent, précipitations, source réelle ; lien vers Weather |
| `components/dashboard/IrrigationSummaryCard.jsx` | Irrigations en cours et programmées, 5 opérations récentes |
| `components/dashboard/AlertsCard.jsx` | 5 alertes récentes, `CRITICAL` mises en avant ; une liste vide est un état normal |
| `pages/Dashboard.jsx` / `.css` | Page, sélecteur de ferme, actualisation, erreurs globales, grille responsive |

Règles suivies :
- **Aucune valeur fictive** : une donnée absente s'affiche « — » ou avec l'état de sa section.
- Les unités solaires viennent du backend (`powerUnit`, `energyUnit`). Pour l'eau (L, L/h) et la météo
  (°C, %, km/h, mm), elles viennent des contrats des services sources.
- Les dates d'irrigation sont des `LocalDateTime` **sans fuseau** : elles sont affichées telles quelles,
  sans conversion.
- L'eau est toujours `PARTIAL` (`TANK_NOT_FARM_SCOPED`) tant que le réservoir n'est pas lié à une ferme :
  la carte l'explique au lieu de présenter la cuve comme celle de la ferme.

## Actualisation, chargement et erreurs

- Bouton « Refresh » et rafraîchissement automatique toutes les 60 secondes (le backend n'a pas de cache).
- TanStack Query n'a pas été ajouté : toutes les pages suivent le même modèle (`useEffect`, clés de
  chargement, drapeau `ignore`), et une dépendance de plus n'apportait rien ici.
- En cas d'erreur, le dernier résumé de la même ferme reste affiché.

| Erreur globale | Affichage |
|----------------|-----------|
| 404 avec une liste de fermes vide | « No farm yet » |
| 404 alors que l'utilisateur a des fermes | « The dashboard is not available right now… » (service introuvable, pas « aucune ferme ») |
| 503 (farm-service indisponible) | « Your farm cannot be identified right now… » |
| 500 et autres | Message du backend |
| 401 / 403 | Client commun (`apiRequest`) |

## Responsive

La grille utilise `repeat(auto-fit, minmax(280px, 1fr))` : trois colonnes sur grand écran, deux sur
tablette, une sur téléphone, sans règle propre au téléphone. jsdom ne calcule pas la mise en page : le
comportement a été vérifié manuellement en largeur téléphone (voir les captures de la PR).

## Tests

| Fichier | Tests | Contenu |
|---------|-------|---------|
| `utils/dashboard.test.js` | 3 | Raisons combinées, donnée ancienne, code inconnu |
| `components/DashboardCard.test.jsx` | 5 | Données, statut et lien ; état vide sans lire `data` ; indisponible ; partiel avec date ; section absente |
| `components/dashboard/DashboardSections.test.jsx` | 7 | Ferme et lien ; eau critique et partielle ; solaire et unités ; météo et champs absents ; irrigation ; alertes vides ; alertes critiques |
| `pages/Dashboard.test.jsx` | 10 | Chargement ; appel de l'API et rendu ; réponse partielle ; 500 ; 503 ; 404 sans ferme ; 404 du service ; actualisation ; choix de la ferme ; liens vers les modules |

## Lancer en local

1. Les services sources : `user-service`, `farm-service`, `water-service`, `solar-service`,
   `weather-service`, `simulation-service` (et, s'ils existent, irrigation 8088 et notification 8086 :
   sinon leurs sections sont simplement « Unavailable »).
2. `dashboard-service` (8089) avec un `.env` contenant le même `JWT_SECRET` que les autres services.
3. `api-gateway` reconstruit (`docker compose up -d --build`) pour avoir la route `/api/dashboard`.
4. `frontend` : `npm run dev`, puis connexion en agriculteur : arrivée directe sur le Dashboard.

## Points ouverts

- `api-gateway/docker-compose.yml` ne transmet pas `DASHBOARD_SERVICE_URL` : dans Docker, le gateway
  utilise `localhost:8089` et ne trouve pas le dashboard. Corrigé localement en ajoutant
  `DASHBOARD_SERVICE_URL: ${DASHBOARD_SERVICE_URL:-http://host.docker.internal:8089}` ; à corriger dans
  le dépôt (responsable du gateway).
- Dates d'irrigation sans fuseau (`LocalDateTime`) dans le contrat AQUA-39.
- Pas encore de lien vers Irrigation (AQUA-78) et Alerts (AQUA-82) : à ajouter avec ces pages.
- Les liens Solar et Weather mènent à des pages qui arrivent avec AQUA-80 et AQUA-81.
