# AL-QURAN WARSH — القرآن الكريم برواية ورش

Application Android (Kotlin, Jetpack Compose) de lecture du Saint Coran selon la riwaya **Warsh ‘an Nafi‘**, Mushaf de Médine. Version 4.2 : lecture du Coran, lecteur audio Warsh, mémorisation (hifz), école de tajwid Warsh et widgets d'écran d'accueil. La lecture du texte fonctionne entièrement hors connexion ; Internet ne sert qu'à écouter en ligne et à télécharger les récitations.

## 1. Installer l'APK

1. Ouvrez la page **Releases** du dépôt, entrée **« AL-QURAN WARSH – dernière version »**, et téléchargez `AL-QURAN-WARSH.apk` (environ 7 Mo).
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

**Lecteur audio** (tuile « Lecteur audio », casque dans les écrans de lecture, actions d'un verset) :
- 10 récitateurs en riwaya Warsh ‘an Nafi‘ : Al-Hussary, Yassine Al-Jazairi, Abdulbasit, Al-Dossari, Al-Qazabri, Al-Kouchi, Saayed, Belalia, Benkirane, Gharbi.
- Écouter une sourate, à partir d'un verset, ou un verset seul ; lecture continue (sourate suivante) ou arrêt en fin de sourate.
- Répétition d'un verset ou d'une plage de versets, de 1 à 50 fois ou en boucle. Pour une plage, au choix : répéter **chaque verset** N fois avant de passer au suivant, ou répéter **toute la plage** N fois.
- Vitesse de ×0,5 à ×2, verset précédent / suivant, barre de progression.
- Verset en cours surligné ; le texte défile et les pages du Mushaf tournent avec la récitation (option « Suivre la récitation »).
- Lecture en arrière-plan, notification et commandes sur l'écran de verrouillage.
- Téléchargement sourate par sourate ou du Coran entier pour l'écoute hors connexion ; espace occupé et suppression.

**Mémorisation** (tuile « Mémorisation ») :
- *Aujourd'hui* : objectifs du jour (nouveaux versets, révisions), graphique de la semaine, prochain passage du programme, révisions dues.
- *Séance* : masquage progressif du texte (tout visible, ¼ caché, ½ caché, premier mot, tout caché), un verset se dévoile d'un toucher ; écoute « chaque verset N fois puis le suivant » ou « tout le passage N fois » ; auto-évaluation (Bien / Hésitant / À revoir).
- *Révision espacée* : un passage bien récité revient après 1, 3, 7, 14, 30 puis 60 jours ; hésitant ou à revoir, il revient le lendemain.
- *Progression* : versets appris sur 6214, versets bien ancrés, sourates complètes, barre par sourate.
- *Historique* de toutes les séances ; *Programme* : ordre d'apprentissage (Al-Fâtiha puis Juz ‘Amma à rebours, 114 → 1, 1 → 114, ou liste personnelle), objectifs quotidiens et hebdomadaires, nombre de répétitions, rappel quotidien à l'heure choisie.
- Le masquage ne modifie jamais le texte : les mots masqués sont seulement rendus invisibles.

**École de tajwid Warsh** (tuile « Tajwid Warsh ») : 13 leçons sur trois niveaux.
- *Débutant* : la riwaya Warsh ‘an Nâfi‘ ; les signes du Mushaf ; nûn sâkin et tanwîn ; mîm sâkin et silat mîm al-jam‘.
- *Intermédiaire* : les prolongations (6 temps pour le muttasil et le munfasil) ; madd al-badal et madd al-lîn ; le hamza (ibdâl, tashîl) ; le naql.
- *Avancé* : taqlîl et imâla ; tarqîq et tafkhîm du râ’ ; taghlîz du lâm ; waqf et ibtidâ’ ; autres particularités (idghâm du dâl de qad, yâ’ al-idhâfa, yâ’ az-zawâ’id).
- Chaque leçon : explication, exemples tirés du texte officiel avec le mot concerné surligné, écoute de l'exemple (1 ou 3 fois), exercices corrigés et évaluation. Une leçon est réussie à 70 % ; le meilleur score est gardé et sauvegardé avec vos données.

**Widgets** (appui long sur l'écran d'accueil du téléphone › Widgets › Al-Quran Warsh) :
- *Reprendre ma lecture* : dernière sourate, verset ou page du Mushaf ; un toucher rouvre l'application au même endroit.
- *Verset du jour* : le même verset que la carte de l'accueil, dessiné avec la police officielle Warsh ; un toucher ouvre le verset.
- *Mémorisation* : versets à réviser aujourd'hui et versets appris ; un toucher ouvre le hifz.
- Les widgets se mettent à jour quand vous lisez ou terminez une séance, et toutes les 3 heures. Ouvrez l'application une première fois après l'installation pour qu'ils affichent le texte.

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

### Tajwid : contrôle et validation

- Le contenu est dans `app/src/main/assets/tajwid_warsh.json` : un enseignant peut le relire et le corriger sans toucher au code.
- Les exemples ne contiennent pas de texte coranique recopié : seulement une référence (sourate:verset) et le mot à surligner. L'application affiche le verset depuis la base vérifiée.
- `outils/verifier_tajwid.py` vérifie à chaque compilation que les 55 exemples existent bien dans leur verset et que chaque question a une bonne réponse valide.
- **À faire valider par une personne compétente en riwaya Warsh** (exigence du cahier des charges) : l'exactitude de chaque règle, des durées et des exceptions, et le choix des exemples. L'application l'indique en tête de l'école de tajwid.

### Audio : choix de la source et contrôles

- **Source** : mp3quran.net, API v3 (récitations classées « Rewayat Warsh A'n Nafi' »). Une sourate = un fichier complet ; le minutage verset par verset vient de l'API `ayat_timing`, en numérotation Warsh (vérifié : 285 versets pour Al-Baqarah, 122 pour Al-Mâ'ida, 7 pour Al-Fâtiha).
- **Source écartée** : EveryAyah. Ses dossiers Warsh sont découpés selon la numérotation Hafs (286 versets pour Al-Baqarah, 120 pour Al-Mâ'ida) : chaque fichier ne correspond pas au verset Warsh de même numéro.
- **Contrôle automatique** : pour chaque sourate et chaque récitateur, le minutage n'est accepté que s'il compte exactement les versets Warsh de la sourate, numérotés sans trou, avec des temps croissants. Sinon, la sourate est lue en entier, sans surlignage ni répétition, et un message l'indique.
- **À faire écouter par une personne qualifiée** : la conformité de chaque récitation à la riwaya Warsh, et la justesse du minutage (début et fin de chaque verset) pour quelques sourates par récitateur.
- **Licence** : vérifier auprès de mp3quran.net les conditions de réutilisation des enregistrements avant une publication sur le Play Store.

## 4. Mettre à jour le texte

1. Placer le nouveau fichier JSON officiel KFGQPC dans `donnees/`.
2. `python3 outils/construire_base.py donnees/<fichier>.json app/src/main/assets/quran_warsh.db app/src/main/java/ne/quranwarsh/data/IntegriteCoran.kt` (le script s'arrête au moindre problème).
3. Augmenter `VERSION_BASE` dans le script (l'application recopiera la nouvelle base) et `versionCode` dans `app/build.gradle.kts`.
4. Faire relire, puis envoyer : la compilation refait tous les contrôles.

## 5. Licences

- Texte et police : © King Fahd Glorious Quran Printing Complex. La licence de la police autorise l'usage, la copie et la distribution gratuits, **sans modification ni vente**. L'application doit donc rester gratuite (y compris sur le Play Store).
- Code de l'application : propriété de l'auteur du dépôt.

## 6. Prochaines versions

- Partage de versets en image.
- Traduction et tafsir : mis de côté pour l'instant (les traductions disponibles suivent la numérotation Hafs).
