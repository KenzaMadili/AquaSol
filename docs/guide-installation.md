# AquaSol — Lancer le projet sur son PC

> Ce guide permet de lancer AquaSol et de l'utiliser en **agriculteur** (`farmer@aquasol.com`) et en **administrateur** (`admin@aquasol.com`).

Ce guide est écrit pour **Windows** avec **PowerShell**. Suivez les étapes dans l'ordre, sans en sauter.
Comptez environ **30 minutes** la première fois (surtout du téléchargement), puis **2 minutes** les fois suivantes.

---

## 1. Ce qu'il faut installer avant

| Logiciel | Pourquoi | Où le trouver |
|---|---|---|
| **Docker Desktop** | fait tourner les 10 services du projet et leurs bases de données | docker.com → *Docker Desktop* |
| **Node.js 22 (LTS)** | fait tourner l'interface web (le site) | nodejs.org → version *LTS* |
| **Un compte WeatherAPI** (gratuit) | donne la vraie météo | weatherapi.com → *Sign up* → copier la *API key* |

Vous n'avez **pas** besoin d'installer Java ni Maven : Docker s'en charge.

Configuration conseillée : **16 Go de RAM** (8 Go minimum, mais ce sera lent) et **10 Go d'espace disque libre**.

Vérifiez dans PowerShell que tout est installé :

```powershell
docker --version     # affiche la version de Docker (sinon : Docker Desktop n'est pas installé)
node --version       # doit afficher v22.x ou plus récent
npm --version        # installé avec Node.js
```

---

## 2. Préparer le dossier

1. Décompressez le zip dans un dossier **sans espaces ni accents**, par exemple `C:\Users\VOTRE_NOM\Documents\AquaSol`.
2. Ouvrez **Docker Desktop** et attendez qu'il affiche *Engine running* (en bas à gauche).
3. Ouvrez **PowerShell** dans le dossier du projet :

```powershell
cd C:\Users\VOTRE_NOM\Documents\AquaSol                # va dans le dossier du projet (adaptez le chemin)
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass   # autorise les scripts du projet, pour cette fenêtre seulement
```

> Toutes les commandes suivantes se lancent **depuis ce dossier racine** (celui qui contient `scripts`, `frontend`, etc.).

---

## 3. Créer les fichiers de configuration (`.env`)

Chaque service a besoin d'un petit fichier `.env` qui contient ses mots de passe.
Ces fichiers sont **personnels** : on ne les envoie jamais à personne et on ne les met jamais sur GitHub.

### 3.1 Le fichier du simulateur (à faire à la main)

```powershell
Copy-Item simulation-service\.env.example simulation-service\.env   # crée le .env du simulateur à partir du modèle
notepad simulation-service\.env                                      # l'ouvre dans le Bloc-notes
```

Dans le Bloc-notes :
- remplacez `change-me` (ligne `RABBITMQ_PASSWORD=`) par un mot de passe de votre choix, sans espace ;
- laissez `SOLAR_FARM_ID=1` ;
- **ne décommentez pas** les lignes `SOLAR_…`, `WATER_…` et `SOIL_SPEED` : le projet doit tourner en temps réel ;
- enregistrez et fermez.

### 3.2 Tous les autres fichiers (automatique)

```powershell
.\scripts\create-env.ps1   # crée les .env manquants de tous les services avec des mots de passe aléatoires
```

Le script pose deux questions (rien ne s'affiche quand vous tapez, c'est normal) :
1. **Le mot de passe du compte `admin@aquasol.com`** à créer : choisissez-le (8 caractères minimum) et **retenez-le**. Il est enregistré dans `user-service\.env` (variable `ADMIN_PASSWORD`) et sert à créer l'administrateur au premier démarrage.
2. **Votre clé WeatherAPI** : collez-la puis appuyez sur Entrée.
À la fin, chaque service affiche `.env créé`.

---

## 4. Démarrer les services

```powershell
.\scripts\start-all.ps1   # construit et démarre les 10 services dans le bon ordre
```

- **La première fois, c'est long (10 à 20 minutes)** : Docker télécharge et construit tout. Les fois suivantes : 1 à 2 minutes.
- Le script se termine par *Tous les services sont lancés*.

Vérifiez que tout tourne :

```powershell
docker ps --format "table {{.Names}}\t{{.Status}}"   # liste les conteneurs et leur état
```

Tous les conteneurs doivent être **Up**. Si l'un est **Exited** ou **Restarting**, voir la section 9.

---

## 5. Créer les données de démonstration (une seule fois)

