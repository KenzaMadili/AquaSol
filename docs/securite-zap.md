# Scan OWASP ZAP du site déployé (HTTPS)

Outil : OWASP ZAP 2.x, mode **baseline** (passif : exploration + analyse des réponses, aucune attaque).
Cible : `https://aquasol-wst1a.swedencentral.cloudapp.azure.com` (VM Azure, Caddy + Nginx).
Lancé depuis la VM : `zap-baseline.py -t <url> -r zap-*.html -I`.

## Résultats

| Scan | Échecs | Avertissements | Réussis |
|---|---|---|---|
| 1. Avant correctifs Nginx (CSP, HTTPS déjà en place) | 0 | 6 | 62 |
| 2. Après correctifs (Cache-Control, COEP) | 0 | 5 | 63 |

Rapports HTML : `docs/preuves/zap-avant-correctifs.html`, `docs/preuves/zap-apres.html`.

## Analyse des avertissements

| Alerte ZAP | Statut | Justification |
|---|---|---|
| Cross-Origin-Embedder-Policy manquant (90004) | **Corrigé** | `Cross-Origin-Embedder-Policy: require-corp` ajouté dans `frontend/nginx.conf` |
| Re-examine Cache-control Directives (10015) | Accepté (information) | Pages en `Cache-Control: no-cache` ; aucune donnée sensible dans les pages statiques (les réponses `/api/` gardent les en-têtes de la gateway) |
| Storable and Cacheable Content (10049) | Accepté | Voulu : les fichiers `/assets/*` portent une empreinte dans leur nom et sont servis en `immutable` (performance) |
| CSP : `style-src 'unsafe-inline'` (10055) | Risque accepté | Le frontend utilise des styles intégrés ; le retirer demande de modifier le code (nonces). Le reste de la CSP est strict (`script-src 'self'`, `object-src 'none'`, `frame-ancestors 'none'`) |
| Suspicious Comments (10027) | Faux positif | Mot-clé trouvé dans une librairie JS compilée (`index-*.js`) |
| Modern Web Application (10109) | Information | Application monopage (SPA) : ce n'est pas une vulnérabilité |

## Correctifs appliqués entre les deux scans (déjà faits avant : CSP, Permissions-Policy, COOP, CORP, fichiers cachés en 404, limite de débit sur le login)
- `Cross-Origin-Embedder-Policy: require-corp`
- `Cache-Control` : `no-cache` pour les pages, `public, max-age=31536000, immutable` pour `/assets/`

## Limites
Le scan baseline est passif : il ne cherche ni injections ni failles d'authentification. Les attaques actives sont couvertes par les scénarios de `scripts/simulate-attack.ps1` et par les règles de détection du SIEM léger (`docs/siem-leger.md`).
