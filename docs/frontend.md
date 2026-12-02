# Frontend AquaSol

Interface web d'AquaSol : React 19 + Vite, React Router, Recharts, tests avec Vitest, React Testing Library et MSW.
Dossier : `frontend/`.

## Lancer en local

1. Démarrer les services nécessaires (chacun avec son fichier `.env`, jamais commité), avec `docker compose up -d`
   dans leur dossier. Tous doivent utiliser **exactement le même `JWT_SECRET`** que le User Service. La gateway
   valide le JWT à l'entrée, puis le Water Service le valide à nouveau; un secret différent au Water Service
   produit un 401 vide sur les endpoints protégés.

   | Service | Port | Nécessaire pour |
   |---------|------|-----------------|
   | API Gateway (`api-gateway/`) | 8080 | Toutes les pages : le frontend ne parle qu'à elle |
   | User Service (`user-service/`) | 8081 | Connexion, profil |
   | Farm Service (`farm-service/`) | 8082 | Exploitations et parcelles |
   | Water Service (`water-service/`) | 8083 | Page Water |
   | Simulation Service + RabbitMQ (`simulation-service/`) | 8087, 5672 | Mesures d'eau (à lancer avant le Water Service) |
2. Dans `frontend/` :

   ```
   npm install
   npm run dev
   ```

3. Ouvrir http://localhost:5173

Le serveur de développement de Vite redirige toutes les requêtes `/api/...` vers l'API Gateway
(port 8080, réglable avec `VITE_GATEWAY_URL` dans `frontend/.env.local`), qui les route vers le bon service.
Le navigateur ne parle qu'à une seule adresse : pas de problème de CORS.

| Commande | Rôle |
|----------|------|
| `npm run dev` | Serveur de développement |
| `npm run lint` | Analyse du code (oxlint) |
| `npm test` | Lance tous les tests une fois |
| `npm run test:watch` | Relance les tests à chaque modification |
| `npm run build` | Version de production dans `dist/` |

## Structure

```
src/
├── App.jsx                     Routes de l'application
├── components/
│   ├── AppLayout.jsx / .css    En-tête, navigation et fond communs aux pages connectées
│   ├── ProtectedRoute.jsx      Bloque les pages protégées sans token valide
│   ├── ProfileForm.jsx         Formulaire prénom / nom
│   ├── PasswordForm.jsx        Formulaire de changement de mot de passe
│   ├── ParcelForm.jsx          Formulaire d'ajout / modification d'une parcelle
│   ├── ParcelCrops.jsx         Cultures d'une parcelle
│   ├── ConfirmDialog.jsx       Boîte de confirmation (suppression)
│   ├── WaterLevelCard.jsx      Niveau du réservoir, jauge, seuil critique
│   ├── WaterAvailabilityCard.jsx  Eau disponible et consommation
│   ├── WaterConsumptionChart.jsx  Graphique de consommation (Recharts)
│   └── WaterHistory.jsx        Tableau de l'historique des mesures
├── pages/
│   ├── Login.jsx / .css        Connexion
│   ├── Profile.jsx / .css      Mon profil
│   ├── Farms.jsx / .css        Liste des exploitations
│   ├── FarmDetails.jsx / .css  Détail d'une exploitation, ses parcelles et leurs cultures
│   └── WaterManagement.jsx / .css  Gestion de l'eau (chargée à la demande)
├── services/
│   ├── api.js                  Client HTTP commun (apiRequest, ApiError) et appels au User Service
│   ├── auth.js                 Gestion de la session (token)
│   ├── farmApi.js              Appels « exploitations » du Farm Service
│   ├── parcelApi.js            Appels « parcelles » et « cultures » du Farm Service
│   └── waterApi.js             Appels du Water Service
├── utils/
│   └── format.js               Mise en forme des superficies, volumes, débits, pourcentages et dates
└── test/                       Configuration des tests, serveur MSW, outils
```

Règles :
- les composants n'appellent jamais `fetch` directement : tous les appels passent par `apiRequest` ;
- seul `services/auth.js` lit ou écrit le token ;
- les identifiants insérés dans une adresse sont encodés avec `encodeURIComponent`, et les paramètres
  de requête sont construits avec `URLSearchParams`.

