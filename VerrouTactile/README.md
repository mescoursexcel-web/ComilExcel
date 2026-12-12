# Verrou Tactile

Application Android qui bloque l'écran tactile pendant que les enfants regardent une vidéo.
La vidéo continue de jouer (YouTube, galerie, etc.), mais les touchers n'ont plus d'effet.

## Fonctionnement
- Une couche transparente se pose par-dessus toutes les applications et absorbe les touchers.
- **Verrouiller** : bouton dans l'appli, tuile « Verrou tactile » dans les réglages rapides, ou bouton dans la notification. Un délai (3, 5 ou 10 s) laisse le temps de lancer la vidéo.
- **Déverrouiller** : appui long de 2 s sur le petit cadenas en haut à droite, puis code parent à 4 chiffres.
- 3 codes faux → le clavier se bloque pendant 30 s.
- Option : garder l'écran allumé pendant le verrouillage.
- Code oublié : redémarrer le téléphone retire le verrou.

## Limites d'Android
Les boutons système (Accueil, Retour, gestes de navigation) et le volet de notifications
ne peuvent pas être bloqués par une application ordinaire. Pour les bloquer aussi, activez
l'**épinglage d'application** d'Android (Paramètres › Sécurité › Épinglage d'application)
et épinglez l'application vidéo avant de verrouiller.

## Compiler
**Android Studio** : Fichier › Ouvrir › dossier `VerrouTactile`, puis Build › Build APK(s).

**GitHub** : ce dossier est dans le dépôt ComilExcel. Chaque envoi qui modifie `VerrouTactile/`
lance l'action « Verrou Tactile – Construire l'APK ». L'APK se télécharge dans la page *Releases*
(version « Verrou Tactile – dernière version ») ou dans *Actions* › *Artifacts* › `VerrouTactile-apk`.

Android 8.0 minimum.
