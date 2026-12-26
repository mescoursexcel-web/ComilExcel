package ne.cleanmasterpro.ui

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import ne.cleanmasterpro.Interface
import ne.cleanmasterpro.data.Appli
import ne.cleanmasterpro.data.Applications

private enum class Tri(val titre: String) { TAILLE("Taille"), INUTILISEES("Peu utilisées"), USAGE("Plus utilisées"), NOM("Nom") }

private fun duree(ms: Long) = if (ms >= 3_600_000) "${ms / 3_600_000} h ${ms / 60_000 % 60} min" else "${ms / 60_000} min"

private fun parametresAppli(c: Context, paquet: String) =
    lancer(c, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$paquet")))

@Composable
fun EcranApplications() {
    val c = LocalContext.current
    var version by remember { mutableIntStateOf(0) }
    var tri by remember { mutableStateOf(Tri.TAILLE) }
    // Au retour des paramètres ou d'une désinstallation, la liste est relue.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { version++ }
    val acces = remember(version) { Applications.accesUsage(c) }
    val liste by produceState<List<Appli>?>(null, version) {
        value = withContext(Dispatchers.IO) { Applications.lister(c.applicationContext) }
    }

    val applis = liste
    if (applis == null) {
        Column(Modifier.fillMaxSize().padding(24.dp)) { CircularProgressIndicator(); Text("Lecture des applications…") }
        return
    }
    val limite = System.currentTimeMillis() - 30L * 86_400_000
    val affichees = when (tri) {
        Tri.TAILLE -> applis.sortedByDescending { it.taille ?: 0 }
        Tri.INUTILISEES -> applis.filter { it.installee < limite && (it.derniere ?: 0) < limite }
            .sortedByDescending { it.taille ?: 0 }
        Tri.USAGE -> applis.filter { it.duree7j > 0 }.sortedByDescending { it.duree7j }
        Tri.NOM -> applis.sortedBy { it.nom.lowercase() }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!acces) item {
            Carte {
                Text("Accès aux données d'utilisation", fontWeight = FontWeight.Bold)
                Text("Sans cette autorisation facultative, Android ne communique ni la taille ni l'utilisation des autres applications.")
                Button(onClick = { lancer(c, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) { Text("Autoriser") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (if (acces) Tri.entries.take(2) else listOf(Tri.NOM)).forEach { t ->
                    FilterChip(tri == t, { tri = t }, { Text(t.titre) })
                }
            }
            if (acces) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Tri.entries.drop(2).forEach { t -> FilterChip(tri == t, { tri = t }, { Text(t.titre) }) }
            }
            Text(
                "${affichees.size} application(s)" +
                    if (tri == Tri.INUTILISEES) " sans utilisation enregistrée par Android depuis 30 jours" else ""
            )
        }
        items(affichees, key = { it.paquet }) { a ->
            Carte {
                Text(a.nom, fontWeight = FontWeight.Bold)
                a.taille?.let { Text("${taille(it)} dont cache ${taille(a.cache ?: 0)}") }
                if (acces) Text(
                    (a.derniere?.let { "Dernière utilisation : ${date(it)}" } ?: "Aucune utilisation enregistrée") +
                        if (a.duree7j >= 60_000) "\nÉcran (environ 7 jours) : ${duree(a.duree7j)}" else ""
                )
                Row {
                    TextButton(onClick = { parametresAppli(c, a.paquet) }) { Text("Paramètres") }
                    TextButton(onClick = {
                        lancer(c, Intent(Intent.ACTION_DELETE, Uri.parse("package:${a.paquet}")))
                    }) { Text("Désinstaller") }
                }
            }
        }
    }
}

private fun lireBatterie(c: Context): List<Pair<String, String>> {
    val i = c.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return emptyList()
    fun n(cle: String) = i.getIntExtra(cle, -1)
    val sante = when (n(BatteryManager.EXTRA_HEALTH)) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Bonne"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Surchauffe"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Hors service"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Surtension"
        BatteryManager.BATTERY_HEALTH_COLD -> "Trop froide"
        else -> "Non communiquée"
    }
    val etat = when (n(BatteryManager.EXTRA_STATUS)) {
        BatteryManager.BATTERY_STATUS_CHARGING -> "En charge"
        BatteryManager.BATTERY_STATUS_DISCHARGING -> "Sur batterie"
        BatteryManager.BATTERY_STATUS_FULL -> "Chargée"
        BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Branchée, sans charge"
        else -> "Inconnu"
    }
    val chauffe = when (c.getSystemService(PowerManager::class.java).currentThermalStatus) {
        PowerManager.THERMAL_STATUS_NONE -> "Normal"
        PowerManager.THERMAL_STATUS_LIGHT -> "Léger"
        PowerManager.THERMAL_STATUS_MODERATE -> "Modéré"
        else -> "Important"
    }
    return buildList {
        add("État" to etat)
        add("Santé" to sante)
        if (n(BatteryManager.EXTRA_TEMPERATURE) > 0)
            add("Température" to "%.1f °C".format(n(BatteryManager.EXTRA_TEMPERATURE) / 10f))
        if (n(BatteryManager.EXTRA_VOLTAGE) > 0) add("Tension" to "${n(BatteryManager.EXTRA_VOLTAGE)} mV")
        i.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.takeIf { it.isNotBlank() }?.let { add("Technologie" to it) }
        add("Échauffement signalé par Android" to chauffe)
    }
}

@Composable
private fun Tuile(nom: String, valeur: String?, modifier: Modifier = Modifier) {
    Carte(modifier) {
        Text(nom, fontSize = 12.sp)
        Text(valeur ?: "—", fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun EcranBatterie(ui: Interface, actualiser: () -> Unit, versApplications: () -> Unit) {
    val c = LocalContext.current
    var mesures by remember { mutableStateOf(lireBatterie(c)) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            actualiser()
            mesures = lireBatterie(c)
            delay(3000)
        }
    }
    val e = ui.etat
    val valeurs = mesures.toMap()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Vert).padding(20.dp)) {
            Text("Santé de la batterie", color = Color.White)
            Text(valeurs["Santé"] ?: "Non communiquée", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Tuile("Statut", valeurs["État"])
                Tuile("Température", valeurs["Température"])
            }
            // Niveau : la hauteur verte suit la charge réelle.
            val niveau = (e.batterie ?: 0) / 100f
            Box(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            ) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().fillMaxHeight(niveau).background(Menthe.copy(alpha = 0.7f)))
                Column(Modifier.align(Alignment.Center), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Niveau", fontSize = 12.sp)
                    Text(e.batterie?.let { "$it %" } ?: "—", fontSize = 34.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        listOf("Tension" to "Technologie", "Échauffement signalé par Android" to null).forEach { (gauche, droite) ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Tuile(gauche, valeurs[gauche], Modifier.weight(1f))
                if (droite != null) Tuile(droite, valeurs[droite], Modifier.weight(1f))
            }
        }
        Carte {
            Text("Mémoire vive", fontWeight = FontWeight.Bold)
            Text("Totale : ${taille(e.ramTotale)}\nUtilisée : ${taille(e.ramTotale - e.ramLibre)}\nDisponible : ${taille(e.ramLibre)}")
            Text("Android gère lui-même la mémoire : forcer la fermeture des applications ne l'accélère pas.")
        }
        Carte {
            Text("Applications gourmandes", fontWeight = FontWeight.Bold)
            Text("Android ne permet pas de mesurer la RAM ou le processeur des autres applications. Consultez leur temps d'utilisation ou l'écran Android de la batterie.")
            Button(onClick = versApplications) { Text("Voir les applications") }
            OutlinedButton(onClick = { lancer(c, Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }) { Text("Consommation selon Android") }
        }
        Carte {
            Text("Limiter la surchauffe", fontWeight = FontWeight.Bold)
            Text("• Évitez le soleil et les surfaces chaudes\n• Retirez la coque pendant la charge\n• Évitez jeux et vidéos pendant la charge\n• Baissez la luminosité\n• Coupez le partage de connexion et le GPS inutiles")
            Text("Aucune application ne peut refroidir physiquement un téléphone.")
        }
    }
}
