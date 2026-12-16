# Ricochet : cahier des charges

Application Android de culture historique. Elle s'inspire du principe de MEMO (des histoires liées à la date du jour), avec un concept, une identité, des textes et un code originaux.

## 1. Ce que fait MEMO

Relevé le 16 décembre 2026 sur memoappli.com et sur les fiches App Store et Google Play.

| Domaine | Ce qui existe |
|---|---|
| Contenu | 15 à 20 anecdotes par jour, résumé court puis « Raconte-moi la suite », 8 domaines, une Bibliothèque d'histoires plus longues |
| Navigation | Fil vertical plein écran, une histoire par page ; favori, partage en image |
| Rappels | Notifications à 3 intensités, 4 formats de widgets qui tournent toutes les 1 h 30 |
| Fidélité | Série de jours (flamme), 18 badges, récap de la semaine et du mois |
| Mémoire | Un quiz le dimanche |
| Modèle | Gratuit : 4 histoires par jour, 10 favoris. MEMO+ : achats intégrés affichés de 5,99 € à 39,99 € |
| Identité | Fond menthe, vert `#0E7A31`, titres en Nunito très gras, mascotte robot-pousse, ton familier |

### Les failles à exploiter

- Des utilisateurs demandent un mode sombre, des sources et une lecture audio.
- L'un d'eux trouve que la mascotte fait « beaucoup IA ».
- L'abonnement est jugé cher, et l'écran d'essai gratuit ambigu.
- Sur Google Play, la fiche ne cite que des widgets iOS.
- Les anecdotes sont isolées : on apprend un fait, pas ce qu'il a provoqué.
- Un quiz par semaine ne suffit pas pour retenir durablement.

## 2. Le concept

Une histoire est une onde. Elle se propage d'une conséquence à l'autre jusqu'à un objet ou une habitude d'aujourd'hui.

Exemple : 1773, thé jeté à la mer à Boston → 1776, indépendance → 1778, la France entre en guerre → 1789, crise des finances → 1795, le mètre → ton mètre ruban.

Trois écrans : **Aujourd'hui**, **Mes ondes**, **Réviser**. Usage personnel, sur un seul téléphone.

## 3. Fonctionnalités

| Fonction | Ce que tu fais | Règle importante |
|---|---|---|
| Cinq histoires du jour | Tu glisses, tu plonges dans la suivante | L'animation suit le doigt et peut être interrompue |
| Ricochet | Tu touches « Faire ricocher », puis « Rebondir » | Chaque lien est étiqueté « Conséquence directe » ou « Y contribue » |
| Récit et sources | Tu lis la version longue | Deux sources minimum, cliquables |
| Mes ondes | Chaque histoire gardée devient une petite cible | Plus tu t'en souviens, plus elle a d'anneaux (5 au maximum) |
| Réviser | Tu réponds à 3 questions par jour au plus | Retour à 1, 3, 7, 30 puis 90 jours |
| Écran de verrouillage | Tu vois l'anecdote sans déverrouiller | Voir la partie 5 |
| Notifications | Matin, midi, révision, soir | Une composition par moment |
| Widgets | Cible ronde, quart d'onde, paysage, question, collection | On répond à la question sans ouvrir l'appli |

## 4. Direction artistique : les ondes

Des anneaux de couleur pleine, sans texture, sans ombre, sans dégradé. Une seule forme sert partout, donc rien n'apparaît ni ne disparaît : tout se transforme.

### Couleurs, du cœur vers l'extérieur

| Domaine | Anneaux | Texte |
|---|---|---|
| Société | `#D81E3A` `#F2483B` `#FF7A45` `#FFA96B` `#FFD0A3` `#FFE6CE` `#FFF4E8` | `#3B0D0A` |
| Vie quotidienne | `#C24100` `#EE6A00` `#FF9416` `#FFBC3B` `#FFDA80` `#FFEEC0` `#FFF9E6` | `#3D1A00` |
| Arts et lettres | `#5B1AA0` `#8B35D6` `#BE5CE6` `#E48DE3` `#F6BCE4` `#FBDCF0` `#FEF1F9` | `#2F0A42` |
| Sciences | `#1A1FA8` `#2F4BE8` `#4A86FF` `#7FB8FF` `#B5DBFF` `#DAEEFF` `#F0F8FF` | `#0B1250` |
| Exploration | `#005B66` `#007F78` `#2FB58B` `#7AD3A0` `#B5E7BE` `#DBF4DC` `#F1FBF0` | `#03302A` |

