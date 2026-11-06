# Farm Service - AquaSol (AQUA-16 : Manage farm)

Microservice de gestion des **exploitations** d'un agriculteur (CRUD).
Il possede sa propre base PostgreSQL et valide lui-meme le JWT emis par le User Service.

## Lancer en local

```bash
cp .env.example .env        # puis remplir DB_PASSWORD et JWT_SECRET (secret fourni par Kenza)
docker compose up --build
```

- API : http://localhost:8082/api/farms
- Swagger UI : http://localhost:8082/swagger-ui.html (bouton **Authorize** -> coller le token)
- Sante : http://localhost:8082/actuator/health
- PostgreSQL (hote) : localhost:5433

Tests (aucun secret ni base necessaires, H2 en memoire) :

```bash
mvn test
```

## Securite

- Header : `Authorization: Bearer <token>` (token emis par le User Service).
- Verification : HMAC avec `JWT_SECRET` (algorithme lu dans l'en-tete du token).
- Claims utilises : `sub` (id utilisateur numerique -> `ownerId`), `email`, `role` (`ADMIN` ou `AGRICULTEUR`).
- Seul le role **AGRICULTEUR** accede a `/api/farms/**` (ADMIN -> 403, pas de token / token invalide -> 401).
- Le proprietaire est **toujours** pris dans le token, jamais dans le corps de la requete.
- Une exploitation d'un autre utilisateur repond **404** (comme si elle n'existait pas).

## API

| Methode | URL | Description | Succes |
|---|---|---|---|
| POST | `/api/farms` | Creer une exploitation | 201 |
| GET | `/api/farms` | Lister MES exploitations | 200 |
| GET | `/api/farms/{id}` | Consulter | 200 |
| PUT | `/api/farms/{id}` | Modifier | 200 |
| DELETE | `/api/farms/{id}` | Supprimer | 204 |

Corps (POST / PUT) :

```json
{ "name": "Ferme Nord", "location": "Marrakech", "areaHectares": 12.5 }
```

Reponse :

```json
{
  "id": 1, "name": "Ferme Nord", "location": "Marrakech", "areaHectares": 12.5,
  "ownerId": 1, "createdAt": "2026-11-05T10:00:00Z", "updatedAt": "2026-11-05T10:00:00Z"
}
```

Validations : `name` obligatoire (max 100), `location` obligatoire (max 255), `areaHectares` > 0 (2 decimales max).

Erreurs (JSON) : `400` donnees invalides (champ `details` par champ), `401` non authentifie, `403` mauvais role, `404` introuvable.

## Structure

```
farm/      Farm (entite), FarmRepository, FarmService, FarmController, FarmRequest/Response
security/  JwtService (verification), JwtAuthFilter, SecurityConfig, AuthenticatedUser
common/    GlobalExceptionHandler, ApiError, OpenApiConfig (Swagger)
```

## Variables d'environnement

| Variable | Role |
|---|---|
| `JWT_SECRET` | secret HMAC partage avec le User Service (obligatoire) |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | base PostgreSQL du Farm Service |

## Pour la suite (AQUA-17 / AQUA-18)

Les parcelles referenceront l'`id` de `Farm` (meme service, meme base). Penser a verifier la propriete
de l'exploitation avant toute operation sur une parcelle.
