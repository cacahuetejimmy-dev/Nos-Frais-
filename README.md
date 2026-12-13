# Nos frais à deux

Application web (PWA) de suivi des dépenses du foyer : scan des tickets de caisse, classement par catégorie, conseils façon comptable, frigo anti-gaspillage, comparaison de prix et trajets.

- Aucune installation : fichiers statiques (`index.html`, `sw.js`, `manifest.webmanifest`, `ocr/`).
- Lecture des tickets au choix : Gemini (offre gratuite), Claude, ChatGPT, Mistral (clé personnelle saisie dans Réglages, gardée sur l'appareil), ou sans IA (Tesseract.js en local, dossier `ocr/`).
- Données gardées sur l'appareil (localStorage), export / import JSON.

Mise en ligne : n'importe quel hébergement statique en HTTPS (Cloudflare Pages, Netlify, GitHub Pages).

Licences : Tesseract.js et tesseract.js-core sous licence Apache 2.0 ; données de langue fra (tessdata_best_int) sous Apache 2.0. `ocr/worker.min.js` est patché (langues passées en objet : `t.data` → `t.code`).
