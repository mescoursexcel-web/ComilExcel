# AL-QURAN WARSH — القرآن الكريم برواية ورش

Application Android (Kotlin, Jetpack Compose) de lecture du Saint Coran selon la riwaya **Warsh ‘an Nafi‘**, Mushaf de Médine. Version 1.0 : le cœur de l'application. Tout fonctionne hors connexion : l'application ne demande aucune permission, pas même Internet.

## 1. Installer l'APK

1. Ouvrez la page **Releases** du dépôt, entrée **« AL-QURAN WARSH – dernière version »**, et téléchargez `AL-QURAN-WARSH.apk` (environ 15 Mo).
2. Ouvrez le fichier sur le téléphone et autorisez « installer des applications inconnues » si Android le demande.

Android 10 minimum. L'APK est reconstruit automatiquement à chaque envoi dans le dossier `QuranWarsh/` (workflow `.github/workflows/quran-warsh.yml`). Il est signé avec la même clé que CompilExcel (secrets `CX_KEYSTORE_B64` / `CX_KEYSTORE_PASSWORD`) : chaque nouvelle version s'installe par-dessus la précédente sans perdre les favoris.

Compilation sur PC : ouvrir le dossier `QuranWarsh` dans Android Studio, puis **Build › Build APK(s)**, ou `./gradlew assembleRelease`.

## 2. Utilisation

**Accueil** : reprendre la dernière lecture, lecture du jour (objectif de pages), verset à méditer (renouvelable), accès aux sourates, juz, Mushaf, recherche, favoris, signets, historique, progression (pages consultées, graphique des 7 derniers jours).

**Index** : 114 sourates (recherche par nom ou numéro), 30 juz, et la liste des 434 signes ۞ du Mushaf, regroupés par juz.

**Mode lecture** : versets les uns sous les autres, cartouche et basmala en tête de sourate, numéro de page indiqué au passage d'une page. Boutons A− / A+, plein écran, passage au Mushaf, sourate précédente / suivante en bas de liste. La position est enregistrée automatiquement.

**Mode Mushaf** : les 604 pages du Mushaf de Médine (Warsh), cadre doré, cartouches des sourates. On tourne les pages vers la gauche comme dans un Mushaf imprimé. Un **appui long** sur un verset le surligne et ouvre ses actions ; un appui simple bascule le plein écran. Icône loupe-page : aller à une page.

**Actions sur un verset** (toucher un verset en mode lecture, appui long en mode Mushaf) : favoris avec collections, note personnelle, signet, copier, partager (avec la référence), changer de mode.

**Recherche** (hors connexion) : mot ou expression arabe sans voyelles (`الرحمن`), nom de sourate (`Baqarah`, `Yasin`), numéro (`36`), référence (`2:255`), page (`page 293`), juz (`juz 30`). Les voyelles, signes et variantes de l'alif sont ignorés : « العالمين » retrouve « العلمين ».

**Paramètres** : thème clair / sombre / système, taille du texte (lecture et Mushaf, avec aperçu), mode d'ouverture des sourates, écran allumé, objectif quotidien, sauvegarde et restauration (fichier JSON), état d'intégrité du texte, sources.

## 3. Authenticité du texte

- **Source unique** : *KFGQPC Warsh Uthmanic Data v10* (2021-08-05), publiée par le Complexe du Roi Fahd pour l'impression du Saint Coran (qurancomplex.gov.sa), copie conservée dans `donnees/warshData_v10.json`.
- **Police** : *KFGQPC WARSH Uthmanic Script v10*, police officielle du même Complexe, intégrée sans modification.
- **Aucun texte saisi ou généré** : `outils/construire_base.py` recopie les versets tels quels (seuls les espaces de début et de fin sont retirés). La basmala affichée en tête des sourates est extraite du verset 27:30 du même texte.
- **Contrôles automatiques** à chaque compilation : 114 sourates, 6214 versets (compte médinois de Warsh), numérotation continue, 604 pages, 30 juz, numéro final de chaque verset ; puis `outils/verifier_base.py` compare la base embarquée à la source, caractère par caractère.
- **Contrôle dans l'application** : à chaque ouverture, l'empreinte SHA-256 des 6214 versets est recalculée et comparée à la valeur de référence. En cas d'écart, le texte n'est pas affiché.

Empreinte de référence : `ccd873d4d74f0b38ae67cf816d65e09674a3fb8afb405b4406decf586b9cc621`

### À faire valider par une personne qualifiée en riwaya Warsh (exigence n° 7 du cahier des charges)

- La lecture complète du rendu à l'écran (signes de Warsh, pauses, sajda) sur au moins deux téléphones.
- Le mode Mushaf : un verset qui commence en bas d'une page et se termine sur la suivante est affiché en entier sur sa première page (la source ne donne pas le découpage par ligne).
- Les signes ۞ : la liste reprend ceux présents dans le texte officiel. La numérotation des hizb (1 à 60) et de leurs fractions n'est pas encore affichée : la source ne la fournit pas, et elle ne sera pas déduite par calcul. Elle viendra d'une table officielle vérifiée.

## 4. Mettre à jour le texte

1. Placer le nouveau fichier JSON officiel KFGQPC dans `donnees/`.
2. `python3 outils/construire_base.py donnees/<fichier>.json app/src/main/assets/quran_warsh.db app/src/main/java/ne/quranwarsh/data/IntegriteCoran.kt` (le script s'arrête au moindre problème).
3. Augmenter `VERSION_BASE` dans le script (l'application recopiera la nouvelle base) et `versionCode` dans `app/build.gradle.kts`.
4. Faire relire, puis envoyer : la compilation refait tous les contrôles.

## 5. Licences

- Texte et police : © King Fahd Glorious Quran Printing Complex. La licence de la police autorise l'usage, la copie et la distribution gratuits, **sans modification ni vente**. L'application doit donc rester gratuite (y compris sur le Play Store).
- Code de l'application : propriété de l'auteur du dépôt.

## 6. Prochaines versions

- **V2** : lecteur audio Warsh (verset par verset, répétition, arrière-plan, téléchargement), avec vérification de la correspondance de chaque fichier audio avec la numérotation Warsh.
- **V3** : mémorisation (hifz), traduction française et tafsir avec sources citées.
- **V4** : école de tajwid Warsh (contenus à faire valider), widget, partage en image.
