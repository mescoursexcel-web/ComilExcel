# CompilExcel — Guide (phase 1 : le cœur)

Application Android (Kotlin, Jetpack Compose, Room) qui compile plusieurs fichiers Excel selon un modèle. Tout fonctionne hors ligne : l'application ne demande pas la permission Internet.

## 1. Obtenir l'APK

Prérequis : un PC avec **Android Studio** (version Ladybug 2024.2 ou plus récente). Il fournit le JDK 17 et le SDK Android 35. Le premier lancement nécessite Internet pour télécharger les bibliothèques.

1. Décompressez `CompilExcel.zip`, puis ouvrez le dossier `CompilExcel` dans Android Studio (**File › Open**).
2. Attendez la fin de la synchronisation Gradle (barre en bas de la fenêtre).
3. Menu **Build › Build App Bundle(s) / APK(s) › Build APK(s)**.
4. L'APK se trouve dans `app/build/outputs/apk/debug/app-debug.apk`. Copiez-le sur le téléphone et ouvrez-le (autorisez « installer des applications inconnues »).

En ligne de commande : `./gradlew assembleRelease` (Windows : `gradlew.bat assembleRelease`). Le fichier produit est `app/build/outputs/apk/release/app-release.apk`. Il est signé avec la clé de débogage, ce qui suffit pour l'installer. Pour une publication sur le Play Store, créez votre propre clé (**Build › Generate Signed App Bundle / APK**).

Pour lancer les tests du moteur : `./gradlew test`.

Android minimum : 8.0 (API 26).

> Le code n'a pas pu être compilé en APK dans l'environnement où il a été écrit (pas de SDK Android). Le moteur de compilation, lui, a été compilé et testé (voir §5). Si Android Studio signale une erreur à la première compilation, copiez-moi le message et je corrige.

## 2. Utilisation

**Importer des fichiers**
- Onglet **Fichiers › Importer**, ou raccourci de l'accueil. Choisissez d'abord la provenance (WhatsApp, Telegram, Gmail, Bluetooth, mémoire interne, carte SD, Téléchargements, Drive…). Le sélecteur Android permet ensuite de choisir plusieurs fichiers d'un coup.
- **Récupérer les fichiers WhatsApp** ouvre directement le dossier *WhatsApp Documents*.
- On peut aussi **partager** un fichier vers CompilExcel depuis WhatsApp, Telegram, Gmail ou un gestionnaire de fichiers. L'application devine la provenance et demande confirmation.
- Formats acceptés : `.xlsx`, `.xls`, `.csv`. Un fichier déjà importé (contenu identique) est refusé. L'application travaille sur une copie privée : l'original n'est jamais modifié.

**Modèles**
- **Créer un modèle** : nom, colonnes, type de chaque colonne, colonnes obligatoires, critères de doublon, ordre des colonnes.
- **Importer un modèle Excel** : l'application lit les en-têtes, propose un type pour chaque colonne et affiche un aperçu. Vous corrigez si besoin, puis vous enregistrez.
- Depuis la liste, vous pouvez modifier, renommer, dupliquer ou supprimer un modèle. La suppression conserve les fichiers et les compilations.

**Compiler** (onglet *Compiler*)
1. **Sélection** : choisissez le modèle et les fichiers.
2. **Correspondances** : pour chaque fichier et chaque colonne du modèle, l'application propose la colonne source et indique son niveau de confiance :
   - *Identique* ou *Mémorisée* : validée d'office.
   - *À confirmer* : à valider de votre main.
   - *Absente* : la colonne manque dans le fichier.
   Les dates ambiguës (05/06/2010) demandent de préciser l'ordre jj/mm ou mm/jj du fichier. Pour une colonne supplémentaire, choisissez *Ignorer* ou *Ajouter au modèle*.
