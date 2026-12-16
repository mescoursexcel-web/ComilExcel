package ne.quranwarsh.ui.ecrans

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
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
import ne.quranwarsh.data.Normalisation
import ne.quranwarsh.data.debut
import ne.quranwarsh.ouvrir
import ne.quranwarsh.ui.AppViewModel

@Composable
fun EcranIndex(vm: AppViewModel, coran: Coran, nav: NavHostController, ongletInitial: Int) {
    var onglet by rememberSaveable { mutableIntStateOf(ongletInitial) }
    val r by vm.reglages.collectAsState()
    Scaffold(topBar = {
        Column {
            BarreHaut("Index du Coran", "Riwaya Warsh ‘an Nafi‘", onRetour = { nav.popBackStack() })
            TabRow(selectedTabIndex = onglet) {
                Tab(onglet == 0, { onglet = 0 }, text = { Text("Sourates") })
                Tab(onglet == 1, { onglet = 1 }, text = { Text("Juz") })
                Tab(onglet == 2, { onglet = 2 }, text = { Text("Repères ۞") })
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            when (onglet) {
                0 -> ListeSourates(coran) { s -> nav.ouvrir(coran, s, 1, r.modeDefaut) }
                1 -> ListeJuz(coran) { v -> nav.ouvrir(coran, v.sourate, v.numero, r.modeDefaut) }
                else -> ListeReperes(coran) { v -> nav.ouvrir(coran, v.sourate, v.numero, r.modeDefaut) }
            }
        }
    }
}

@Composable
private fun ListeSourates(coran: Coran, onOuvrir: (Int) -> Unit) {
    var filtre by remember { mutableStateOf("") }
    val liste = remember(filtre) {
        val f = filtre.trim()
        if (f.isEmpty()) coran.sourates
        else if (Normalisation.contientArabe(f)) coran.sourates.filter { Normalisation.arabe(it.nomAr).contains(Normalisation.arabe(f)) }
        else coran.sourates.filter {
            it.numero.toString() == f || Normalisation.latin(it.nomLat).replace(" ", "").contains(Normalisation.latin(f).replace(" ", ""))
        }
    }
    OutlinedTextField(
        filtre, { filtre = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        placeholder = { Text("Nom ou numéro de sourate") }, leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true,
    )
    LazyColumn(Modifier.fillMaxSize()) {
        items(liste, key = { it.numero }) { s ->
            Row(
                Modifier.fillMaxWidth().clickable { onOuvrir(s.numero) }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumeroEtoile(s.numero)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(s.nomLat, style = MaterialTheme.typography.titleMedium)
                    Text("${s.nbVersets} versets · page ${s.pageDebut} · juz ${s.juzDebut}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                NomArabe(s.nomAr, 24f, MaterialTheme.colorScheme.primary)
            }
            HorizontalDivider(Modifier.padding(start = 70.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun ListeJuz(coran: Coran, onOuvrir: (ne.quranwarsh.data.Verset) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        items(coran.debutsJuz, key = { it.juz }) { v ->
            Row(
                Modifier.fillMaxWidth().clickable { onOuvrir(v) }.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumeroEtoile(v.juz)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Juz ${v.juz}", style = MaterialTheme.typography.titleMedium)
                    Text("${coran.sourate(v.sourate).nomLat} ${v.reference} · page ${v.page}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TexteCoran(v.debut(3), 19f, Modifier.weight(1.2f))
            }
            HorizontalDivider(Modifier.padding(start = 70.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun ListeReperes(coran: Coran, onOuvrir: (ne.quranwarsh.data.Verset) -> Unit) {
    val groupes = remember { coran.reperes.groupBy { it.juz } }
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text(
                "Le signe ۞ marque, dans le texte officiel, les divisions du hizb. Cette liste reprend tous les signes présents dans le Mushaf.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
        }
        groupes.forEach { (juz, liste) ->
            item(key = "j$juz") {
                Text("Juz $juz", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp))
            }
            items(liste, key = { it.id }) { v ->
                Row(
                    Modifier.fillMaxWidth().clickable { onOuvrir(v) }.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("${coran.sourate(v.sourate).nomLat} ${v.reference}", style = MaterialTheme.typography.bodyMedium)
                        Text("page ${v.page}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    TexteCoran(v.debut(4), 19f, Modifier.weight(1.3f))
                }
            }
        }
    }
}
