# Nos frais à deux

Application web (PWA) de suivi des dépenses du foyer : scan des tickets de caisse, classement par catégorie, conseils façon comptable, frigo anti-gaspillage, comparaison de prix et trajets.

- Aucune installation : fichiers statiques (`index.html`, `sw.js`, `manifest.webmanifest`, `ocr/`).
- Lecture des tickets au choix : Gemini (offre gratuite), Claude, ChatGPT, Mistral (clé personnelle saisie dans Réglages, gardée sur l'appareil), ou sans IA (Tesseract.js en local, dossier `ocr/`).
- Données gardées sur l'appareil (localStorage), export / import JSON.

Mise en ligne : n'importe quel hébergement statique en HTTPS (Cloudflare Pages, Netlify, GitHub Pages).

Licences : Tesseract.js et tesseract.js-core sous licence Apache 2.0 ; données de langue fra (tessdata_best_int) sous Apache 2.0. `ocr/worker.min.js` est patché (langues passées en objet : `t.data` → `t.code`).

## Partage à deux (synchronisation)
Les deux téléphones partagent un même budget grâce à une base Supabase gratuite.
1. Créer un projet sur supabase.com, coller `supabase.sql` dans SQL Editor puis Run.
2. Dans l'appli : Réglages › Partage à deux › Créer notre espace commun (adresse du projet + clé publishable).
3. « Afficher le QR code » : l'autre téléphone le scanne avec son appareil photo puis appuie sur « Rejoindre » (ou « Envoyer le lien par message »). La clé d'IA peut aussi passer par QR code : Réglages › IA › « Afficher le QR de ma clé ».
Pour changer le code du foyer : passer `supabase-code.sql` une fois, puis Réglages › Espace commun › « Changer le code du foyer ». Les données passent sous le nouveau code, l'ancien est refusé, et les autres téléphones et widgets se relient avec le nouveau lien. Une copie du script est dans `index.html` (`CODE_SQL`) : modifier les deux ensemble, et ne pas repasser `supabase.sql` seul ensuite.
Le code foyer (dans le lien) est la clé de l'espace : ne le partager qu'avec son ou sa partenaire.

## Lecture des tickets
Chaque photo est réduite puis gardée dans IndexedDB (`nf-tickets`) jusqu'à l'enregistrement du ticket. Les photos sont lues l'une après l'autre ; en cas de panne de l'IA, un second essai passe par le modèle de secours (`GEM_BACKUP`), puis la photo reste en attente. Pour le mode « IA du foyer », le modèle de secours demande la dernière version de `supabase-ia.sql`.

## Mettre une nouvelle version en ligne
L'appli s'ouvre depuis la copie gardée sur le téléphone, sans attendre le réseau. À chaque mise en ligne, changer le numéro dans `sw.js` (`C="nos-frais-vNN"`) et dans `index.html` (« Version de l'appli ») : c'est ce qui prévient les téléphones. Si un fichier de `ocr/` ou `jsqr.js` change, changer aussi `KEEP` dans `sw.js`.
