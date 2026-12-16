package ne.quranwarsh.ui.ecrans

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import ne.quranwarsh.audio.LecteurAudio
import ne.quranwarsh.audio.Recitateurs
import ne.quranwarsh.audio.StockageAudio
import ne.quranwarsh.audio.Telechargements
import ne.quranwarsh.data.Coran
import ne.quranwarsh.ui.AppViewModel
import ne.quranwarsh.ui.theme.LocalPalette

@Composable
fun EcranAudio(vm: AppViewModel, coran: Coran, nav: NavHostController) {
    val context = LocalContext.current
    val r by vm.reglages.collectAsState()
    val dl by Telechargements.etat.collectAsState()
    val lecteur by LecteurAudio.etat.collectAsState()
    val pal = LocalPalette.current
    val rec = Recitateurs.parId(r.recitateur)
    var rafraichir by remember { mutableIntStateOf(0) }
    val telecharges = remember(rec.id, dl.version, rafraichir) { (1..114).filter { StockageAudio.estTelecharge(context, rec, it) }.toSet() }
    val tailleRec = remember(rec.id, dl.version, rafraichir) { StockageAudio.taille(context, rec) }
    val tailleTotale = remember(dl.version, rafraichir) { StockageAudio.taille(context) }
    var confirmer by remember { mutableStateOf("") }

    Scaffold(
        topBar = { BarreHaut("Lecteur audio Warsh", "Récitations en riwaya Warsh ‘an Nafi‘", onRetour = { nav.popBackStack() }) },
        bottomBar = { BarreAudio(vm, coran) },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize()) {
            item {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Card {
                        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                            Text("Récitateur", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                            Recitateurs.tous.forEach { x ->
                                Row(
                                    Modifier.fillMaxWidth().clickable { vm.choisirRecitateur(x.id) }.padding(horizontal = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(x.id == rec.id, { vm.choisirRecitateur(x.id) })
                                    Text(x.nom, Modifier.weight(1f))
                                    NomArabe(x.nomAr, 17f, pal.doux)
                                    Spacer(Modifier.width(8.dp))
                                }
                            }
                        }
                    }
                    Card {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Écoute", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Text("Vitesse", style = MaterialTheme.typography.labelLarge)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                VITESSES.forEach { v ->
                                    FilterChip(r.vitesse == v, { vm.choisirVitesse(v) }, label = { Text("×" + v.toString().removeSuffix(".0")) })
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Lecture continue")
                                    Text("Enchaîner sur la sourate suivante", style = MaterialTheme.typography.bodySmall, color = pal.doux)
                                }
                                Switch(r.lectureContinue, { vm.choisirContinu(it) })
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text("Suivre la récitation")
                                    Text("Le texte défile et les pages tournent avec l'audio", style = MaterialTheme.typography.bodySmall, color = pal.doux)
                                }
                                Switch(r.suivreAudio, { b -> vm.modifierReglages { it.copy(suivreAudio = b) } })
                            }
                        }
                    }
                    Card {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Écoute hors connexion", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                            Text("${telecharges.size} / 114 sourates téléchargées pour ${rec.nom} (${Formatter.formatShortFileSize(context, tailleRec)}). " +
                                "Tous récitateurs : ${Formatter.formatShortFileSize(context, tailleTotale)}.", style = MaterialTheme.typography.bodySmall)
                            dl.enCours?.let { (rid, s) ->
                                Text("Téléchargement : ${coran.sourate(s).nomLat} (${Recitateurs.parId(rid).nom})" +
                                    if (dl.file.isNotEmpty()) " · ${dl.file.size} en attente" else "", style = MaterialTheme.typography.bodySmall)
                                if (dl.total > 0) LinearProgressIndicator(progress = { dl.octets.toFloat() / dl.total }, modifier = Modifier.fillMaxWidth())
                                else LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                            dl.erreur?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (dl.enCours != null) OutlinedButton(onClick = { Telechargements.toutAnnuler() }) { Text("Annuler") }
                                else if (telecharges.size < 114) OutlinedButton(onClick = { confirmer = "tout" }) { Text("Tout télécharger") }
                                if (telecharges.isNotEmpty()) TextButton(onClick = { confirmer = "supprimer" }) { Text("Supprimer les fichiers") }
                            }
                        }
                    }
                    Text("Sourates", style = MaterialTheme.typography.titleMedium)
                }
            }
            items(coran.sourates, key = { it.numero }) { s ->
                val enCours = dl.enCours == (rec.id to s.numero)
                val enAttente = (rec.id to s.numero) in dl.file
                val joue = lecteur.actif && lecteur.sourate == s.numero && lecteur.recitateur == rec.id
                Row(
                    Modifier.fillMaxWidth().clickable { vm.ecouter(s.numero) }.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NumeroEtoile(s.numero, 34.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(s.nomLat, style = MaterialTheme.typography.titleSmall, color = if (joue) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Text("${s.nbVersets} versets" + if (s.numero in telecharges) " · hors connexion" else "",
                            style = MaterialTheme.typography.bodySmall, color = pal.doux)
                    }
                    NomArabe(s.nomAr, 19f, MaterialTheme.colorScheme.primary)
                    IconButton(onClick = { vm.ecouter(s.numero) }) { Icon(Icons.Filled.PlayArrow, "Écouter ${s.nomLat}") }
                    when {
                        enCours -> {
                            CircularProgressIndicator(
                                progress = { if (dl.total > 0) dl.octets.toFloat() / dl.total else 0f },
                                modifier = Modifier.padding(12.dp).size(24.dp),
                            )
                        }
                        enAttente -> Icon(Icons.Filled.CloudDownload, "En attente", Modifier.padding(12.dp), tint = pal.doux)
                        s.numero in telecharges -> IconButton(onClick = {
                            StockageAudio.supprimer(context, rec, s.numero); rafraichir++
                        }) { Icon(Icons.Filled.CheckCircle, "Téléchargée — toucher pour supprimer", tint = MaterialTheme.colorScheme.primary) }
                        else -> IconButton(onClick = { Telechargements.ajouter(context, rec, listOf(s.numero)) }) {
                            Icon(Icons.Filled.CloudDownload, "Télécharger")
                        }
                    }
                }
                HorizontalDivider(Modifier.padding(start = 62.dp), color = MaterialTheme.colorScheme.outlineVariant)
            }
            item {
                Text(
                    "Source audio : mp3quran.net (riwaya Warsh ‘an Nafi‘). Le suivi verset par verset n'est activé que si le minutage publié " +
                        "compte exactement les versets Warsh de la sourate ; sinon la sourate est lue en entier, sans surlignage.",
                    style = MaterialTheme.typography.bodySmall, color = pal.doux, modifier = Modifier.padding(16.dp),
                )
            }
        }
    }

    when (confirmer) {
        "tout" -> AlertDialog(
            onDismissRequest = { confirmer = "" },
            title = { Text("Télécharger tout le Coran ?") },
            text = { Text("${114 - telecharges.size} sourates de ${rec.nom}. Comptez plusieurs centaines de Mo : utilisez de préférence le Wi-Fi. L'application doit rester ouverte (ou en lecture) pendant le téléchargement.") },
            confirmButton = { TextButton(onClick = { Telechargements.ajouter(context, rec, (1..114).toList()); confirmer = "" }) { Text("Télécharger") } },
            dismissButton = { TextButton(onClick = { confirmer = "" }) { Text("Annuler") } },
        )
        "supprimer" -> AlertDialog(
            onDismissRequest = { confirmer = "" },
            title = { Text("Supprimer les fichiers audio ?") },
            text = { Text("Les ${telecharges.size} sourates téléchargées de ${rec.nom} seront effacées du téléphone. Elles resteront écoutables en ligne.") },
            confirmButton = { TextButton(onClick = { StockageAudio.supprimer(context, rec); rafraichir++; confirmer = "" }) { Text("Supprimer") } },
            dismissButton = { TextButton(onClick = { confirmer = "" }) { Text("Annuler") } },
        )
    }
}
