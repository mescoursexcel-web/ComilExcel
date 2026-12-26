package ne.cleanmasterpro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ne.cleanmasterpro.Interface
import ne.cleanmasterpro.ModeleVue

@Composable
private fun CarteOutil(outil: Outil, ouvrir: (Outil) -> Unit) {
    val (fond, icone, detail) = when (outil) {
        Outil.MEDIAS -> Triple(Menthe, Icons.Rounded.PhotoLibrary, "Doublons, photos similaires, rangement")
        Outil.APPLICATIONS -> Triple(Rose, Icons.Rounded.Apps, "Taille, utilisation, désinstallation")
        Outil.BATTERIE -> Triple(Azur, Icons.Rounded.BatteryChargingFull, "Température, santé et mémoire vive")
        Outil.MESSAGERIES -> Triple(Menthe, Icons.Rounded.Chat, "Fichiers WhatsApp et Telegram")
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(fond).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(Encre), contentAlignment = Alignment.Center) {
            Icon(icone, null, tint = fond)
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(outil.titre, color = Encre, fontWeight = FontWeight.Bold)
            Text(detail, color = Encre, fontSize = 12.sp)
        }
        Button(
            onClick = { ouvrir(outil) },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = Encre, contentColor = Color.White)
        ) { Text("Ouvrir") }
    }
}

@Composable
fun Accueil(ui: Interface, modele: ModeleVue, ouvrir: (Outil) -> Unit, versNettoyage: () -> Unit) {
    val e = ui.etat
    val demander = demandeurAcces(modele::actualiser)
    val part = if (e.total > 0) e.utilise.toFloat() / e.total else 0f
    val lancerAnalyse = { approfondie: Boolean ->
        if (ui.acces) {
            modele.analyser(approfondie)
            versNettoyage()
        } else demander()
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("CLEAN MASTER PRO", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("Votre téléphone, propre et optimisé.", fontSize = 13.sp)
        }

        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(Corail).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.clip(CircleShape).background(Nuit).padding(12.dp)) {
                Anneau(part, 160.dp, BleuCoche, Color.White) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${(part * 100).toInt()} %", color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Bold)
                        Text("utilisé", color = Color.White)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("Total" to e.total, "Utilisé" to e.utilise, "Disponible" to e.libre).forEach { (nom, v) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(taille(v), color = Encre, fontWeight = FontWeight.Bold)
                        Text(nom, color = Encre, fontSize = 12.sp)
                    }
                }
            }
        }

        BoutonPilule("ANALYSER ET NETTOYER", { lancerAnalyse(true) }, Modifier.fillMaxWidth().height(58.dp), !ui.enCours)
        BoutonPilule("Nettoyage intelligent (rapide)", { lancerAnalyse(false) }, Modifier.fillMaxWidth(), !ui.enCours)

        if (!ui.acces) Carte {
            Text("Autorisation nécessaire", fontWeight = FontWeight.Bold)
            Text("Pour trouver les fichiers inutiles, Android demande l'« accès à tous les fichiers ». Tout reste sur le téléphone : l'application n'a pas accès à Internet.")
            BoutonPilule("Autoriser", demander)
        }

        Text("Libérer plus d'espace", fontWeight = FontWeight.Bold)
        listOf(Outil.MEDIAS, Outil.APPLICATIONS, Outil.BATTERIE, Outil.MESSAGERIES).forEach { CarteOutil(it, ouvrir) }

        Carte {
            Text("Mémoire vive (RAM)", fontWeight = FontWeight.Bold)
            if (e.ramTotale > 0) {
                LinearProgressIndicator(
                    progress = { 1f - e.ramLibre.toFloat() / e.ramTotale },
                    modifier = Modifier.fillMaxWidth().height(8.dp)
                )
                Text("${taille(e.ramTotale - e.ramLibre)} utilisés · ${taille(e.ramLibre)} disponibles")
            }
        }

        Carte {
            Text("État du téléphone", fontWeight = FontWeight.Bold)
            if (e.alertes.isEmpty()) Text("Aucune alerte sur le stockage, la RAM ou la température.")
            else e.alertes.forEach { Text("• $it", color = MaterialTheme.colorScheme.error) }
            val batterie = listOfNotNull(
                e.batterie?.let { "Batterie $it %" },
                e.temperature?.let { "%.1f °C".format(it) }
            )
            if (batterie.isNotEmpty()) Text(batterie.joinToString(" · "))
        }
    }
}