Attendez **1 à 2 minutes** après le démarrage (les services finissent de s'allumer), puis :

```powershell
.\scripts\seed-demo.ps1   # crée le compte agriculteur, la ferme, les parcelles, la culture et rattache la cuve
```

Le script pose deux questions (rien ne s'affiche quand vous tapez, c'est normal) :
1. **Le mot de passe de `admin@aquasol.com`** → celui que vous avez choisi à l'étape 3.2.
2. **Le mot de passe à donner à `farmer@aquasol.com`** → choisissez-en un (8 caractères minimum) et **retenez-le** : c'est celui avec lequel vous vous connecterez.

Le script crée :
- le compte agriculteur `farmer@aquasol.com` ;
- la ferme **Ferme Demo Marrakech** (2 ha) ;
- deux petites parcelles : **Parcelle Nord** (0,02 ha = 200 m²) avec de la **Tomate**, et **Parcelle Sud** (0,03 ha = 300 m²) avec de l'**Olivier** ;
- le rattachement de la cuve simulée `tank-1` à la ferme (10 000 L, réserve de sécurité 1 000 L).

> Si le script affiche **« Cuve non rattachée »**, le simulateur n'a pas encore envoyé de mesure : attendez une minute et relancez la même commande. Elle peut être relancée sans risque, elle ne crée pas de doublons.

**Dernière ligne du script :** il affiche `SOLAR_FARM_ID=…`. Si le numéro n'est **pas 1**, mettez ce numéro dans `simulation-service\.env` puis relancez le simulateur :

```powershell
notepad simulation-service\.env                              # remplacez la valeur de SOLAR_FARM_ID, enregistrez
cd simulation-service; docker compose up -d --build; cd ..   # relance le simulateur avec le bon numéro de ferme
```

---

## 6. Lancer le site

Dans une **nouvelle** fenêtre PowerShell (laissez-la ouverte tant que vous utilisez le site) :

```powershell
cd C:\Users\VOTRE_NOM\Documents\AquaSol\frontend   # va dans le dossier du site
npm install                                        # installe les dépendances (la première fois seulement, 1 à 3 min)
npm run dev                                        # démarre le site
```

Ouvrez **http://localhost:5173** dans le navigateur et connectez-vous :
- **Email :** `farmer@aquasol.com`
- **Mot de passe :** celui choisi à l'étape 5

---

## 7. Ce que vous devez voir

- **Dashboard** : les cartes Eau, Solaire, Météo, Sol, Irrigation et Alertes se remplissent.
- **Les courbes se remplissent lentement** : le projet tourne en **temps réel**, avec une mesure par minute. Une courbe « 24 h » ne sera complète qu'après une journée. C'est normal.
- **Le solaire affiche 0 W la nuit**, et c'est normal.
- **La météo est réelle** (Marrakech) ; les autres données (eau, soleil, sol) viennent d'un simulateur.

Le guide `guide-utilisateur.md` explique chaque page.

---

## 8. Arrêter et relancer

```powershell
# Arrêter
# 1) dans la fenêtre du site : Ctrl + C
.\scripts\stop-all.ps1        # 2) arrête tous les services en gardant les données

# Relancer plus tard (pas besoin de refaire les étapes 3 et 5)
.\scripts\start-all.ps1       # redémarre les services
cd frontend; npm run dev      # redémarre le site
```

> **À savoir :** à chaque redémarrage du simulateur, la cuve repart à **6 500 L**, l'humidité des parcelles repart d'une valeur entre **20 et 35 %**, et la batterie solaire repart de **0**. Les comptes, fermes, parcelles et l'historique restent enregistrés.

---

## 9. En cas de problème

| Ce que vous voyez | Ce qu'il faut faire |
|---|---|
| `Docker ne répond pas` | Ouvrez Docker Desktop, attendez *Engine running*, relancez la commande. |
| `l'exécution de scripts est désactivée` | Relancez `Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass` dans cette fenêtre. |
| `RABBITMQ_USER / RABBITMQ_PASSWORD introuvables` | L'étape 3.1 n'est pas faite : créez `simulation-service\.env`. |
| Un conteneur est **Exited** | Regardez pourquoi : `docker logs NOM_DU_CONTENEUR --tail 50`. |
| `password authentication failed` dans les logs | Les bases ont été créées avec d'anciens mots de passe : `.\scripts\stop-all.ps1 -ResetData` puis `.\scripts\start-all.ps1`, puis refaites l'étape 5. **Attention : cela efface les données.** |
| `user-service` est **Exited** avec `ADMIN_PASSWORD must be set` | Le `.env` du user-service n'a pas de mot de passe admin : ajoutez la ligne `ADMIN_PASSWORD=votre-mot-de-passe` (8 caractères min.) dans `user-service\.env`, puis `cd user-service; docker compose up -d; cd ..`. |
| `seed-demo` affiche une erreur **503** | Les services ne sont pas encore prêts : attendez 1 minute et relancez. |
| La page de connexion dit que le serveur est injoignable | Vérifiez que `api-gateway` est **Up** (`docker ps`). |
| La météo affiche une erreur | La clé WeatherAPI est fausse : corrigez `WEATHER_API_KEY` dans `weather-service\.env`, puis `cd weather-service; docker compose up -d; cd ..`. |
| « No solar data yet » ou courbes vides | Attendez quelques minutes : la première mesure arrive en moins d'une minute, les courbes se remplissent ensuite. |
| `npm` introuvable | Node.js n'est pas installé, ou la fenêtre PowerShell a été ouverte avant l'installation : fermez-la et rouvrez-la. |

---

## 10. Règles de sécurité

- **Ne partagez jamais vos fichiers `.env`** (ni dans un zip, ni sur WhatsApp, ni sur GitHub).
- **Ne mettez jamais la clé WeatherAPI ni un mot de passe dans un message de groupe.**
- Avant un commit : `git status --short` ne doit afficher **aucun** fichier `.env`.
