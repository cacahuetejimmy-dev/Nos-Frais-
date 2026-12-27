# Widgets Notre budget (Android)

Petite appli compagnon : 4 widgets (Dicter la liste, Le mois, À finir vite, Notre liste) reliés à l'espace commun par le lien d'invitation. Elle lit et écrit avec `nf_pull` / `nf_push`, comme l'appli web, qui ne change pas.

- `construire.sh` fabrique `NotreBudgetWidgets.apk` (voir les variables en tête du fichier). Augmenter `VC` et `VN` à chaque version.
- `extrait.js` recopie les règles du frigo depuis `index.html` dans `assets/regles.json` : à relancer si `FRESH_RULES` change.
- La clé de signature n'est pas dans ce dépôt. Sans la même clé, une mise à jour oblige à désinstaller l'ancienne version.
- Polices Playfair Display et Caveat : licence SIL OFL 1.1.
