package ne.quranwarsh.ui.ecrans

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import ne.quranwarsh.data.Coran
import ne.quranwarsh.data.IntegriteCoran
import ne.quranwarsh.ui.AppViewModel
import java.time.LocalDate

@Composable
fun EcranParametres(vm: AppViewModel, coran: Coran, nav: NavHostController) {
    val r by vm.reglages.collectAsState()
    val context = LocalContext.current
    val portee = rememberCoroutineScope()
    var confirmerRestauration by remember { mutableStateOf<android.net.Uri?>(null) }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) portee.launch { Toast.makeText(context, vm.exporter(uri), Toast.LENGTH_LONG).show() }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) confirmerRestauration = uri
    }
    val exemple = remember { coran.verset(1, 1)!! }

    Scaffold(topBar = { BarreHaut("Paramètres", onRetour = { nav.popBackStack() }) }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Section("Apparence") {
                Text("Thème", style = MaterialTheme.typography.labelLarge)
                Choix(listOf("systeme" to "Système", "clair" to "Clair", "sombre" to "Sombre"), r.theme) { t -> vm.modifierReglages { it.copy(theme = t) } }
                Spacer(Modifier.size(6.dp))
                Text("Mode d'ouverture des sourates", style = MaterialTheme.typography.labelLarge)
                Choix(listOf("lecture" to "Lecture continue", "mushaf" to "Pages du Mushaf"), r.modeDefaut) { m -> vm.modifierReglages { it.copy(modeDefaut = m) } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Garder l'écran allumé pendant la lecture", Modifier.weight(1f))
                    Switch(r.ecranAllume, { b -> vm.modifierReglages { it.copy(ecranAllume = b) } })
                }
            }

            Section("Taille du texte") {
                Text("Mode lecture : ${r.tailleLecture.toInt()}", style = MaterialTheme.typography.labelLarge)
                Slider(r.tailleLecture, { t -> vm.modifierReglages { it.copy(tailleLecture = t) } }, valueRange = 16f..48f, steps = 15)
                Text("Mode Mushaf : ${r.tailleMushaf.toInt()}", style = MaterialTheme.typography.labelLarge)
                Slider(r.tailleMushaf, { t -> vm.modifierReglages { it.copy(tailleMushaf = t) } }, valueRange = 14f..40f, steps = 25)
                Text("Aperçu", style = MaterialTheme.typography.labelMedium)
                TexteCoran(exemple.texte, r.tailleLecture, Modifier.fillMaxWidth())
            }

            Section("Police coranique") {
                Text("KFGQPC WARSH Uthmanic Script, version 10 — police officielle du Complexe du Roi Fahd pour la riwaya Warsh. " +
                    "Elle est conçue pour les signes propres à l'édition Warsh du Mushaf de Médine. " +
                    "Une police arabe ordinaire ne les restitue pas : elle n'est donc pas proposée.",
                    style = MaterialTheme.typography.bodySmall)
            }

            Section("Objectif de lecture") {
                Text("Pages par jour : ${r.objectifPages}", style = MaterialTheme.typography.labelLarge)
                Slider(r.objectifPages.toFloat(), { t -> vm.modifierReglages { it.copy(objectifPages = t.toInt()) } }, valueRange = 1f..20f, steps = 18)
            }

            Section("Sauvegarde de mes données") {
                Text("Favoris, collections, notes, signets, historique, pages lues et réglages, dans un fichier que vous gardez où vous voulez (téléphone, carte SD, Drive…).",
                    style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = { exporter.launch("quran-warsh-sauvegarde-${LocalDate.now()}.json") }) {
                        Icon(Icons.Filled.Upload, null); Spacer(Modifier.width(6.dp)); Text("Sauvegarder")
                    }
                    OutlinedButton(onClick = { importer.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) {
                        Icon(Icons.Filled.Download, null); Spacer(Modifier.width(6.dp)); Text("Restaurer")
                    }
                }
            }

            Section("Authenticité du texte") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (coran.integre) Icons.Filled.VerifiedUser else Icons.Filled.ErrorOutline, null,
                        tint = if (coran.integre) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (coran.integre) "Texte intact : ${coran.sourates.size} sourates, ${coran.versets.size} versets, ${IntegriteCoran.NB_PAGES} pages."
                        else "Le texte ne correspond pas à l'empreinte de référence.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Text("Empreinte SHA-256 : ${coran.empreinteCalculee}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Le texte est vérifié à chaque ouverture : si un seul caractère était modifié, l'application refuserait de l'afficher.",
                    style = MaterialTheme.typography.bodySmall)
            }

            Section("Sources") {
                Text(
                    "Texte : ${coran.source}. Riwaya Warsh ‘an Nafi‘, Rasm uthmani, compte médinois (6214 versets), pagination du Mushaf de Médine (604 pages).\n\n" +
                        "Police : KFGQPC WARSH Uthmanic Script v10 © King Fahd Glorious Quran Printing Complex — distribution gratuite autorisée, sans modification ni vente.\n\n" +
                        "Aucun verset n'a été saisi, généré ou corrigé à la main : le texte est celui publié par le Complexe du Roi Fahd.\n\n" +
                        "Audio : récitations en riwaya Warsh ‘an Nafi‘ diffusées par mp3quran.net (sourates complètes et minutage par verset). " +
                        "Le minutage n'est utilisé que s'il compte exactement les versets Warsh de la sourate.",
                    style = MaterialTheme.typography.bodySmall,
                )
                Text("AL-QURAN WARSH · version 4.1", style = MaterialTheme.typography.labelSmall, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }

    confirmerRestauration?.let { uri ->
        AlertDialog(
            onDismissRequest = { confirmerRestauration = null },
            title = { Text("Restaurer cette sauvegarde ?") },
            text = { Text("Vos favoris, notes, signets et historique actuels seront remplacés par ceux du fichier.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmerRestauration = null
                    portee.launch { Toast.makeText(context, vm.importer(uri), Toast.LENGTH_LONG).show() }
                }) { Text("Restaurer") }
            },
            dismissButton = { TextButton(onClick = { confirmerRestauration = null }) { Text("Annuler") } },
        )
    }
}

@Composable
private fun Section(titre: String, contenu: @Composable () -> Unit) {
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(titre, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            contenu()
        }
    }
}

@Composable
private fun Choix(options: List<Pair<String, String>>, actuel: String, onChoix: (String) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, (cle, libelle) ->
            SegmentedButton(
                selected = actuel == cle, onClick = { onChoix(cle) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(libelle, maxLines = 1) }
        }
    }
}
