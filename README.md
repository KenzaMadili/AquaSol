# AquaSol

Plateforme de gestion agricole intelligente, basée sur une architecture **microservices**, une chaîne **DevSecOps** et la méthode **Agile (Scrum)**.

Projet réalisé à l'École Nationale des Sciences Appliquées de Marrakech (ENSA Marrakech).

## Présentation

AquaSol permet à un agriculteur de piloter son exploitation de façon centralisée : suivi de l'eau disponible, de la production solaire et de la météo, pilotage de l'irrigation, et recommandations automatisées (choix de culture selon l'analyse du sol, moment optimal d'irrigation selon les ressources disponibles).

Les données de capteurs (eau, énergie solaire, humidité du sol, météo) sont **simulées** en l'absence de capteurs physiques.

## Acteurs

| Rôle | Description |
|------|-------------|
| Agriculteur | Gère son exploitation, ses parcelles, ses cultures et son irrigation |
| Administrateur | Gère les comptes, les rôles et les paramètres de la plateforme |

## Architecture

Chaque microservice possède son propre code, sa propre base PostgreSQL et son propre pipeline. Les services communiquent en REST/JSON, et les données simulées sont diffusées par événements (RabbitMQ).

| Microservice | Responsabilité | Statut |
|--------------|----------------|--------|
| `user-service` | Comptes, authentification (JWT), rôles | Terminé |
| `farm-service` | Exploitation, parcelles, cultures | À faire |
| `soil-service` | Analyses de sol, humidité simulée | À faire |
| `water-service` | Niveau d'eau, consommation, historique | À faire |
| `solar-service` | Production, disponibilité et historique solaire (AQUA-22/23/24) | En cours |
| `weather-service` | Intégration météo externe et contrats internes (AQUA-44) | En cours |
| `irrigation-service` | Pilotage de la pompe, programmation | À faire |
| `irrigation-recommendation-service` | Recommandation d'irrigation | À faire |
| `crop-recommendation-service` | Recommandation de culture | À faire |
| `notification-service` | Alertes | À faire |
| `simulation-service` | Génération des données simulées | À faire |
| `dashboard` (BFF) | Agrégation pour l'interface | À faire |

## Technologies

| Domaine | Technologie |
|---------|-------------|
| Backend | Java 17, Spring Boot |
| Base de données | PostgreSQL (une instance par microservice) |
| Communication | REST (JSON), RabbitMQ |
| Conteneurisation | Docker, Docker Compose |
| CI/CD | GitHub Actions (build, tests, scans de sécurité) |
| Frontend | React, Tailwind CSS, Framer Motion |
| Gestion de projet | Scrum, Jira |

## Structure du dépôt

```
AquaSol/
├── user-service/        # un dossier par microservice
├── farm-service/        # (à venir)
├── ...
├── .github/workflows/   # un pipeline CI par microservice
└── README.md
```

## Organisation Git

| Branche | Rôle |
|---------|------|
| `main` | Code stable, versions validées à la fin de chaque sprint |
| `develop` | Intégration des fonctionnalités terminées |
| `feature/<tâche>` | Une branche par tâche, créée depuis `develop` |

Règles : personne ne pousse directement sur `main` ni sur `develop`. Tout passe par une **Pull Request**, relue par au moins un autre membre, avec une CI au vert.

Convention des messages de commit : `feat(...)`, `fix(...)`, `test(...)`, `docs(...)`, `ci(...)`.

Pour commencer une tâche :

```bash
git checkout develop
git pull
git checkout -b feature/nom-de-la-tache
```

## Lancer toute la plateforme

Prérequis : Docker Desktop avec Docker Compose.

1. À la racine du dépôt, copiez `.env.example` vers `.env` puis renseignez les mots de passe, un secret JWT aléatoire d'au moins 32 caractères, l'identifiant d'une ferme existante et une clé WeatherAPI.
2. Lancez toute la plateforme avec `docker compose up --build`.
3. L'API Gateway est disponible sur `http://localhost:8080`. RabbitMQ Management est disponible sur `http://localhost:15672`.

La commande démarre les 10 services applicatifs, leurs six bases PostgreSQL et RabbitMQ. Utilisez `docker compose down` pour arrêter la plateforme. Les données restent dans les volumes Docker; ajoutez `-v` à `down` seulement si vous souhaitez aussi les effacer.

Chaque service garde son propre `docker-compose.yml` pour un lancement isolé. La configuration à la racine est destinée au démarrage complet de la plateforme.

Le frontend n'a pas encore de Dockerfile; démarrez-le séparément avec `cd frontend`, `npm install`, puis `npm run dev` si vous souhaitez aussi lancer l'interface web.

Lancer les tests unitaires : `./mvnw test -Dtest="AuthServiceTest,UserServiceTest"`

## Sécurité

- Authentification obligatoire pour tout accès (hors login).
- Mots de passe hachés (BCrypt).
- Tokens JWT signés, validés indépendamment par chaque microservice.
- Aucun secret dans le dépôt : les valeurs sensibles viennent de variables d'environnement.
- Scans automatiques en CI (recherche de secrets, analyse des dépendances).

## Équipe

- Asseknour Sana
- Chatbaoui Hajar
- Madili Kenza
- Moussaddak Noha
- Mugisha Ella Vanessa

## Documents

Le cahier des charges complet (périmètre, exigences fonctionnelles et non fonctionnelles, sprints) est disponible auprès de l'équipe. Les diagrammes (cas d'utilisation, séquence, déploiement, classes) seront ajoutés dans un dossier `docs/`.
