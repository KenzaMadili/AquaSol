# AquaSol — Comment ça marche (sans termes techniques)

> Ce document décrit ce que voient et font l'**agriculteur** et l'**administrateur** dans AquaSol.

---

## L'idée en une phrase

AquaSol aide un agriculteur à **arroser au bon moment et avec la bonne quantité d'eau**. Pour décider, l'application tient compte de quatre choses : l'humidité de la terre, l'eau qui reste dans la cuve, l'énergie des panneaux solaires et la météo.

## D'où viennent les informations

Une vraie ferme aurait des capteurs dans la terre, un capteur dans la cuve et des panneaux solaires. Nous n'en avons pas : un **simulateur** joue leur rôle et envoie une mesure **chaque minute**, comme le feraient de vrais capteurs.
- **La météo, elle, est réelle** : elle vient d'un service météo en ligne, pour la ville de la ferme.
- **Tout se passe en temps réel** : une heure dans l'application = une heure dans la vraie vie.

---

## La ferme de démonstration

| Élément | Valeur |
|---|---|
| Ferme | Ferme Demo Marrakech (2 ha) |
| Parcelles | Parcelle Nord (200 m²) et Parcelle Sud (300 m²) : de petites parcelles, à la taille de la cuve et de la pompe |
| Cultures | Tomate sur la Parcelle Nord, Olivier sur la Parcelle Sud |
| Cuve d'eau | 10 000 litres, dont 1 000 litres de réserve de sécurité qu'on ne touche jamais |
| Panneaux solaires | jusqu'à 5 000 W en plein soleil, avec une batterie |

---

## Les pages, une par une

Le menu en haut de l'écran donne accès à toutes les pages.

### 1. Dashboard (tableau de bord)
C'est l'accueil : **tout l'essentiel sur un seul écran**.
- En haut, des pastilles signalent ce qui demande de l'attention : cuve basse, parcelle trop sèche, alertes non lues…
- Six cartes résument chaque domaine : **eau, solaire, météo, sol, irrigation, alertes**.
- Chaque carte a un lien pour ouvrir la page détaillée.
- Un point vert indique que la donnée est à jour. Sinon, une étiquette prévient que la donnée est ancienne ou manquante.

### 2. My farms (mes fermes)
- La liste des fermes de l'agriculteur, avec leur surface totale.
- Le bouton **Create a new farm** crée une ferme (nom, ville, surface).
- Cliquer sur une ferme ouvre sa fiche.

### 3. Fiche d'une ferme
- **Les parcelles** : on peut en ajouter, les modifier ou les supprimer (la suppression demande une confirmation).
- La surface des parcelles ne peut pas dépasser celle de la ferme.
- **Les cultures** : sur chaque parcelle, on note ce qui est planté (par exemple la tomate), la date de plantation et la date de récolte prévue. L'historique des cultures passées est gardé.
- Chaque parcelle affiche son **humidité du sol**. Si elle est trop sèche, un bouton **Irrigate** mène directement à l'arrosage de cette parcelle.

### 4. Water (eau)
- **Le niveau de la cuve** en litres et en pourcentage, avec la réserve de sécurité.
- **L'eau disponible** : ce qu'on peut vraiment utiliser, sans toucher à la réserve.
- **La pompe de remplissage** : elle remplit la cuve toute seule quand le niveau descend à 30 %, et s'arrête à 90 %. Elle fonctionne à l'énergie solaire : sans énergie stockée, elle ne démarre pas.
- **La consommation** : une courbe et un historique, sur la période choisie.

### 5. Soil (sol)
- **L'humidité de la terre de chaque parcelle**, comparée au **seuil de sa culture** : chaque culture a ses propres besoins.

  | Culture | Trop sec en dessous de |
  |---|---|
  | Tomate, poivron, pomme de terre | 35 % |
  | Maïs, agrumes, parcelle sans culture | 30 % |
  | Blé | 25 % |
  | Olivier | 20 % |

- Sous son seuil, la parcelle est marquée **trop sèche** et un bouton **Irrigate** permet d'arroser.
- Exemple : à 27 %, la Parcelle Nord (tomate) a soif, mais pas la Parcelle Sud (olivier).
- La terre sèche **lentement** (moins de 1 point par heure). Elle remonte pendant un arrosage, d'autant plus vite que la parcelle est petite et la culture sobre (environ 2,5 points par heure pour la Parcelle Nord) et peut aussi remonter avec la pluie.

### 6. Irrigation (arrosage)
On choisit d'abord la ferme et la parcelle en haut de la page.
- **Arroser maintenant** : bouton **Start irrigation**. L'application demande une confirmation avant de démarrer. **Stop irrigation** arrête l'arrosage.
  - Pendant l'arrosage, la pompe envoie 10 litres par minute : la cuve baisse et la terre de la parcelle s'humidifie.
