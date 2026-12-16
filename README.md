# Ricochet

Chaque jour, cinq histoires liées à la date, et une qui rebondit jusqu'à aujourd'hui.

## Installer

Ouvre la page [Versions](https://github.com/cordinapaul40-cmd/Ricochet/releases/latest) depuis ton téléphone, touche `Ricochet.apk`, puis ouvre le fichier. Il faut Android 13 ou plus.

## Encart, fond d'écran et widgets

Dans l'appli, onglet **Écrans** :

- **Afficher l'encart** garde l'anecdote sur l'écran verrouillé. Elle change cinq fois par jour.
- **Fond vivant** en fait ton fond d'écran. Désactive l'horloge dynamique dans les réglages de l'écran de verrouillage, sinon la grande horloge recouvre l'année.
- **Widgets** en propose cinq. Sur un Pixel, ils s'ajoutent aussi à la page de widgets de l'écran verrouillé.

## Ajouter des histoires

Elles s'écrivent dans `outils/histoires/`, une ligne par histoire. Le format est expliqué en haut de `outils/contenu.py`. Lance ensuite `python3 outils/contenu.py`, qui les vérifie et les range dans l'appli. Chaque histoire n'apparaît qu'à sa date.

Une fois le changement sur la branche principale, l'appli récupère les nouvelles histoires toute seule, dans la journée. Il ne faut réinstaller l'APK que pour de nouvelles fonctions.

## Documents

- [Cahier des charges](docs/CAHIER-DES-CHARGES.md)
- [Prototype de la direction artistique](prototype/index.html)

Polices Unbounded et Figtree, sous licence SIL Open Font License (textes dans `prototype/fonts`).
