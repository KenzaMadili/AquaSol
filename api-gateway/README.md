# API Gateway - AquaSol (AQUA-128)

Point d'entree **unique** du frontend. Il redirige chaque requete `/api/...` vers le bon microservice,
transmet le JWT et renvoie des erreurs uniformes. Il **ne contient aucune logique metier** et
**ne remplace pas la securite des services** : chacun re-verifie le token et reste seul responsable des droits.

- Spring Boot **4.1.1**, Java **17**, Spring Cloud **2025.1.3** (Gateway Server **WebMVC**)
- Port **8080**, aucune base de donnees

```
Frontend (5173) --> API Gateway (8080) --+--> User Service  (8081)  /api/auth/**  /api/users/**
                                         +--> Farm Service  (8082)  /api/farms/**
                                         +--> Water Service (8083)  /api/water/**
                                         +--> Solar Service (8085)  /api/solar/**
                                         +--> Weather Service (8084) /api/weather/**
                                         +--> Irrigation Service (8088) /api/irrigation/**
                                         +--> Dashboard Service (8089) /api/dashboard/**
```
Diagramme detaille : [docs/routing.md](docs/routing.md).

## Routes

| Chemin | Service cible | Acces a la Gateway |
|---|---|---|
| `POST /api/auth/login` | User Service | **public** |
| `/api/auth/**` (autres), `/api/users/**` | User Service | JWT valide exige |
| `/api/farms/**` | Farm Service | JWT valide exige |
| `/api/water/**` | Water Service | JWT valide exige |
| `/api/solar/**` | Solar Service | JWT valide exige |
| `/api/weather/**` | Weather Service | JWT valide exige |
| `/api/irrigation/**`, `/api/irrigations/**` | Irrigation Service | JWT valide exige |
| `/api/dashboard` et `/api/dashboard/**` | Dashboard Service | JWT valide exige |
| `/actuator/health` | Gateway | public |
| toute autre adresse | - | 404 JSON controle |

Seuls les services qui **existent vraiment** sont routes. Le Dashboard BFF lit les alertes directement depuis
Notification Service; le frontend n'a pas encore de route `/api/alerts/**` via la Gateway.
Le Simulation Service n'est volontairement **pas** expose (il est interne).

## Securite : qui controle quoi

| Niveau | Controle |
|---|---|
| Gateway | Un JWT **valide** (signature, expiration) est exige sur `/api/**`, sinon `401` JSON. Rien d'autre. |
| Chaque service | Re-verifie le JWT, controle le role (AGRICULTEUR / ADMIN) et le proprietaire de la ressource (403 / 404). |

Le header `Authorization` est transmis **tel quel** aux services.

## Erreurs

Format JSON : `{ "timestamp", "status", "error", "message", "details", "requestId" }`.

| Cas | Code | Produit par |
|---|---|---|
| Token absent, invalide, expire | 401 | Gateway |
| Route inconnue | 404 | Gateway |
| Service injoignable | 503 | Gateway |
| Service trop lent (> `read-timeout`) | 504 | Gateway |
| Erreur metier d'un service (400, 403, 404, 409...) | inchangee | **Service** (la Gateway ne la modifie pas) |

## Correlation de requetes
Chaque reponse contient `X-Request-Id`. Si le client en envoie un (lettres, chiffres, `_ . -`, 64 caracteres max),
il est conserve ; sinon la Gateway en genere un. Il est transmis au service cible : utile pour suivre une requete
dans les logs.

## CORS
Seules les origines de `CORS_ALLOWED_ORIGINS` (par defaut `http://localhost:5173`, le frontend Vite) peuvent appeler
la Gateway depuis un navigateur. Plusieurs origines : separees par des virgules.

## Lancer en local

1. Lancer les services voulus avec leur propre `docker compose` (User 8081, Farm 8082, Water 8083, ports publies).
2. Ici :

```bash
cp .env.example .env     # remplir JWT_SECRET (le meme que celui du User Service)
docker compose up --build
```

Verification : http://localhost:8080/actuator/health puis, par exemple (token d'agriculteur) :

```bash
curl -H "Authorization: Bearer <token>" http://localhost:8080/api/farms
curl -X POST http://localhost:8080/api/auth/login -H "Content-Type: application/json" -d "{\"email\":\"...\",\"password\":\"...\"}"
```

Tests (aucun service ni secret necessaires : de faux services sont demarres par les tests) :

```bash
mvn test
```

## Variables d'environnement

| Variable | Role | Defaut |
|---|---|---|
| `JWT_SECRET` | secret HMAC partage avec le User Service (obligatoire) | - |
| `CORS_ALLOWED_ORIGINS` | origines du frontend autorisees | `http://localhost:5173` |
| `USER_SERVICE_URL` | adresse du User Service | `http://localhost:8081` (`host.docker.internal` dans Docker) |
| `FARM_SERVICE_URL` | adresse du Farm Service | `http://localhost:8082` |
| `WATER_SERVICE_URL` | adresse du Water Service | `http://localhost:8083` |
| `SOLAR_SERVICE_URL` | adresse du Solar Service | `http://localhost:8085` |
| `WEATHER_SERVICE_URL` | adresse du Weather Service | `http://localhost:8084` |

Timeouts (`application.yml`) : `spring.http.client.connect-timeout` (3 s) et `read-timeout` (15 s).

## Brancher le frontend sur la Gateway
Le frontend appelle deja `/api/...` et c'est le proxy de Vite (`frontend/vite.config.js`) qui redirige.
Il suffit de remplacer la cible `http://localhost:8081` par la Gateway, lue dans l'environnement :

```js
// vite.config.js (extrait)
import { defineConfig, loadEnv } from 'vite'

export default defineConfig(({ mode }) => {
  const env = loadEnv(mode, process.cwd(), '')
  return {
    // ... plugins existants ...
    server: {
      proxy: {
        '/api': { target: env.VITE_GATEWAY_URL || 'http://localhost:8080', changeOrigin: true },
      },
    },
  }
})
```
Ajouter `VITE_GATEWAY_URL=http://localhost:8080` dans `frontend/.env.local` (non commite). Plus aucune URL de microservice dans le frontend.

## Structure

```
common/    RequestIdFilter (X-Request-Id), GlobalExceptionHandler (404 / 503 / 504), ApiError
security/  SecurityConfig (routes publiques / protegees, CORS), JwtService, JwtAuthFilter, JsonAuthenticationEntryPoint
resources/ application.yml (routes, timeouts, CORS)
```

## Ports internes : bonne pratique
En local, les services publient leurs ports (8081-8083) pour le developpement. Pour une demonstration ou un
deploiement, l'objectif est de ne publier **que** le port 8080 de la Gateway et de laisser les services sur un reseau Docker
prive (a faire quand tous les services seront dans un docker-compose commun).

## Limites connues
- Pas de limitation de debit (rate limiting) ni de circuit breaker.
- Les routes sont declarees a la main ; pas de decouverte automatique de services.