- **Programmer un arrosage** : on choisit le jour et l'heure (**Start**) et la durée (**Minutes**), puis **Schedule**. Le moment venu, l'arrosage démarre tout seul et s'arrête à la fin de la durée.
- **Recommandations** : le bouton **Generate recommendation** demande à l'application si cette parcelle a besoin d'eau. La réponse est une phrase courte en français, par exemple :
  - « Humidité du sol : 24 %, au-dessus du seuil de 20 % (Olivier). » → pas besoin d'arroser ;
  - si la terre est trop sèche pour la culture, l'application propose une quantité d'eau et une durée. Une culture gourmande comme la tomate reçoit plus d'eau qu'une culture sobre comme l'olivier ;
  - si de la pluie est prévue, elle conseille d'attendre.

  **L'application ne démarre jamais un arrosage toute seule** : c'est l'agriculteur qui décide, avec le bouton **Apply now**, après une confirmation.
- **Statistiques et historique** : le nombre d'arrosages, l'eau utilisée, la durée totale, et la liste des arrosages passés.

### 7. Alerts (alertes)
L'application prévient quand quelque chose demande de l'attention. Quelques exemples :
- la cuve passe sous 40 % (alerte moyenne), sous 30 % (alerte critique), ou atteint la réserve de sécurité ;
- la consommation d'eau est anormalement élevée ;
- une parcelle est trop sèche ;
- un arrosage est terminé, interrompu ou n'a pas pu démarrer ;
- les panneaux solaires ne produisent pas, ou ne donnent plus de nouvelles ;
- la météo annonce de la chaleur, du gel, de fortes pluies ou du vent fort ;
- la date de récolte d'une culture approche.

Sur la page :
- un point de couleur montre la gravité (rouge = critique, orange = élevée, jaune = moyenne, vert = information) ;
- des filtres : **Unread** (non lues), **Critical** (critiques), **All** (toutes) ;
- le bouton ✓ marque une alerte comme lue, et **Mark all read** les marque toutes d'un coup.

### 8. Solar (énergie solaire)
- **La puissance actuelle** des panneaux. Elle est à 0 la nuit, c'est normal.
- **L'énergie produite** sur la période choisie (1 h, 6 h ou 24 h).
- **La batterie** : l'énergie stockée, qui sert à faire tourner la pompe de remplissage de la cuve.
- **L'énergie utilisée par la pompe** sur la période.
- Une **courbe** de la production et un **historique** minute par minute.
- Une pastille indique l'état : **Live** (à jour), **No sun right now** (pas de soleil), ou **No reading since…** (les panneaux n'envoient plus rien).

### 9. Weather (météo)
- **La météo actuelle** de la ville de la ferme : température, ciel, humidité, vent, pluie.
- **Les prévisions sur 3 jours**, heure par heure. Les heures pluvieuses ressortent en bleu.
- Ces prévisions servent aussi aux recommandations d'arrosage : si une grosse pluie est prévue, on attend.

### 10. My profile (mon profil)
- Le nom, l'email, le rôle et la date d'inscription.
- On peut **changer son nom** et **changer son mot de passe** (8 caractères minimum ; l'ancien mot de passe est demandé).

---

### 11. Administration (compte administrateur uniquement)
L'administrateur gère la plateforme, **pas l'agriculture** : il ne voit ni les fermes, ni les mesures, ni les alertes des agriculteurs.
- **En haut** : le nombre de comptes, de comptes actifs et de services en marche.
- **Services** : les 10 services de l'application, avec un point vert (en marche) ou rouge (en panne). Si une carte du tableau de bord d'un agriculteur est vide, on voit ici quel service est tombé.
- **Accounts** : la liste des comptes, avec une recherche par nom ou email. Pour chaque compte, on peut **changer le rôle** (Farmer / Administrator) et **désactiver** ou **réactiver** le compte (un compte désactivé ne peut plus se connecter).
- **+ New account** : crée un compte (prénom, nom, email, mot de passe provisoire de 8 caractères minimum, rôle). C'est la seule façon de créer un agriculteur : il n'y a pas d'inscription libre.
- **Sécurité** : l'administrateur ne peut pas désactiver son propre compte ni retirer son propre rôle, et il reste toujours au moins un administrateur actif.

---

## Une journée type

1. **Le matin**, l'agriculteur ouvre le **Dashboard** : une pastille orange signale que la *Parcelle Nord* (tomate) est trop sèche (32 %, sous le seuil de 35 % de la tomate).
2. Il ouvre **Irrigation**, choisit la Parcelle Nord et clique sur **Generate recommendation**. L'application vérifie qu'aucune pluie n'est prévue et qu'il y a assez d'eau dans la cuve, puis conseille d'arroser pendant un certain nombre de minutes.
3. Il clique sur **Apply now** et confirme : l'arrosage démarre. La cuve baisse et l'humidité de la parcelle remonte minute après minute.
4. À la fin de la durée, l'arrosage s'arrête tout seul. Une alerte **« Irrigation completed »** apparaît.
5. **L'après-midi**, la cuve est descendue à 30 % : la pompe de remplissage démarre toute seule grâce à l'énergie stockée par les panneaux.

---

## Les règles importantes à retenir

- On ne touche **jamais** à la réserve de sécurité de la cuve (1 000 L).
- L'application **conseille**, mais c'est **toujours l'agriculteur qui décide** d'arroser.
- Chaque agriculteur ne voit **que ses propres fermes**.
- Si une information est trop ancienne, l'application le dit au lieu d'afficher une valeur fausse.
