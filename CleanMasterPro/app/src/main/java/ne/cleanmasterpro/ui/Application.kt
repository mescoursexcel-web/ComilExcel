package ne.cleanmasterpro.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.IconButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ne.cleanmasterpro.ModeleVue

enum class Onglet(val titre: String) {
    ACCUEIL("Accueil"), NETTOYAGE("Nettoyage"), STOCKAGE("Stockage"), HISTORIQUE("Historique"), PARAMETRES("Réglages")
}

enum class Outil(val titre: String) {
    APPLICATIONS("Applications"), BATTERIE("Batterie et mémoire"), MEDIAS("Doublons, médias et rangement"), MESSAGERIES("WhatsApp et Telegram")
}

@Composable
fun Application(modele: ModeleVue) {
    val ui by modele.ui.collectAsStateWithLifecycle()
    var onglet by rememberSaveable { mutableStateOf(Onglet.ACCUEIL) }

    var outil by rememberSaveable { mutableStateOf<Outil?>(null) }

    ThemeApp(ui.preferences.theme) {
        BackHandler(onglet != Onglet.ACCUEIL) { onglet = Onglet.ACCUEIL }
        BackHandler(outil != null) { outil = null }
        Scaffold(
            topBar = {
                outil?.let { o ->
                    TopAppBar(
                        title = { Text(o.titre) },
                        navigationIcon = {
                            IconButton(onClick = { outil = null }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Retour") }
                        }
                    )
                }
            },
            bottomBar = {
                NavigationBar {
                    Onglet.entries.forEach { o ->
                        val icone = when (o) {
                            Onglet.ACCUEIL -> Icons.Rounded.Home
                            Onglet.NETTOYAGE -> Icons.Rounded.CleaningServices
                            Onglet.STOCKAGE -> Icons.Rounded.PieChart
                            Onglet.HISTORIQUE -> Icons.Rounded.History
                            Onglet.PARAMETRES -> Icons.Rounded.Settings
                        }
                        NavigationBarItem(
                            selected = outil == null && o == onglet,
                            onClick = { onglet = o; outil = null },
                            icon = { Icon(icone, contentDescription = o.titre) },
                            label = { Text(o.titre, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                        )
                    }
                }
            }
        ) { marges ->
            Box(Modifier.fillMaxSize().padding(marges)) {
                when (outil) {
                    Outil.APPLICATIONS -> EcranApplications()
                    Outil.BATTERIE -> EcranBatterie(ui, modele::actualiser) { outil = Outil.APPLICATIONS }
                    Outil.MEDIAS -> EcranMedias(ui, modele)
                    Outil.MESSAGERIES -> EcranMessageries(ui, modele)
                    null -> Crossfade(onglet, label = "onglet") { o ->
                    when (o) {
                        Onglet.ACCUEIL -> Accueil(ui, modele, { outil = it }) { onglet = Onglet.NETTOYAGE }
                        Onglet.NETTOYAGE -> Nettoyage(ui, modele)
                        Onglet.STOCKAGE -> Stockage(ui, modele) { onglet = Onglet.NETTOYAGE }
                        Onglet.HISTORIQUE -> EcranHistorique(modele)
                        Onglet.PARAMETRES -> Parametres(ui, modele)
                    }
                    }
                }
            }
        }

        ui.bilan?.let { b ->
            AlertDialog(
                onDismissRequest = modele::fermerBilan,
                title = { Text(if (b.annule) "Nettoyage interrompu" else "Nettoyage terminé") },
                text = {
                    Text(
                        "${taille(b.libere)} libérés\n${b.supprimes.size} élément(s) supprimé(s)" +
                            if (b.ignores.isEmpty()) ""
                            else "\n${b.ignores.size} conservé(s) : modifiés depuis l'analyse, protégés ou refusés par Android"
                    )
                },
                confirmButton = { TextButton(onClick = modele::fermerBilan) { Text("Fermer") } }
            )
        }
    }
}
