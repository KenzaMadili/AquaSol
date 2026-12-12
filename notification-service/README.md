# Notification Service (AQUA-40)

Reçoit les **événements d'alerte** publiés par les autres services AquaSol, les enregistre (sans doublon)
et permet à l'agriculteur de les consulter. Port **8086**, base PostgreSQL dédiée (port 5437).

> Ce service n'applique **aucune règle métier** (« l'eau est-elle trop basse ? »). Chaque service producteur
> connaît ses seuils et publie un événement quand il détecte une situation. Le Notification Service valide,
> enregistre et expose.

## Contrat d'événement (à respecter par les services producteurs)

| Élément | Valeur |
|---------|--------|
| Exchange | `alerts.exchange` (topic, durable). Déclaré par le Notification Service au démarrage |
| Routing key | `alert.<service>.<type>`, par exemple `alert.water.WATER_LEVEL_CRITICAL` |
| Queue du service | `notification.alerts` (liée à `alert.#`) |
| Dead-letter | exchange `alerts.dlx`, queue `notification.alerts.dlq` |
| Format | JSON (UTF-8) |

```json
{
  "eventId": "7f0c1e52-3d6b-4a52-9d2c-1b9f4c0a8e11",
  "farmId": 5,
  "sourceService": "water-service",
  "alertType": "WATER_LEVEL_CRITICAL",
  "severity": "CRITICAL",
  "message": "Niveau d'eau critique : 8 % du réservoir",
  "occurredAt": "2026-11-20T10:00:00Z",
  "metadata": { "tankId": "tank-1", "levelPercent": "8" }
}
```

| Champ | Obligatoire | Règle |
|-------|-------------|-------|
| `eventId` | oui | Identifiant **unique de l'événement** (UUID conseillé), 100 caractères max. Un même `eventId` reçu deux fois ne crée **qu'une** alerte |
| `farmId` | oui | Exploitation concernée (entier > 0) |
| `sourceService` | oui | Service émetteur, 100 caractères max |
| `alertType` | oui | Type de règle métier de l'une des catégories eau, irrigation, solaire, météo ou ferme/cultures |
| `severity` | oui | `INFO`, `MEDIUM`, `HIGH`, `WARNING` (compatibilité) ou `CRITICAL` |
| `message` | oui | Texte lisible par l'agriculteur, 500 caractères max |
| `occurredAt` | oui | Date de l'événement, ISO-8601 UTC |
| `metadata` | non | Contexte **non sensible** (20 entrées max, 2000 caractères au total). Jamais de mot de passe, token ou donnée personnelle |

