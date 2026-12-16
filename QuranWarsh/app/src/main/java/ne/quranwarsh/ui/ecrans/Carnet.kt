package ne.quranwarsh.ui.ecrans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import ne.quranwarsh.data.Coran
import ne.quranwarsh.data.Verset
import ne.quranwarsh.data.debut
import ne.quranwarsh.ui.AppViewModel
import ne.quranwarsh.ui.theme.LocalPalette
import java.text.DateFormat
import java.util.Date

@Composable
fun EcranCarnet(vm: AppViewModel, coran: Coran, nav: NavHostController, ongletInitial: Int) {
    var onglet by rememberSaveable { mutableIntStateOf(ongletInitial) }
    var selection by remember { mutableStateOf<Verset?>(null) }
    var confirmerEffacement by remember { mutableStateOf(false) }
    val favoris by vm.favoris.collectAsState()
    val notes by vm.notes.collectAsState()
    val signets by vm.signets.collectAsState()
    val historique by vm.historique.collectAsState()
    val pal = LocalPalette.current
    val format = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }

    Scaffold(topBar = {
        Column {
            BarreHaut("Mon carnet", "Favoris, notes, signets et historique", onRetour = { nav.popBackStack() }) {
                if (onglet == 3 && historique.isNotEmpty()) IconButton(onClick = { confirmerEffacement = true }) {
                    Icon(Icons.Filled.DeleteSweep, "Effacer l'historique")
                }
            }
            ScrollableTabRow(selectedTabIndex = onglet, edgePadding = 8.dp) {
                listOf("Favoris (${favoris.distinctBy { it.sourate * 1000 + it.verset }.size})", "Notes (${notes.size})", "Signets (${signets.size})", "Historique")
                    .forEachIndexed { i, t -> Tab(onglet == i, { onglet = i }, text = { Text(t) }) }
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            when (onglet) {
                0 -> {
                    val collections = favoris.map { it.collection }.distinct()
                    var filtre by rememberSaveable { mutableStateOf<String?>(null) }
                    if (collections.size > 1) Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterChip(filtre == null, { filtre = null }, label = { Text("Toutes") })
                        collections.forEach { c -> FilterChip(filtre == c, { filtre = c }, label = { Text(c) }) }
                    }
                    val liste = favoris.filter { filtre == null || it.collection == filtre }.distinctBy { it.sourate * 1000 + it.verset }
                    if (liste.isEmpty()) Vide("Aucun favori. Touchez un verset puis « Ajouter aux favoris ».")
                    LazyColumn {
                        items(liste, key = { "${it.sourate}:${it.verset}" }) { f ->
                            val v = coran.verset(f.sourate, f.verset) ?: return@items
                            val cols = favoris.filter { it.sourate == f.sourate && it.verset == f.verset }.joinToString(" · ") { it.collection }
                            ElementVerset(coran, v, cols, onClick = { selection = v }, onSupprimer = { vm.retirerFavori(f.sourate, f.verset, filtre) })
                        }
                    }
                }
                1 -> {
                    if (notes.isEmpty()) Vide("Aucune note. Touchez un verset puis « Ajouter une note ».")
                    LazyColumn {
                        items(notes, key = { "${it.sourate}:${it.verset}" }) { n ->
                            val v = coran.verset(n.sourate, n.verset) ?: return@items
                            Column(Modifier.fillMaxWidth().clickable { selection = v }.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("${coran.sourate(v.sourate).nomLat} ${v.reference}", style = MaterialTheme.typography.labelLarge, color = pal.or, modifier = Modifier.weight(1f))
                                    Text(format.format(Date(n.date)), style = MaterialTheme.typography.labelSmall, color = pal.doux)
                                    IconButton(onClick = { vm.supprimerNote(n.sourate, n.verset) }) { Icon(Icons.Filled.Delete, "Supprimer la note") }
                                }
                                TexteCoran(v.debut(8), 19f, Modifier.fillMaxWidth())
                                Text(n.texte, style = MaterialTheme.typography.bodyMedium)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                2 -> {
                    if (signets.isEmpty()) Vide("Aucun signet. Placez-en un depuis un verset ou depuis une page du Mushaf.")
                    LazyColumn {
                        items(signets, key = { it.id }) { sg ->
                            Row(
                                Modifier.fillMaxWidth().clickable { nav.navigate("mushaf/${sg.page}") }.padding(start = 16.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(sg.nom, style = MaterialTheme.typography.titleMedium)
                                    Text("${coran.sourate(sg.sourate).nomLat} ${sg.sourate}:${sg.verset} · page ${sg.page} · ${format.format(Date(sg.date))}",
                                        style = MaterialTheme.typography.bodySmall, color = pal.doux)
                                }
                                TextButton(onClick = { nav.navigate("lecture/${sg.sourate}/${sg.verset}") }) { Text("Lecture") }
                                IconButton(onClick = { vm.supprimerSignet(sg.id) }) { Icon(Icons.Filled.Delete, "Supprimer le signet") }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                else -> {
                    if (historique.isEmpty()) Vide("L'historique de lecture est vide.")
                    LazyColumn {
                        items(historique, key = { it.id }) { h ->
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    if (h.mode == "mushaf") nav.navigate("mushaf/${h.page}") else nav.navigate("lecture/${h.sourate}/${h.verset}")
                                }.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        if (h.mode == "mushaf") "Mushaf · page ${h.page}" else "${coran.sourate(h.sourate).nomLat} (lecture)",
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text("${coran.sourate(h.sourate).nomLat} ${h.sourate}:${h.verset} · ${format.format(Date(h.date))}",
                                        style = MaterialTheme.typography.bodySmall, color = pal.doux)
                                }
                                NomArabe(coran.sourate(h.sourate).nomAr, 19f, MaterialTheme.colorScheme.primary)
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }

    selection?.let { v ->
        ActionsVerset(
            v, coran, vm, onFermer = { selection = null },
            onVoirLecture = { nav.navigate("lecture/${it.sourate}/${it.numero}") },
            onVoirMushaf = { nav.navigate("mushaf/${it.page}") },
        )
    }
    if (confirmerEffacement) AlertDialog(
        onDismissRequest = { confirmerEffacement = false },
        title = { Text("Effacer l'historique ?") },
        text = { Text("Les favoris, notes et signets sont conservés.") },
        confirmButton = { TextButton(onClick = { vm.effacerHistorique(); confirmerEffacement = false }) { Text("Effacer") } },
        dismissButton = { TextButton(onClick = { confirmerEffacement = false }) { Text("Annuler") } },
    )
}

@Composable
private fun ElementVerset(coran: Coran, v: Verset, etiquette: String, onClick: () -> Unit, onSupprimer: () -> Unit) {
    val pal = LocalPalette.current
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${coran.sourate(v.sourate).nomLat} ${v.reference} · $etiquette", style = MaterialTheme.typography.labelLarge, color = pal.or, modifier = Modifier.weight(1f))
            IconButton(onClick = onSupprimer) { Icon(Icons.Filled.Delete, "Retirer") }
        }
        TexteCoran(v.texte, 21f, Modifier.fillMaxWidth().padding(end = 12.dp))
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun Vide(texte: String) {
    Text(texte, Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
}
