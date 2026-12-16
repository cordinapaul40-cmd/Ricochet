# Ricochet

Chaque jour, cinq histoires liées à la date, et une qui rebondit jusqu'à aujourd'hui.

## Installer

Ouvre la page [Versions](https://github.com/cordinapaul40-cmd/Ricochet/releases/latest) depuis ton téléphone, touche `Ricochet.apk`, puis ouvre le fichier. Il faut Android 13 ou plus.

## Écran de verrouillage

Dans l'appli, onglet **Verrouillage** :

- **Afficher l'encart** garde l'anecdote sur l'écran verrouillé. Elle change cinq fois par jour.
- **Choisir le fond vivant** en fait ton fond d'écran. Désactive l'horloge dynamique dans les réglages de l'écran de verrouillage, sinon la grande horloge recouvre l'année.

## Ajouter des histoires

Elles s'écrivent dans `outils/contenu.py`. Lance ensuite `python3 outils/contenu.py`, qui les vérifie et les range dans l'appli. Pour une date sans contenu, l'appli rejoue un jour déjà écrit.

## Documents

- [Cahier des charges](docs/CAHIER-DES-CHARGES.md)
- [Prototype de la direction artistique](prototype/index.html)

Polices Unbounded et Figtree, sous licence SIL Open Font License (textes dans `prototype/fonts`).
