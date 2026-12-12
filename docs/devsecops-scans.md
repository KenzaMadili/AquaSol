# Scans de sécurité en CI (DevSecOps)

| Outil | Ce qu'il cherche | Fichier | Quand |
|-------|------------------|---------|-------|
| Gitleaks | secrets dans l'historique Git | `security.yml` | PR, push, chaque lundi |
| Trivy | vulnérabilités des dépendances et des images Docker | `security.yml` | PR, push, chaque lundi |
| SonarCloud + JaCoCo | bugs, failles de code, couverture de tests | `build.yml` | PR et push sur develop |
| **OWASP Dependency-Check** | vulnérabilités des bibliothèques Java (base NVD) | `dependency-check.yml` | mardi, à la main, ou si un `pom.xml` change |
| **OWASP ZAP** | failles du site et des API en fonctionnement (DAST) | `zap-dast.yml` | mercredi ou à la main |

## Secret à créer pour Dependency-Check
1. Demander une clé gratuite : https://nvd.nist.gov/developers/request-an-api-key
2. GitHub > Settings > Secrets and variables > Actions > New repository secret, nom `NVD_API_KEY`.

Sans cette clé, le téléchargement de la base NVD est extrêmement lent : le workflow s'arrête volontairement avec un message clair.

## Lancer à la main
GitHub > Actions > choisir le workflow > Run workflow (branche `develop`).
Pour ZAP, cocher « active » donne un scan plus agressif des API (plus long).

## Lire les résultats
Ouvrir le run, puis le bloc **Artifacts** en bas de page : `dependency-check-report` (HTML) ou `zap-reports` (un HTML par service).
Les rapports sont conservés 14 jours.

## Faux positifs
Dependency-Check : ajouter une entrée expliquée dans `.github/dependency-check/suppressions.xml`.
Ne jamais supprimer une alerte sans écrire pourquoi.

## Notes de conception
- ZAP attaque une plateforme **jetable** créée dans le runner, avec des mots de passe aléatoires. Aucune donnée réelle, aucun serveur public.
- La plateforme utilise les images publiées sur GHCR (`publish-images.yml`) ; `compose.ci.yaml` limite la mémoire de chaque JVM.