## Routes

| Adresse | Accès | Page |
|---------|-------|------|
| `/login` | Public | Connexion. Un utilisateur déjà connecté est renvoyé vers `/profile` |
| `/profile` | Connecté | Mon profil |
| `/farms` | Connecté (agriculteur) | Mes exploitations |
| `/farms/:farmId` | Connecté (agriculteur) | Détail d'une exploitation |
| `/water` | Connecté (agriculteur, administrateur) | Gestion de l'eau |
| toute autre adresse | — | Redirigée vers `/profile` (puis vers `/login` si non connecté) |

Les pages connectées s'affichent dans `AppLayout`. Pour ajouter une page protégée, la déclarer dans `App.jsx`
à l'intérieur de `<Route element={<AppLayout />}>`.

Le lien « My farms » n'est affiché que pour le rôle `AGRICULTEUR`. C'est un confort d'affichage :
la protection réelle est faite par le Farm Service, qui répond 403 à un administrateur.
Le lien « Water » est affiché pour tous les rôles : le Water Service autorise les deux en lecture.

La page Water est chargée **à la demande** (`React.lazy`) : Recharts reste hors du fichier principal et n'est
téléchargé que par les utilisateurs qui ouvrent cette page.

## Authentification

1. La page de connexion appelle `POST /api/auth/login` et reçoit `{ token, role }`.
2. Le token et le rôle sont enregistrés dans le `localStorage` (`auth.saveSession`).
3. `ProtectedRoute` vérifie qu'un token existe et que sa date d'expiration (`exp`) n'est pas dépassée.
4. Chaque appel protégé passe par `apiRequest`, qui ajoute l'en-tête `Authorization: Bearer <token>`.

Le frontend lit le contenu du token pour connaître sa date d'expiration, mais **ne vérifie pas sa signature** :
cela demanderait le `JWT_SECRET`, qui ne doit jamais se trouver dans le code du navigateur.
La vérification reste au backend, à chaque requête.

## Gestion des erreurs (`apiRequest`)

Toute erreur est une `ApiError`, qui porte `message`, `status` (code HTTP) et `details` (erreurs par champ).

| Cas | Comportement |
|-----|--------------|
| Serveur injoignable | Message « Unable to reach the server », `status` 0 |
| 401 | Session effacée, retour vers `/login?expired=1` (« Your session has expired ») |
| 403 | Message « You do not have permission to perform this action » |
| 400 avec `details` | Chaque erreur est affichée sous le champ concerné du formulaire |
| Autres (404, 409, 5xx) | `message` renvoyé par le backend |

Exemple : un mauvais mot de passe actuel renvoie un 400, l'utilisateur reste connecté.

## Page « My Profile »

| Fonction | Endpoint | Règles côté interface |
|----------|----------|-----------------------|
| Afficher le profil | `GET /api/users/me` | États de chargement et d'erreur |
| Modifier prénom et nom | `PUT /api/users/me` | Champs non vides (espaces retirés), bouton désactivé tant que rien ne change |
| Changer le mot de passe | `PUT /api/users/me/password` | Tous les champs remplis, au moins 8 caractères, confirmation identique, différent de l'actuel |

## Pages « Farms & Parcels » (AQUA-75)

| Fonction | Endpoint |
|----------|----------|
| Lister mes exploitations | `GET /api/farms` |
| Consulter une exploitation | `GET /api/farms/{farmId}` |
| Lister les parcelles | `GET /api/farms/{farmId}/parcels` |
| Ajouter une parcelle | `POST /api/farms/{farmId}/parcels` |
| Modifier une parcelle | `PUT /api/farms/{farmId}/parcels/{parcelId}` |
| Supprimer une parcelle | `DELETE /api/farms/{farmId}/parcels/{parcelId}` |
| Cultures d'une parcelle | `GET /api/farms/{farmId}/parcels/{parcelId}/crops` |

La page ne crée, ne modifie ni ne supprime d'exploitation : ce n'est pas dans le périmètre d'AQUA-75.

Comportement :
- la page de détail affiche la superficie totale, utilisée par les parcelles et disponible ;
- le formulaire de parcelle reprend les règles de `ParcelRequest` : nom obligatoire (100 caractères max),
  localisation obligatoire (255 max), superficie positive avec 2 décimales au plus ; la virgule est acceptée ;
