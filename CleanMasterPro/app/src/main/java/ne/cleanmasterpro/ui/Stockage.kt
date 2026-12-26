package ne.cleanmasterpro.ui

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ne.cleanmasterpro.Interface
import ne.cleanmasterpro.ModeleVue
import ne.cleanmasterpro.core.Famille

@Composable
fun Stockage(ui: Interface, modele: ModeleVue, versNettoyage: () -> Unit) {
    val c = LocalContext.current
    var famille by rememberSaveable { mutableStateOf<Famille?>(null) }
    var parDate by remember { mutableStateOf(false) }
    val r = ui.resultat
    BackHandler(famille != null) { famille = null }

    val choisie = famille
    if (r != null && choisie != null && !ui.enCours) {
        val fichiers = remember(r, choisie, parDate) {
            val tous = r.familles.getValue(choisie)
            if (parDate) tous.sortedByDescending { it.modifie } else tous
        }
        Column(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { famille = null }) { Text("← Retour") }
                        FilterChip(!parDate, { parDate = false }, { Text("Par taille") })
                        FilterChip(parDate, { parDate = true }, { Text("Par date") })
                    }
                    Text(choisie.titre, fontWeight = FontWeight.Bold)
                }
                items(fichiers, key = { it.chemin }) { e ->
                    LigneFichier(e, e.chemin in ui.selection) { modele.cocher(listOf(e.chemin), it) }
                }
            }
            BarreSuppression(ui, modele, remember(fichiers) { fichiers.map { it.chemin }.toSet() })
        }
        return
    }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (r == null) item {
            Carte {
                Text("Lancez une analyse pour voir la répartition du stockage.")
                Button(
                    onClick = { if (ui.acces) { modele.analyser(false) }; versNettoyage() },
                    enabled = !ui.enCours
                ) { Text("Analyser") }
            }
        } else {
            val fichiers = r.familles.values.sumOf { l -> l.sumOf { it.taille } }
            items(Famille.entries.toList()) { f ->
                val liste = r.familles.getValue(f)
                val somme = liste.sumOf { it.taille }
                Carte(Modifier.clickable { famille = f }) {
                    Text(f.titre, fontWeight = FontWeight.Bold)
                    Text("${liste.size} fichier(s) · ${taille(somme)}")
                    LinearProgressIndicator(
                        progress = { if (ui.etat.utilise > 0) somme.toFloat() / ui.etat.utilise else 0f },
                        modifier = Modifier.fillMaxWidth().height(6.dp)
                    )
                }
            }
            item {
                Carte {
                    Text("Applications, système et zones privées", fontWeight = FontWeight.Bold)
                    Text("${taille((ui.etat.utilise - fichiers).coerceAtLeast(0))} (espace utilisé moins les fichiers ci-dessus)")
                    OutlinedButton(onClick = {
                        lancer(c, Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS))
                    }) { Text("Gérer les applications") }
                }
            }
        }
    }
}
