# Verrou Tactile 2.0

Bloque les touchers pendant que les enfants regardent une vidéo. La vidéo et le son continuent.

## Installation
1. Installer `VerrouTactile.apk` (page *Releases* › « Verrou Tactile – dernière version »).
2. Accorder « Afficher par-dessus les autres applis ».
3. Choisir un code parent à 4 chiffres.
4. Facultatif : ajouter la tuile « Verrou tactile » aux réglages rapides.

## Utilisation
- **Verrouiller** : bouton de l'application, tuile ou notification (délai 3, 5 ou 10 s).
- **Déverrouiller** : appui de 2 s sur le cadenas, puis code. 3 erreurs = 30 s d'attente.
- **Code oublié** : redémarrer le téléphone, puis Paramètres › « Code oublié ? » (verrouillage d'écran du téléphone).

## Limites d'Android
- Accueil, Retour, gestes et notifications ne sont pas bloquables par une application ordinaire
  (utiliser l'épinglage d'application ; résultat variable selon les marques).
- Certaines applications (banque, paramètres système) masquent les couches superposées.
- Android 14+ : service au premier plan de type `specialUse`, à justifier sur Google Play.
- TECNO, Infinix, Xiaomi : l'économie de batterie peut arrêter le service.

## Code
`ui/` écrans · `lock/` service, couche, tuile · `data/` code et réglages · `permission/` · `notification/`.
Tests : `./gradlew testReleaseUnitTest` ; essai complet : `outils/essai.py` (émulateur).

## Signature stable (indispensable pour les mises à jour et Google Play)
Ajouter les secrets du dépôt `VT_KEYSTORE_B64` (clé `.jks` en base64, alias `verroutactile`)
et `VT_KEYSTORE_PASSWORD`. Le fichier `.aab` est alors produit.
