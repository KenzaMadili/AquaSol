# AquaSol — La logique derrière l'application

> Ce document explique comment les services travaillent ensemble, côté agriculteur et côté administrateur.

Pour l'installation, voir `guide-installation.md`. Pour l'utilisation sans termes techniques, voir `guide-utilisateur.md`.

---

## 1. Vue d'ensemble

AquaSol est découpé en **microservices** : chaque service a un seul rôle et sa propre base de données (PostgreSQL).
Le site (React) ne parle qu'à **un seul point d'entrée**, l'API Gateway.

```
Navigateur (React, port 5173)
        │  /api/...
        ▼
API Gateway (8080) ── vérifie le jeton de connexion, puis transmet au bon service
        │
        ├── user-service (8081)          comptes, connexion, rôles
        ├── farm-service (8082)          fermes, parcelles, cultures
        ├── water-service (8083)         cuve : niveaux, consommation, pompe de remplissage
        ├── weather-service (8084)       vraie météo (WeatherAPI) + alertes météo
        ├── solar-service (8085)         production solaire, batterie
        ├── notification-service (8086)  stockage et lecture des alertes
        ├── irrigation-service (8088)    arrosages, programmations, recommandations, sol
        └── dashboard-service (8089)     regroupe tout pour le tableau de bord

simulation-service (8087) + RabbitMQ ── jouent le rôle des capteurs (eau, soleil, sol)
```

Les services se parlent de deux façons :
- **Appels directs (HTTP)** quand un service a besoin d'une réponse tout de suite. Exemple : l'irrigation demande au farm-service la surface d'une parcelle.
- **Messages (RabbitMQ)** pour les événements : une nouvelle mesure, un arrosage qui démarre, une alerte. L'émetteur n'attend pas de réponse.

---

## 2. Connexion et sécurité

1. L'agriculteur se connecte avec son email et son mot de passe. Le **user-service** vérifie le mot de passe (stocké chiffré avec BCrypt) et renvoie un **jeton JWT** valable **12 heures**.
2. Le site envoie ce jeton à chaque requête. **Tous les services** le vérifient avec le même secret (`JWT_SECRET`, identique dans tous les `.env`).
3. Le jeton contient le **rôle** : `AGRICULTEUR` ou `ADMIN`.
4. **Règle de propriété** : avant de renvoyer une donnée liée à une ferme (cuve, alertes, solaire, irrigation…), le service demande au **farm-service** la liste des fermes de l'utilisateur. Si la ferme n'est pas à lui → refus (403 ou 404).
5. **L'administrateur ne voit pas les données des fermes** : il gère les comptes, pas l'agriculture.
6. **Premier administrateur** : créé par le user-service au premier démarrage, avec le mot de passe de `ADMIN_PASSWORD` (`user-service\.env`). Sans cette variable, le service refuse de créer l'admin et l'explique dans ses logs. Aucun mot de passe n'est écrit dans le code.
7. **Protection de l'administration** (user-service) : un administrateur ne peut ni désactiver son propre compte, ni retirer son propre rôle ; et on ne peut pas désactiver ou rétrograder le **dernier administrateur actif**. Le site cache aussi ces boutons sur la ligne de l'administrateur connecté.
8. **Supervision** : le dashboard-service interroge `/actuator/health` de chaque service en parallèle (1,5 s maximum chacun) ; un service qui ne répond pas est affiché DOWN sans bloquer les autres.

---

## 3. Le simulateur (les « faux capteurs »)

Le **simulation-service** remplace les capteurs d'une vraie ferme. Il envoie une mesure **par minute**, datée avec l'heure réelle (**temps réel**).
Son état est **gardé en mémoire** : à chaque redémarrage, la cuve repart à 6 500 L, le sol entre 20 et 35 %, la batterie à 0.

### 3.1 La cuve d'eau (`tank-1`)

| Paramètre | Valeur |
|---|---|
| Capacité | 10 000 L |
| Réserve de sécurité | 10 % = 1 000 L (jamais utilisée) |
| Consommation de fond | 120 L/h |
| Pompe de remplissage | 600 L/h |
| Arrosage en cours | 10 L/min par arrosage (600 L/h) |
| Pluie dans la cuve | désactivée par défaut (`WATER_RAIN_COLLECTION_AREA_M2=0`) : la météo du simulateur est aléatoire et contredirait la vraie météo affichée. Si on l'active : pluie (mm/h) × durée × surface de récupération × 80 % |

**Pompe de remplissage automatique :**
- elle démarre quand le niveau est **≤ 30 %**, mais **seulement s'il y a assez d'énergie solaire stockée** ;
- elle s'arrête à **90 %** ;
- l'énergie utilisée est retirée de la batterie solaire.

Toutes les variations sont calculées **sur le temps réellement écoulé** entre deux mesures, pas « par mesure ». Un retard du simulateur ne fausse donc pas les volumes.

### 3.2 Les panneaux solaires (`solar-system-1`)

