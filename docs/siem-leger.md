# SIEM léger AquaSol (Fluent Bit + Loki + Grafana + Alertmanager)

## Chaîne de traitement
| Étape | Outil | Rôle |
|---|---|---|
| Collecte | Docker (driver `fluentd`) + Fluent Bit | envoie les logs de chaque conteneur |
| Centralisation | Loki (rétention 7 jours) | stocke et indexe les logs |
| Détection | Règles Loki (`monitoring/loki/rules/aquasol-security.yaml`) | évaluées toutes les minutes |
| Alerte | Alertmanager → Discord | message dans le salon de l'équipe |
| Visualisation | Grafana, tableau de bord « AquaSol - Sécurité » | connexions échouées, IP suspectes, codes HTTP |

## Règles de détection
| Règle | Déclencheur | Gravité |
|---|---|---|
| BruteForceConnexion | ≥ 5 réponses 401 sur `/api/auth/login` depuis la même IP en 5 min | critique |
| ScanOuFuzzingDetecte | ≥ 40 réponses 401/403/404 (hors connexion) depuis la même IP en 5 min | warning |
| RequeteMalveillanteDetectee | au moins 1 requête contenant un motif d'attaque (injection SQL, `../`, `<script>`, `/etc/passwd`, `/.env`, `/.git`, `wp-login`, `phpmyadmin`…) | warning |
| JetonsRefusesParLaGateway | ≥ 30 jetons JWT refusés par la gateway en 5 min | warning |

## Limites (à mentionner dans le rapport)
- Ce n'est pas un SIEM complet de type Wazuh, Splunk ou Elastic Security : pas de corrélation multi-sources avancée, pas de base de menaces intégrée, pas de réponse automatique.
- La détection repose sur les logs Nginx (le service `user-service` n'écrit pas les échecs de connexion) et sur les logs de la gateway.
- Les seuils sont réglables dans le fichier de règles. Un site exposé sur Internet reçoit rapidement des scans automatiques : des alertes `RequeteMalveillanteDetectee` réelles sont normales.
- Wazuh a été écarté : il demande au moins 8 Go de RAM à lui seul, alors que la machine (8 Go) héberge déjà l'application et la supervision.

## Tester
Depuis un PC : `.\scripts\simulate-attack.ps1`. Les alertes arrivent sur Discord en 2 à 3 minutes.
