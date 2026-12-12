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
- PostgreSQL (hote) : localhost:5434 (mappé vers le port 5432 dans le conteneur)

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

Erreurs (JSON) : `400` donnees invalides (champ `details` par champ), `401` non authentifie, `403` mauvais role, `404` introuvable, `409` regle metier violee.

## Structure

```
parcel/    Parcel, ParcelRepository, ParcelService, ParcelController, DTO
crop/      ParcelCrop, CropStatus, ParcelCropService, ParcelCropController, DTO
farm/      Farm (entite), FarmRepository, FarmService, FarmController, FarmRequest/Response
security/  JwtService (verification), JwtAuthFilter, SecurityConfig, AuthenticatedUser
common/    GlobalExceptionHandler, ApiError, OpenApiConfig (Swagger)
```

## Variables d'environnement

| Variable | Role |
|---|---|
| `JWT_SECRET` | secret HMAC partage avec le User Service (obligatoire) |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USER`, `DB_PASSWORD` | base PostgreSQL du Farm Service |

## Parcelles (AQUA-17)

| Methode | URL | Description | Succes |
|---|---|---|---|
| POST | `/api/farms/{farmId}/parcels` | Creer une parcelle | 201 |
| GET | `/api/farms/{farmId}/parcels` | Lister les parcelles de l'exploitation | 200 |
| GET | `/api/farms/{farmId}/parcels/{parcelId}` | Consulter | 200 |
| PUT | `/api/farms/{farmId}/parcels/{parcelId}` | Modifier | 200 |
| DELETE | `/api/farms/{farmId}/parcels/{parcelId}` | Supprimer | 204 |

Corps : `{ "name": "P1", "location": "Nord", "areaHectares": 4 }`

Regles : `name` et `location` obligatoires, `areaHectares` > 0 ; la **somme des parcelles ne peut pas depasser
la superficie de l'exploitation** (409). Supprimer une exploitation supprime ses parcelles (cascade en base).

## Cultures des parcelles (AQUA-18)

| Methode | URL | Description | Succes |
|---|---|---|---|
| POST | `/api/farms/{farmId}/parcels/{parcelId}/crops` | Associer une culture | 201 |
| GET | `/api/farms/{farmId}/parcels/{parcelId}/crops` | Lister (historique) | 200 |
| GET | `.../crops/{cropId}` | Consulter | 200 |
| PUT | `.../crops/{cropId}` | Modifier (ex. passer a HARVESTED) | 200 |
| DELETE | `.../crops/{cropId}` | Supprimer l'association | 204 |

Corps : `{ "cropName": "Tomate", "plantingDate": "2026-03-01", "expectedHarvestDate": "2026-07-01", "status": "ACTIVE" }`
(`status` facultatif : ACTIVE par defaut.)

Regles : date de recolte prevue > date de plantation (400) ; **une seule culture ACTIVE par parcelle** (409) —
il faut passer l'ancienne en `HARVESTED` avant d'en associer une autre.

Acces : le proprietaire est verifie a chaque niveau (exploitation > parcelle > culture) ; sinon **404**.