| Paramètre | Valeur |
|---|---|
| Puissance maximale | 5 000 W, vers midi (courbe en cloche) |
| Nuit | 0 W |
| Énergie d'une mesure | puissance × 1/60 h (une mesure par minute) |
| Batterie | se remplit avec la production, plafond de 20 000 Wh |

Chaque mesure envoie 4 valeurs : **puissance**, **énergie** de la minute, **énergie consommée** (par la pompe de remplissage) et **énergie stockée**.

### 3.3 L'humidité du sol (une valeur par parcelle)

| Situation | Effet |
|---|---|
| Évaporation | environ −0,4 point par heure |
| Arrosage en cours sur la parcelle | débit ÷ (mm par point × besoin de la culture × surface × 10 000), calculé par l'irrigation-service (voir 5.5) ; +60 points/h par défaut si la surface est inconnue |
| Pluie | événement rare et aléatoire (≈ 1 % de chance par heure), +5 à +15 points |
| Limites | entre 5 % et 50 % |

Chaque variation reçoit un petit aléa de ±30 %, pour ressembler à un vrai capteur.

---

## 4. Le parcours d'une mesure

**Exemple : une mesure de la cuve**

1. Le simulateur publie la mesure sur RabbitMQ.
2. Le **water-service** la reçoit, vérifie qu'elle est valide et l'enregistre. Une mesure reçue deux fois n'est enregistrée qu'une fois (même cuve + même heure).
3. Il compare la mesure avec **la précédente** pour savoir si un seuil vient d'être **franchi** (voir 5.1).
4. Si oui, il publie une **alerte** sur RabbitMQ.
5. Le **notification-service** enregistre l'alerte. Chaque événement a un identifiant unique, donc une même alerte n'est jamais enregistrée deux fois.

**Les mesures solaires** suivent le même chemin jusqu'au **solar-service**. Celui-ci **refuse toute mesure datée de plus de 2 minutes dans le futur** : sinon, une mesure future resterait « la dernière » pendant des jours et cacherait les vraies.

---

## 5. Les règles métier

### 5.1 Eau : alertes de franchissement

Une alerte ne part que **quand le seuil est franchi**, pas à chaque mesure sous le seuil :

| Alerte | Condition | Gravité |
|---|---|---|
| Niveau bas | passe sous 40 % | MEDIUM |
| Niveau critique | passe sous 30 % | CRITICAL |
| Réserve atteinte | le volume atteint la réserve de sécurité | CRITICAL |
| Consommation anormale | dépasse 900 L/h | HIGH |

Le seuil de 900 L/h est volontairement au-dessus d'un arrosage normal (600 L/h + 120 L/h de fond), sinon chaque arrosage déclencherait une alerte.

**Eau disponible** = niveau actuel − réserve de sécurité.

### 5.2 Solaire : fraîcheur des données

| État | Signification |
|---|---|
| AVAILABLE (« Live ») | dernière mesure de moins de 5 minutes |
| STALE (« No reading since… ») | plus aucune mesure depuis plus de 5 minutes |
| PARTIAL | puissance ou énergie manquante |
| INVALID_FUTURE_TIMESTAMP | mesure datée dans le futur |

Le solar-service vérifie toutes les **5 minutes** si une installation ne produit rien ou n'envoie plus rien, et publie l'alerte correspondante.

Les périodes de la page (1 h, 6 h, 24 h) se comptent **depuis maintenant**.

### 5.3 Sol : parcelle trop sèche

- **Le seuil dépend de la culture en cours de la parcelle** (voir 5.4) ; 30 % si la parcelle n'a pas de culture ou une culture inconnue.
- La culture est lue dans le farm-service (la plus récente au statut ACTIVE). Si le farm-service ne répond pas, le seuil général est utilisé.
- Sous le seuil, la parcelle est **DRY** et l'alerte `SOIL_TOO_DRY` est publiée **au maximum une fois par heure et par parcelle**.

### 5.4 Recommandation d'arrosage

Le **irrigation-service** rassemble les données de la parcelle : humidité du sol, surface, culture, météo prévue, eau disponible et état solaire.

**Profil de la culture.** Chaque culture a un seuil d'humidité et un besoin en eau (multiplicateur du dosage de base). Le nom est reconnu sans majuscules ni accents, en français ou en anglais (« Blé tendre », « tomato »…) :

| Culture | Seuil | Besoin en eau |
|---|---|---|
| Tomate, poivron, pomme de terre | 35 % | × 1,2 / × 1,1 / × 1,1 |
| Maïs | 30 % | × 1,1 |
| Agrumes | 30 % | × 0,9 |
| Blé (et orge) | 25 % | × 0,8 |
| Olivier | 20 % | × 0,6 |
| Sans culture ou culture inconnue | 30 % | × 1 |

Valeurs indicatives, à valider par l'équipe (classe `CropProfiles` de l'irrigation-service).

Il applique ensuite ces règles **dans l'ordre** :