3. **Contrôle** : nombre de lignes, anomalies par catégorie, doublons potentiels. Vous pouvez corriger une valeur, ignorer une anomalie, et cocher les doublons à retirer (rien n'est supprimé sans validation). **Compiler et enregistrer** crée le fichier compilé, le rapport d'anomalies, et mémorise les correspondances.

**Résultats**
- Tableau compilé avec recherche et tri par colonne, et onglet *Anomalies*.
- Le menu d'export permet de choisir le nom et le dossier du fichier : Excel `.xlsx`, CSV `.csv` (séparateur `;`, UTF-8) ou rapport d'anomalies `.xlsx`.

**Renommer une compilation** : dans l'écran du résultat, touchez le crayon en haut. Le nouveau nom s'applique à toutes les versions de la compilation.

**PDF des manquants** : onglet *Suivi des envois* › **PDF des manquants à signer**. Le PDF reprend l'en-tête officiel et la liste numérotée des établissements qui n'ont pas encore envoyé leur liste. Il est signé par le signataire réglé dans Paramètres › Examen (par défaut « Le Chef Service Examens et Concours »).

**Année de l'examen** (Paramètres › Examen)
- Tapez l'année de l'examen (ex. 2027) puis **Enregistrer l'année**. Elle remplace l'année écrite dans le nom de la compilation (« BEPC 2026 » devient « BEPC 2027 ») dans la liste des manquants envoyée par WhatsApp, le titre du PDF, le nom des fichiers exportés et le nom proposé pour une nouvelle compilation. Laissez vide pour garder les noms tels quels.

## 3. Règles de typage

| Type | Traitement |
|---|---|
| Nompropre | Majuscule à chaque mot (aussi après « / » et « ( ») ; point final retiré ; accents, apostrophes et traits d'union gardés ; « de, du, la… » en minuscules ; sigles (CEG, CES) conservés |
| Date (jj/mm/aaaa) | Reconnaît 2026-11-29, 29-11-2026, 29/11/2026, 29.11.2026, 29 novembre 2026 et les vraies dates Excel. Les dates impossibles sont signalées, les ordres jour/mois douteux sont soumis à l'utilisateur. Fautes de frappe corrigées et signalées (23/O1/2011, 08//08/2008) ; « 00/00/0000 » laissé vide ; année à 3 ou 5 chiffres (19/04/208) : correction proposée ; année impossible (3010) ou date de naissance dans le futur : signalée. Le fichier final contient de vraies dates Excel au format jj/mm/aaaa |
| Nombre entier / décimal | Virgule décimale et espaces de milliers acceptés |
| Montant | Comme décimal ; « FCFA », « F », « XOF », « € » retirés |
| Téléphone, Matricule | Gardés en texte : les zéros initiaux sont conservés |
| Liste déroulante | La valeur doit figurer dans la liste ; la valeur la plus proche est proposée sinon |

**Harmonisation après compilation** : dans les colonnes de texte, de liste et de noms de lieux ou d'établissements, les variantes d'une même valeur venues de fichiers différents (« Nigérienne », « Nigerienne », « Nigeriénne ») sont ramenées à la forme la plus fréquente. Les noms de personnes ne sont jamais modifiés.

**Colonne Établissement absente d'un fichier** : l'application cherche le nom de l'établissement dans le titre au-dessus du tableau (« Établissement : CEG Tondibiah »), le nom de la feuille, le nom du fichier, puis le bas de page (« Le Directeur du CES… »). Si la liste des établissements est utilisée, les abréviations sont reconnues et la forme officielle est retenue. Le nom trouvé est rempli d'office sur toutes les lignes et reste modifiable à l'étape des correspondances. S'il est introuvable, l'application demande de le proposer (avec des suggestions tirées de la liste) ou de le laisser vide avant de continuer.

**Établissement non reconnu** : un nom absent de la liste des établissements (trouvé dans un fichier, saisi, ou présent dans les lignes compilées) est signalé à l'étape des correspondances, à l'étape de contrôle et dans le suivi des envois. Le bouton « Associer ou ajouter » permet soit de l'associer à un établissement de la liste (il en devient une abréviation, reconnue dans toutes les compilations), soit de l'ajouter comme nouvel établissement avec son statut Public ou Privé ; l'écriture lue dans le fichier est alors gardée comme abréviation. Le contrôle est relancé aussitôt.

**Doublons** : si aucun critère n'est coché dans le modèle, la colonne du nom de la personne (« Prénom et Nom ») sert de critère. Les lignes d'un canevas prénumérotées mais sans nom sont retirées.
| Booléen | oui/non, o/n, vrai/faux, 1/0, x → Oui / Non |

Fichier Excel produit : en-têtes en gras sur fond vert, première ligne figée, filtres activés, largeur des colonnes ajustée.

## 4. Ce qui est livré, ce qui reste (phase 2)

**Livré** :
- import multi-sources avec anti-doublon ;
- modèles (création manuelle, import depuis Excel, gestion) ;
- typage complet ;
- mémorisation des correspondances ;
- moteur de compilation (colonnes dans un ordre différent, colonnes manquantes ou supplémentaires, lignes vides, doublons, anomalies) ;
- écran de contrôle avec corrections ;
- rapport d'anomalies séparé ;
- export xlsx/csv ;
- tableau de bord ;
- mode clair / sombre.

**Phase 2** :
- compilation incrémentale et versions (consultation, restauration) ;
- modification des données d'un résultat ;
- module anomalies indépendant (filtres, validations après coup) ;
- gestion avancée des sources (sources nommées, dossier favori) ;
- surveillance des dossiers (WorkManager) ;
- historique des opérations ;
- sauvegarde et restauration complètes vers un autre téléphone.

## 5. Tests effectués sur le moteur

Le moteur (dossier `engine/`) est du Kotlin pur. Il a été compilé et testé sur ordinateur avec de vrais fichiers `.xlsx` et `.csv`. Tous les tests passent :
- Nompropre ;
- dates (formats variés, date impossible, ordre mm/jj détecté) ;
- zéros initiaux ;
- montants en FCFA ;
- ligne d'en-têtes sous un titre ;
- colonnes dans un ordre différent ;
- correspondance mémorisée ;
- colonne absente ;
- doublon détecté puis retiré après validation ;
- relecture du fichier produit ;
- 20 000 lignes compilées, écrites et relues en environ 2 secondes.

Le fichier produit s'ouvre correctement dans LibreOffice et openpyxl.

Restent à tester sur un vrai téléphone : l'interface, le partage depuis WhatsApp et la lecture des `.xls`. Ces derniers sont lus par Apache POI ; en cas d'échec, l'application conseille de réenregistrer le fichier en `.xlsx`.
