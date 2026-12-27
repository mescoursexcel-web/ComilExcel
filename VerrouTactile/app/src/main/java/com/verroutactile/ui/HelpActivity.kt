package com.verroutactile.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.widget.LinearLayout
import android.widget.TextView
import com.verroutactile.R

class HelpActivity : BaseActivity() {
    companion object {
        const val PRIVACY = "privacy"
    }

    private val help = listOf(
        "Configurer le code parent" to "Saisissez 4 chiffres dans la section 2, puis « Enregistrer le code ». Pour le changer, l'ancien code est demandé.",
        "Accorder l'autorisation" to "Section 1 › « Accorder l'autorisation », puis activez Verrou Tactile dans « Afficher par-dessus les autres applis ».",
        "Verrouiller" to "Choisissez le délai, touchez « Verrouiller l'écran » et lancez la vidéo. Plus rapide : ajoutez la tuile « Verrou tactile » aux réglages rapides (glissez deux fois vers le bas, puis touchez le crayon).",
        "Déverrouiller" to "Appuyez 2 secondes sur le cadenas en haut à droite, puis tapez le code parent. Après 3 erreurs, attendez 30 secondes.",
        "Code oublié" to "Redémarrez le téléphone pour retirer le verrou. Puis Paramètres › « Code oublié ? » : le verrouillage d'écran du téléphone permet de choisir un nouveau code.",
        "Arrêter le service" to "Touchez « Arrêter le service » et confirmez.",
        "Bloquer Accueil et Retour" to "Android ne permet pas à une application ordinaire de bloquer ces boutons ni les notifications. Activez « Épinglage d'application » dans les Paramètres Android. Lancez la vidéo, touchez la tuile, puis épinglez l'application vidéo avant la fin du délai.",
        "Batterie" to "Sur certains téléphones (TECNO, Infinix, Xiaomi…), si le verrou s'arrête tout seul, autorisez Verrou Tactile à fonctionner en arrière-plan dans les réglages de batterie."
    )

    private val privacy = listOf(
        "Aucune donnée collectée" to "Verrou Tactile fonctionne entièrement sur votre téléphone. Elle n'a pas l'autorisation d'accéder à Internet, ne contient ni publicité ni outil de suivi.",
        "Code parent" to "Seule une empreinte chiffrée du code est conservée sur l'appareil. Elle n'est jamais transmise.",
        "Autorisations" to "Affichage par-dessus les applis : poser la couche qui bloque les doigts. Service au premier plan et notification : garder le verrou actif et indiquer son état.",
        "Suppression" to "Désinstaller l'application efface toutes ses données."
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPage(R.layout.activity_help)
        val isPrivacy = intent.getBooleanExtra(PRIVACY, false)
        if (isPrivacy) findViewById<TextView>(R.id.txtHeader).text = "Confidentialité"
        val content = findViewById<LinearLayout>(R.id.content)
        val inflater = LayoutInflater.from(this)
        for ((title, body) in if (isPrivacy) privacy else help) {
            val card = inflater.inflate(R.layout.item_help, content, false)
            card.findViewById<TextView>(R.id.title).text = title
            card.findViewById<TextView>(R.id.body).text = body
            content.addView(card)
        }
    }
}
