package ne.quranwarsh.ui.ecrans

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.delay
import ne.quranwarsh.data.Coran
import ne.quranwarsh.data.Verset
import ne.quranwarsh.ouvrir
import ne.quranwarsh.ui.AppViewModel
import ne.quranwarsh.ui.ResultatRecherche
import ne.quranwarsh.ui.theme.LocalPalette

@Composable
fun EcranRecherche(vm: AppViewModel, coran: Coran, nav: NavHostController) {
    var requete by rememberSaveable { mutableStateOf("") }
    var resultat by remember { mutableStateOf(ResultatRecherche()) }
    var selection by remember { mutableStateOf<Verset?>(null) }
    val r by vm.reglages.collectAsState()
    val focus = remember { FocusRequester() }
    val pal = LocalPalette.current

    LaunchedEffect(Unit) { if (requete.isEmpty()) focus.requestFocus() }
    LaunchedEffect(requete) {
        delay(250)
        resultat = vm.rechercher(requete)
    }

    Scaffold(topBar = { BarreHaut("Recherche", "Hors connexion · texte Warsh", onRetour = { nav.popBackStack() }) }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            OutlinedTextField(
                requete, { requete = it },
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).focusRequester(focus),
                placeholder = { Text("Mot arabe, sourate, 2:255, page 50, juz 3…") },
                leadingIcon = { Icon(Icons.Filled.Search, null) },
                trailingIcon = { if (requete.isNotEmpty()) IconButton(onClick = { requete = "" }) { Icon(Icons.Filled.Close, "Effacer") } },
                singleLine = true,
            )
            if (requete.isBlank()) {
                Aide()
                return@Column
            }
            LazyColumn(Modifier.fillMaxSize()) {
                resultat.reference?.let { v ->
                    item { CarteAller("Verset ${v.reference} — ${coran.sourate(v.sourate).nomLat}") { nav.navigate("lecture/${v.sourate}/${v.numero}") } }
                }
                resultat.page?.let { p ->
                    item { CarteAller("Page $p du Mushaf") { nav.navigate("mushaf/$p") } }
                }
                resultat.juz?.let { j ->
                    val v = coran.debutsJuz[j - 1]
                    item { CarteAller("Juz $j — début : ${coran.sourate(v.sourate).nomLat} ${v.reference}") { nav.ouvrir(coran, v.sourate, v.numero, r.modeDefaut) } }
                }
                if (resultat.sourates.isNotEmpty()) {
                    item { Titre("Sourates") }
                    items(resultat.sourates, key = { "s${it.numero}" }) { s ->
                        Row(
                            Modifier.fillMaxWidth().clickable { nav.ouvrir(coran, s.numero, 1, r.modeDefaut) }.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            NumeroEtoile(s.numero, 34.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(s.nomLat, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                            NomArabe(s.nomAr, 22f, MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                if (resultat.versets.isNotEmpty()) {
                    item {
                        Titre(if (resultat.total > resultat.versets.size) "Versets : ${resultat.total} (500 premiers affichés)" else "Versets : ${resultat.total}")
                    }
                    items(resultat.versets, key = { "v${it.id}" }) { v ->
                        Column(Modifier.fillMaxWidth().clickable { selection = v }.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(
                                "${coran.sourate(v.sourate).nomLat} ${v.reference} · page ${v.page} · juz ${v.juz}",
                                style = MaterialTheme.typography.labelMedium, color = pal.or,
                            )
                            TexteCoran(v.texte, 21f, Modifier.fillMaxWidth())
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                if (resultat.requete == requete && resultat.total == 0) {
                    item {
                        Text("Aucun résultat.", Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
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
}

@Composable
private fun Titre(t: String) {
    Text(t, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp))
}

@Composable
private fun CarteAller(texte: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp).clickable(onClick = onClick)) {
        Text(texte, Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun Aide() {
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Exemples", style = MaterialTheme.typography.titleSmall)
        listOf(
            "الرحمن — un mot ou une expression en arabe (sans voyelles)",
            "Baqarah, Yasin — nom d'une sourate",
            "36 — numéro de sourate",
            "2:255 — sourate et verset",
            "page 293 — page du Mushaf",
            "juz 30 — début d'un juz",
        ).forEach { AssistChip(onClick = {}, label = { Text(it) }) }
        Text(
            "La recherche ignore les voyelles, les signes de lecture et les variantes de l'alif : « العالمين » retrouve « العلمين ».",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
