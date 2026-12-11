# Déploiement de production et monitoring

## Ce que contiennent les fichiers
| Fichier | Rôle |
|---|---|
| `compose.yaml` | la plateforme complète (existe déjà) |
| `compose.prod.yaml` | surcharge de production : images GHCR, seul le port 80 est ouvert, mémoire plafonnée |
| `compose.monitoring.yaml` | Prometheus, Alertmanager, Grafana, Loki, Fluent Bit, cAdvisor, node-exporter, blackbox |
| `monitoring/` | leurs fichiers de configuration |
| `scripts/smoke-test.sh` | vérifie que tout répond |

## Ports ouverts à l'extérieur
Seulement **80** (le site) et **3000** (Grafana, protégé par mot de passe). Prometheus, Loki et Alertmanager n'écoutent que sur `127.0.0.1` de la machine.

## Variables à ajouter au `.env` racine
```
GRAFANA_ADMIN_PASSWORD=un-mot-de-passe-long-et-unique
# facultatif : IMAGE_TAG=develop ou main ; GHCR_OWNER=kenzamadili
```
Ne commitez jamais ce fichier.

## Alertes Discord
1. Discord > votre salon > Modifier le salon > Intégrations > Webhooks > Nouveau webhook > copier l'URL.
2. `cp monitoring/alertmanager/discord_webhook.example monitoring/alertmanager/discord_webhook`
3. Remplacer le contenu du fichier par l'URL (une seule ligne). Ce fichier est dans `.gitignore`.

## Lancer
```
# 1. Plateforme + monitoring, images GHCR (production)
docker login ghcr.io -u VOTRE_PSEUDO_GITHUB        # mot de passe = jeton "read:packages"
docker compose -f compose.yaml -f compose.prod.yaml -f compose.monitoring.yaml up -d

# 2. Essai rapide sur un PC (compile le code, ports de développement ouverts)
docker compose -f compose.yaml -f compose.monitoring.yaml up -d --build

# 3. Vérifier
ADMIN_PASSWORD=... ./scripts/smoke-test.sh http://localhost --monitoring
docker stats --no-stream
```

## Test avec 8 Go de mémoire sur Windows
Créer `C:\Users\<nom>\.wslconfig` :
```
[wsl2]
memory=8GB
processors=4
swap=2GB
```
puis `wsl --shutdown` et redémarrer Docker Desktop. Si `docker stats` montre plus de ~6,5 Go utilisés au total, baisser `-Xmx` dans `compose.prod.yaml`.

## Logs : comment ça marche
Chaque conteneur envoie ses logs à Fluent Bit (driver Docker `fluentd`), qui les pousse dans Loki. Dans Grafana : Explore > Loki > `{job="aquasol"}` ; pour un service précis : `{container_name="/aquasol-water-service-1"}` (le nom exact s'affiche dans la liste des étiquettes).
Règle de détection actuelle : plus de 50 lignes `ERROR` en 5 minutes. Les règles de sécurité (échecs de connexion, tentatives d'injection) seront ajoutées quand on aura vu le format réel de vos logs.