- il refuse aussi une superficie supérieure à la superficie disponible (le backend répondrait 409) ;
  en modification, la superficie de la parcelle elle-même redevient disponible ;
- « Add parcel » est désactivé quand toute la superficie est utilisée ;
- la suppression passe par une boîte de confirmation (focus sur « Cancel », touche Échap pour fermer) ;
- les cultures sont chargées parcelle par parcelle : culture active (`ACTIVE`) et historique (`HARVESTED`) ;
  si elles ne se chargent pas, seule la parcelle concernée affiche « Crops unavailable » ;
- une exploitation inexistante ou appartenant à un autre utilisateur affiche le même message (404).

## Page « Water Management » (AQUA-79)

| Fonction | Endpoint | Réponse (Water Service) |
|----------|----------|-------------------------|
| Niveau actuel | `GET /api/water/level` | `WaterLevelResponse` : `tankId`, `timestamp`, `capacityLiters`, `levelLiters`, `levelPercent`, `criticalLevelPercent`, `belowCriticalLevel` |
| Disponibilité et consommation | `GET /api/water/availability` | `WaterAvailabilityResponse` : `availableLiters`, `consumptionLitersPerHour`, `consumedLitersLast24h`, `windowStart` |
| Historique | `GET /api/water/history?from=&limit=` | `WaterHistoryResponse` : `count`, `totalInPeriod`, `sampled`, `points` (`WaterPoint`) |

Comportement :
- **aucun calcul dans l'interface** : la consommation des 24 h, le seuil critique et l'échantillonnage viennent
  du backend ; la page les affiche tels quels ;
- **unités** : elles suivent les noms des champs du backend (`...Liters` → L, `...Percent` → %,
  `...LitersPerHour` → L/h) ;
- **seuil critique** : le trait sur la jauge vient de `criticalLevelPercent` ; l'alerte rouge s'affiche
  uniquement quand le backend renvoie `belowCriticalLevel: true` (strictement sous le seuil) ;
- **filtre de période** (15 min, 1 h, 6 h, 24 h) : la période est comptée **depuis la dernière mesure**
  (temps de la simulation), comme le fait le backend, et non depuis l'heure de l'ordinateur ;
  la page demande `limit=1000`, le maximum accepté ;
- **historique échantillonné** : quand `sampled` vaut `true`, la page l'indique
  (« 1,000 of 17,280 measurements shown, evenly spread over the period ») ;