Les champs inconnus sont ignorés (le contrat peut s'enrichir sans casser les producteurs existants).

### Que devient un événement ?

| Situation | Résultat |
|-----------|----------|
| Valide et nouveau | Alerte créée (statut `NEW`, date de création et source enregistrées) |
| Déjà reçu (même `eventId`) | Ignoré, aucune seconde alerte |
| JSON illisible, champ manquant, type ou gravité inconnus | Rejeté **sans remise** : le message part dans `notification.alerts.dlq` |
| Erreur transitoire (ex. base indisponible) | 3 essais (1 s, 2 s), puis `notification.alerts.dlq` |

La dead-letter queue sert à analyser ce qui a été refusé : rien n'est perdu silencieusement, et rien ne tourne en boucle.

## API

| Méthode | Route | Rôle | Description |
|---------|-------|------|-------------|
| GET | `/api/alerts` | AGRICULTEUR | Alertes de **ses** exploitations, les plus récentes d'abord |
| PATCH | `/api/alerts/{id}/status` | AGRICULTEUR | Modifie le statut d'une alerte de ses fermes (`NEW`/`READ`) |

Paramètres facultatifs : `farmId` (doit appartenir à l'utilisateur), `severity` (`INFO`/`MEDIUM`/`HIGH`/`WARNING`/`CRITICAL`),
`status` (`NEW`/`READ`), `page` (défaut 0), `size` (défaut 20, max 100). Le filtre `farmId` permet au Dashboard
d'afficher les alertes de la ferme sélectionnée plutôt que de mélanger les fermes du même utilisateur.

```json
{
  "items": [
    { "id": 12, "farmId": 5, "sourceService": "water-service", "alertType": "WATER_LEVEL_CRITICAL",
      "severity": "CRITICAL", "message": "Niveau d'eau critique : 8 % du réservoir",
      "createdAt": "2026-11-20T10:00:02Z", "status": "NEW" }
  ],
  "page": 0, "size": 20, "totalElements": 1, "totalPages": 1
}
```

Codes : `200`, `400` (paramètre invalide), `401` (token absent ou invalide), `403` (rôle non autorisé),
`503` (Farm Service injoignable). Il n'existe **aucune route de création** : les alertes ne naissent que des événements.

**Sécurité** : le service ne fait jamais confiance à un `farmId` fourni par le client. Il demande au Farm Service
`GET /api/farms` avec le JWT de l'utilisateur et ne renvoie que les alertes de ces exploitations.
Swagger UI : http://localhost:8086/swagger-ui.html

## Lancer en local

1. Lancer d'abord le **Simulation Service** (il fournit RabbitMQ sur 5672 / 15672) et le **Farm Service** (8082).
2. Copier `.env.example` vers `.env` et renseigner `DB_PASSWORD` et `JWT_SECRET` (le même que le User Service).
3. `docker compose up -d --build`

## Règles automatiques disponibles

Les producteurs publient les alertes vers `alerts.exchange`; le Notification Service les persiste et déduplique par `eventId`.
Les seuils sont configurables dans les fichiers Compose (`.env`) et leurs valeurs par défaut conviennent à la démonstration locale.

| Catégorie | Règles actuellement produites | Déclenchement / seuil par défaut |
|---|---|---|
| Eau | niveau bas, niveau critique, réserve de sécurité, consommation anormale, capteur sans réponse, consommation d'irrigation excessive | passage sous 20 % / 10 % / réserve configurée; consommation > 300 L/h; capteur muet 15 min; consommation irrigation > 1,5 × débit prévu (10 L/min) |
| Irrigation | démarrage manuel ou programmé échoué, arrêt anormal confirmé, quantité d'eau insuffisante pour une durée planifiée, opération terminée | événements métier confirmés; quantité calculée avec 10 L/min et comparée à l'eau disponible; fin normale = `INFO` |
| Solaire | production faible ou nulle en journée, mesures absentes ou obsolètes | mesure absente 15 min; mesure périmée après 5 min; plage solaire locale 07 h–18 h; production faible par défaut sous 500 W |
| Météo | chaleur, gel, fortes pluies, vent fort, prévision sèche | 40 °C, 0 °C, 20 mm, 50 km/h; sécheresse si 3 jours consécutifs sous 1 mm/jour |
| Ferme et cultures | récolte proche, récolte arrivée, parcelle sans culture active, surface disponible insuffisante | horizon récolte de 7 jours; surface restante sous 1 ha; vérification toutes les 30 min |

Les alertes météo sont évaluées quand le Weather Service sert les conditions ou les prévisions demandées par l'application. Les alertes d'eau sont évaluées à chaque nouvelle mesure et périodiquement pour la fraîcheur du capteur; le solaire et les cultures sont évalués périodiquement. Les règles de seuil « faiblesse solaire » et « surface insuffisante » sont des valeurs de démonstration configurables, à valider avant un usage agricole réel.

## Tester sans service producteur

1. Ouvrir http://localhost:15672 (guest / guest), onglet **Exchanges**, puis `alerts.exchange` (créé au démarrage du service).
2. **Publish message** : *Routing key* `alert.water.WATER_LEVEL_CRITICAL`, *Payload* = le JSON ci-dessus
   (changez `eventId` à chaque nouvel essai ; mettez un `farmId` qui appartient à votre utilisateur).
3. Se connecter (`POST /api/auth/login`), puis `GET /api/alerts` avec le token.
4. Republier le même `eventId` : toujours une seule alerte. Publier un `alertType` inconnu : le message apparaît
   dans la queue `notification.alerts.dlq`.

## Tests

`mvn -B verify` : tests unitaires (création, doublon, événement invalide, type et gravité inconnus), test du listener,
test d'intégration événement → base (H2, sans RabbitMQ) et tests de l'API (401, 403, isolation par exploitation,
filtres, pagination, Farm Service indisponible).

## Points à valider avec l'équipe

- Les seuils par défaut et l'horaire solaire sont destinés à la démonstration locale; l'équipe doit les valider selon la pompe, le réservoir, l'installation et les cultures.
- Les alertes de sécheresse utilisent une approximation à partir de la prévision sans pluie; elles ne constituent pas un diagnostic agronomique.
- Les alertes basées sur l'humidité du sol ne sont pas incluses ici, car le modèle actuel ne relie pas encore la mesure à une ferme/parcelle de façon suffisante pour générer une alerte sûre.
- **Admin** : pas d'accès aux alertes pour l'instant (il n'a pas d'exploitation côté Farm Service).
- **Statuts** : l'API permet maintenant de marquer une alerte `READ` et de la remettre à `NEW`, après contrôle de propriété.
- **Détail d'une alerte** (`GET /api/alerts/{id}`) : AQUA-41.
- **Passerelle** : ajouter la route `/api/alerts/**` vers `:8086` dans `api-gateway` une fois ce service fusionné.
