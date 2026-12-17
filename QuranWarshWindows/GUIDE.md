# AL-QURAN WARSH pour Windows — القرآن الكريم برواية ورش

Version Windows (Electron) de l'application Android AL-QURAN WARSH : lecture du Saint Coran selon la riwaya **Warsh ‘an Nâfi‘**, écoute, mémorisation et tajwid. Le texte se lit entièrement hors connexion ; Internet ne sert qu'à écouter les récitations en ligne et à les télécharger.

## 1. Installer

1. Ouvrez la page **Releases** du dépôt, entrée **« AL-QURAN WARSH pour Windows – dernière version »**, et téléchargez `AL-QURAN-WARSH-Setup.exe`.
2. Lancez-le. Windows peut afficher « Windows a protégé votre ordinateur » (l'installateur n'est pas signé par un certificat payant) : cliquez sur **Informations complémentaires**, puis **Exécuter quand même**.
3. Choisissez le dossier d'installation. Un raccourci est créé sur le bureau et dans le menu Démarrer.

Windows 10 ou 11, 64 bits. L'installateur est reconstruit automatiquement à chaque envoi dans le dossier `QuranWarshWindows/` (workflow `.github/workflows/quran-warsh-windows.yml`).

Pour lancer depuis le code : `npm install` puis `npm start` dans le dossier `QuranWarshWindows`.

## 2. Ce que contient l'application

L'écran suit la même organisation que vos autres applications Windows : menu latéral (Lecture, Écoute, Apprentissage, Mon carnet, Système), barre supérieure avec recherche rapide (Ctrl+F), panneaux, fenêtres et notifications. Couleurs propres à AL-QURAN WARSH : émeraude, vert foncé, ivoire et or. Thème clair, sombre ou celui de Windows.

- **Accueil** : reprendre la lecture, six indicateurs (pages consultées, lecture du jour, versets mémorisés, révisions dues, leçons de tajwid réussies, favoris), verset à méditer, pages lues sur 7 jours, accès rapides.
- **Sourates et juz** : 114 sourates (filtre par nom ou numéro), 30 juz, 434 repères ۞.
- **Lecture** : versets les uns sous les autres, cartouche et basmala, taille du texte, sourate précédente / suivante, position enregistrée automatiquement.
- **Mushaf** : 604 pages du Mushaf de Médine en Warsh, **en double page** sur un grand écran (page impaire à droite, paire à gauche, comme un Mushaf imprimé). Flèche gauche du clavier = page suivante, flèche droite = page précédente.
- **Actions sur un verset** (clic) : écouter à partir du verset ou le verset seul, répéter un verset ou une plage, favoris avec collections, note, signet, copier avec la référence.
- **Recherche** hors connexion : mot arabe sans voyelles, nom ou numéro de sourate, `2:255`, `page 293`, `juz 30`.
- **Lecteur audio** : 10 récitateurs Warsh, verset en cours surligné, texte qui défile et pages qui tournent, vitesse ×0,5 à ×2, répétitions, lecture continue, touches multimédias du clavier, téléchargement pour l'écoute hors connexion.
- **Mémorisation** : objectifs, prochain passage du programme, révisions dues (révision espacée), séances avec masquage progressif et écoute répétée, auto-évaluation, progression par sourate, historique, programme et rappel quotidien.
- **Tajwid Warsh** : les 13 leçons de l'application Android (explication, exemples surlignés et écoutés, exercices, évaluation).
- **Paramètres** : thème, tailles du texte, mode d'ouverture, objectif, sauvegarde et restauration, authenticité du texte, sources.

## 3. Passer du téléphone à l'ordinateur

Le fichier de sauvegarde est **le même que celui de l'application Android** : favoris, notes, signets, historique, pages lues, mémorisation, scores de tajwid et réglages.
- Sur le téléphone : Paramètres › Sauvegarder, puis copiez le fichier sur l'ordinateur.
- Sur l'ordinateur : Paramètres › Restaurer, et choisissez le fichier. L'inverse fonctionne aussi.

Les données de l'ordinateur sont rangées dans `%APPDATA%\AL-QURAN WARSH\donnees.json` ; les fichiers audio téléchargés dans le sous-dossier `audio`.

## 4. Authenticité du texte

- Le texte vient de la base de l'application Android, elle-même contrôlée verset par verset contre la source officielle du Complexe du Roi Fahd (*KFGQPC Warsh Uthmanic Data v10*). `outils/preparer.py` la recopie sans aucune modification.
- À chaque compilation, le workflow refait ce contrôle et vérifie que les données Windows sont identiques octet pour octet à celles qu'il régénère.
- À chaque ouverture, l'application recalcule l'empreinte SHA-256 des 6214 versets ; si elle diffère de la référence, le texte n'est pas affiché.
- Police : *KFGQPC WARSH Uthmanic Script v10*, sans modification. Sa licence autorise la distribution gratuite, sans vente : l'application doit rester gratuite.
- Les leçons de tajwid et l'audio suivent les mêmes règles et réserves que la version Android (contenu à faire valider par un enseignant de la riwaya Warsh ; minutage audio utilisé seulement s'il compte exactement les versets Warsh).

## 5. Limites

- Le rappel quotidien s'affiche seulement si l'application est ouverte (même réduite).
- Les téléchargements audio demandent que l'application reste ouverte.
- L'installateur n'est pas signé numériquement : Windows SmartScreen affiche un avertissement au premier lancement.