- **graphique** : consommation (L/h) dans le temps ; le tableau en dessous contient les mêmes données
  (accessible aux lecteurs d'écran), 20 lignes à la fois, les plus récentes en premier ;
- **actualisation** : bouton « Refresh » ; l'historique se recharge quand une nouvelle mesure est arrivée
  ou quand la période change ;
- **données manquantes** : toute valeur absente s'affiche « — » ; un 404 du Water Service (aucune mesure reçue)
  affiche l'état vide ; une mesure qui avait déjà plus de 5 minutes au chargement affiche « Data may be outdated ».

Limites :
- **pas de filtre par réservoir** : le Water Service ne gère qu'un réservoir pour la plateforme et n'expose pas
  de liste des réservoirs ; la page affiche son identifiant ;
- le Water Service n'est rattaché à aucune exploitation (non défini par le cahier des charges).

## Sécurité

- **Pas d'IDOR** : le profil appelle uniquement `/users/me`. Pour les exploitations, le Farm Service prend
  toujours le propriétaire dans le token et répond 404 pour une ressource d'un autre utilisateur.
- **Aucun secret dans le frontend** : tout ce qui est dans `src/` est lisible par n'importe quel visiteur.
  Les fichiers `.env` sont exclus par le `.gitignore`.
- **Pas de données de session dans la console.**
- **Limite connue** : le token est stocké dans le `localStorage`. Un script injecté dans la page (faille XSS)
  pourrait le lire. L'alternative est un cookie `HttpOnly`, qui demande des changements côté backend.

## Tests

`npm test` lance les tests unitaires et d'intégration, sans backend.

- **Tests unitaires** : les composants sont testés seuls, les appels à l'API étant remplacés par des fonctions
  simulées (`vi.mock`).
- **Tests d'intégration** : les pages sont testées avec leurs vrais appels jusqu'à `fetch` ; **MSW** intercepte
  les requêtes et joue le rôle du backend (`src/test/server.js`). Une requête non prévue fait échouer le test.

| Fichier | Tests | Ce qui est vérifié |
|---------|-------|--------------------|
| `services/auth.test.js` | 5 | Token absent, valide, expiré ou mal formé ; déconnexion |
| `services/api.test.js` | 6 | En-tête `Authorization` ; 401 → déconnexion ; 403 ; serveur injoignable ; `status` et `details` des erreurs |
| `components/ProtectedRoute.test.jsx` | 3 | Redirection sans token ou avec token expiré ; accès avec token valide |
| `components/ParcelForm.test.jsx` | 7 | Champs vides, superficie invalide ou trop grande ; création, modification ; erreurs du backend par champ |
| `components/ConfirmDialog.test.jsx` | 4 | Focus sur « Cancel », confirmation, touche Échap, état de suppression en cours |
| `pages/Profile.test.jsx` | 11 | Chargement, affichage, erreur ; modification du nom ; changement de mot de passe |
| `pages/Farms.test.jsx` | 5 | Liste, liste vide, erreur du backend, 403, 401 |
| `pages/FarmDetails.test.jsx` | 9 | Exploitation, résumé, parcelles et cultures ; liste vide ; 404 ; création, refus 409, modification, suppression avec et sans confirmation, échec de suppression |
| `utils/format.test.js` | 5 | Unités (L, %, L/h), valeurs absentes ou invalides, secondes |
| `components/WaterLevelCard.test.jsx` | 6 | Niveau et unités, alerte critique du backend, absence d'alerte non signalée, données anciennes, valeurs absentes |
| `components/WaterConsumptionChart.test.jsx` | 2 | Graphique titré, courbe dessinée à partir des points |
| `pages/WaterManagement.test.jsx` | 7 | Niveau, disponibilité, graphique et historique ; paramètres `from` / `limit` selon la période ; actualisation ; état vide (404) ; erreur ; période sans mesure ; historique échantillonné |

Total : 70 tests.

Recharts : comme le faux navigateur des tests (jsdom) ne mesure pas les éléments, `src/test/setup.js` remplace
`ResponsiveContainer` par une taille fixe, uniquement dans les tests.

## Test de bout en bout

Les pages des exploitations nécessitent un compte **agriculteur** : un administrateur reçoit 403.

1. Lancer User Service, Farm Service et API Gateway avec le même `JWT_SECRET`.
2. Avec un token administrateur, créer un compte via `POST /api/users`
   (`{ email, password, firstName, lastName, role: "AGRICULTEUR" }`).
3. Avec le token de cet agriculteur, créer une exploitation via `POST /api/farms`
   (`{ name, location, areaHectares }`), puisque l'interface ne permet pas d'en créer.
4. Se connecter avec ce compte : ajouter, modifier et supprimer des parcelles, puis recharger la page
   pour vérifier qu'elles sont bien enregistrées.

Pour la page Water : lancer d'abord le Simulation Service (il démarre aussi RabbitMQ et publie une mesure
d'eau toutes les 5 s), puis le Water Service et la gateway. La page affiche les mesures dès que le Water Service
en a reçu.

## Intégration continue

Le workflow `.github/workflows/frontend-ci.yml` s'exécute à chaque Pull Request qui modifie `frontend/`
et à chaque push sur `develop` ou `main` : `npm ci`, `npm run lint`, `npm test`, `npm run build`.
Une seule étape en échec rend le pipeline rouge.

## Points ouverts

- Langue : l'interface est en anglais, les messages d'erreur du backend en français. À harmoniser.
- Les styles de formulaire et de boutons communs (`form-row`, `form-field`, `primary-button`, `secondary-button`)
  sont définis dans `Profile.css` et `FarmDetails.css` ; ils pourraient être déplacés dans un fichier partagé.
- Water Service : la durée de la période d'historique n'est pas bornée (une période très longue fait lire toute
  la table) ; la documentation Swagger est accessible à tous. À traiter côté backend.