- **Unbounded** pour les années et les titres, **Figtree** pour le reste.
- Le prototype varie les couleurs d'une histoire à l'autre pour montrer toute la palette. Dans l'appli, la couleur suit le domaine.

### Les transitions

| Geste | Ce qui se passe | Sens |
|---|---|---|
| Glisser vers le haut | Les anneaux s'écartent, la suivante naît au centre, l'année défile | Voyager dans le temps |
| Rebondir | Une bille saute, la caméra la suit, l'onde éclate à l'impact | Aller vers une conséquence |
| Ouvrir « Mes ondes » | La grande onde rétrécit et prend sa place parmi les autres | Ranger |
| Toucher une histoire du jour | L'inverse : la petite cible remplit l'écran | Rouvrir |
| Réviser | L'onde jaillit du bouton touché | Changer d'activité |
| Garder, bien répondre | Les anneaux tremblent, vibration courte | Confirmer |

Chaque anneau réagit avec un léger retard sur le précédent : c'est ce qui donne la souplesse. Le réglage « réduire les animations » du téléphone est respecté.

## 5. Écran de verrouillage

| Solution | Marche sur | Limite |
|---|---|---|
| Encart : notification permanente | Tous les Android récents | L'en-tête du système reste. Certains téléphones l'affichent repliée |
| Fond d'écran vivant | Android, à tester selon la marque | Remplace ton fond d'écran |
| Widget de verrouillage | Android 16 QPR1 ou plus, selon la marque | Pas disponible partout |

On commence par l'encart, puis le fond vivant. Depuis Android 14, une notification permanente peut être balayée quand le téléphone est déverrouillé, mais pas quand il est verrouillé. L'appli la remettra en place à l'histoire suivante.

Limites des notifications : une zone libre d'environ 48 dp repliée et 252 dp dépliée, sans animation continue. Les transitions vivent donc dans l'appli et dans le fond d'écran.

### Exigences de qualité

- Démarrage à froid en moins d'une seconde, 60 images par seconde au minimum.
- Utilisable hors ligne, sans compte.
- Texte à 4,5 pour 1 de contraste au minimum, zones tactiles de 48 dp.
- Parcours complet avec TalkBack.

## 6. Choix techniques

- **Kotlin natif, sans bibliothèque ajoutée** : appli légère, rien à mettre à jour en dehors d'Android.
- **Un seul moteur d'ondes** (`Onde.kt`) dessine l'écran, le fond vivant et les images de l'encart. Il s'arrête dès que rien ne bouge, pour la batterie.
- **Contenu séparé du code** : les histoires s'écrivent dans `outils/histoires/`, et `outils/contenu.py` vérifie l'ordre des dates et la longueur des textes.
- **Livraison automatique** : une fois par jour, l'appli cherche de nouvelles histoires dans ce dépôt. Elle refuse un fichier incomplet et continue de marcher sans réseau.
- **Jamais de jour à venir** : toutes les histoires sont dans l'appli, pour marcher hors ligne, mais chacune n'apparaît qu'à sa date. Une date sans contenu rejoue un jour déjà paru.
- **GitHub Actions** : construction, essai complet sur un téléphone virtuel, puis publication de l'APK. La clé de signature est créée au premier passage et gardée dans une version « brouillon », visible par toi seul.

## 7. Contenu

Cinq histoires par jour : 30 jours font 150 histoires et 30 ricochets. On s'arrête là pour juger, puis on complète mois par mois.

1. Chaque texte : date vérifiée, deux sources, relecture. Pour l'instant, une seule source par histoire. Un « ? » devant l'année signale une date à recouper ; les rebonds sont aussi à relire.
2. Images éventuelles : Wikimedia Commons, avec auteur et licence.
3. On ne reprend aucun texte ni image de MEMO.

## 8. Étapes

| Étape | Résultat |
|---|---|
| 1. Socle (fait) | Aujourd'hui, Ricochet, Mes ondes, encart, fond vivant |
| 2. Widgets (fait) | Onde ronde, coin d'onde, histoire, question, mes ondes |
| 3. Mémoire | Réviser, anneaux qui s'ajoutent quand on retient |
| 4. Notifications | Le ricochet à midi, l'anecdote à raconter le soir |
| En continu | Un nouveau mois d'histoires avant la fin du précédent (écrit jusqu'au 31 janvier 2027) |