1. **Données trop anciennes → pas de décision** (« données insuffisantes ») : une mesure du sol de plus de 2 h, une prévision météo de plus de 3 h, ou une mesure de la cuve de plus de 1 h.
2. **Humidité ≥ seuil de la culture** → pas besoin d'arroser.
3. **Humidité < seuil, mais pluie prévue** (probabilité ≥ 60 % **et** quantité ≥ 2 mm) → arrosage **différé**.
4. **Sinon, arrosage conseillé** avec :
   - **volume** = (seuil − humidité) × 1 mm par point × besoin de la culture × surface (ha) × 10 000 L ;
   - **durée** = volume ÷ 10 L/min.
5. **Si ce volume dépasse l'eau disponible hors réserve** → pas de recommandation (« données insuffisantes »).

La recommandation est enregistrée avec son explication **en français**. **Elle ne démarre jamais l'arrosage** : l'agriculteur doit cliquer sur *Apply now* puis confirmer.

### 5.5 Arrosage : la boucle complète

```
Agriculteur (Start / Apply / programmation)
   → irrigation-service : enregistre l'arrosage, démarre la pompe
   → message « irrigation.started » (parcelle, 10 L/min, remontée en points/h)  →  simulateur
        • la cuve baisse de 10 L/min
        • l'humidité de la parcelle monte à la vitesse reçue
   → fin de la durée (vérifiée toutes les 5 s) ou bouton Stop
   → message « irrigation.stopped »  →  le simulateur arrête l'effet
   → « irrigation completed »  →  le water-service enregistre l'eau utilisée
                                →  alerte « Irrigation completed »
```

- **Remontée d'humidité cohérente avec la recommandation.** Au démarrage, l'irrigation-service calcule la vitesse de remontée de la parcelle avec la même physique que le volume conseillé : points/h = débit (L/h) ÷ (mm par point × besoin de la culture × surface (ha) × 10 000). Exemple : 600 L/h sur 200 m² de tomate → 600 ÷ 240 = **2,5 points/h**. Ainsi, la durée conseillée ramène bien la parcelle à son seuil. Pour un arrosage programmé, la vitesse est calculée au moment de la programmation.
- **Une programmation** (jour, heure, durée) est déclenchée automatiquement à l'heure prévue, puis suit la même boucle.
- **Si la pompe ne démarre pas, si l'arrosage est interrompu ou s'il manque d'eau**, une alerte est publiée.

### 5.6 Cultures

Le **farm-service** vérifie toutes les **30 minutes** les dates de récolte et publie des alertes : récolte proche, culture prête, parcelle sans culture, surface insuffisante.
La surface totale des parcelles ne peut pas dépasser celle de la ferme.

### 5.7 Météo

- Le **weather-service** interroge WeatherAPI pour la ville de la ferme : météo actuelle et prévisions horaires sur **3 jours** (limite du plan gratuit).
- Les réponses sont gardées **en cache** (10 min pour la météo actuelle, 60 min pour les prévisions), pour ne pas dépasser le quota gratuit. La page indique quand une donnée vient du cache.
- La clé API reste **côté serveur** : le site ne la voit jamais.
- Il publie des alertes météo : chaleur, gel, fortes pluies, vent fort, sécheresse.

### 5.8 Tableau de bord

Le **dashboard-service** interroge tous les services **en parallèle** et renvoie une seule réponse au site.
Chaque carte porte un état, et **aucune valeur n'est jamais inventée** quand une donnée manque :

| État | Signification |
|---|---|
| AVAILABLE | donnée reçue et récente |
| STALE | donnée reçue mais ancienne (affichée avec sa date) |
| PARTIAL | une partie seulement a pu être chargée |
| NO_DATA | le service répond mais n'a encore rien |
| UNAVAILABLE | service en panne ou trop lent |

Si un service tombe, seule sa carte est touchée : le reste du tableau de bord fonctionne.

---

## 6. Qualité et sécurité (DevSecOps)

- **Tests automatiques** : tests unitaires et d'intégration Java pour chaque service, **188 tests** pour le site.
- **Secrets** : uniquement dans les `.env`, jamais dans le code ni sur GitHub. Le script `create-env.ps1` les génère au hasard, sans les afficher.
- **Aucune donnée inventée** : une valeur manquante s'affiche « — », une donnée ancienne est signalée.
- **Idempotence** : un message reçu deux fois (mesure ou alerte) n'est traité qu'une fois.
- **Messages invalides** : rejetés sans bloquer la file RabbitMQ.

---

## 7. Limites connues (à traiter)

- **Le simulateur garde son état en mémoire** : un redémarrage remet la cuve, le sol et la batterie à leurs valeurs de départ.
- **Pompe de 10 L/min et cuve de 10 000 L** : elles conviennent à de petites parcelles (quelques centaines de m²). Sur plusieurs hectares, le volume conseillé dépasse la cuve et la recommandation répond « le volume dépasse l'eau disponible », ce qui est correct physiquement.
- **Une seule cuve et une seule installation solaire** sont simulées.
- **L'administrateur ne peut pas modifier l'email d'un compte** depuis le site (seulement son rôle et son statut).
