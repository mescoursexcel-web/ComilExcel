# Les ressources de l'application (police coranique, base du Coran) sont chargées par identifiant ou par nom :
# elles ne sont pas concernées par l'obscurcissement du code.
-keep class ne.quranwarsh.data.** { *; }
# Le ViewModel est créé par réflexion à partir de son constructeur (Application).
-keep class ne.quranwarsh.ui.AppViewModel { <init>(android.app.Application); }
