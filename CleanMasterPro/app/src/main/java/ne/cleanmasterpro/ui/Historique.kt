package ne.cleanmasterpro.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ne.cleanmasterpro.ModeleVue

@Composable
fun EcranHistorique(modele: ModeleVue) {
    val entrees by modele.historique.collectAsStateWithLifecycle()
    val couleur = MaterialTheme.colorScheme.primary

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Carte {
                Text("Total libéré", fontWeight = FontWeight.Bold)
                Text(taille(entrees.filter { it.nettoyage }.sumOf { it.octets }))
            }
        }
        val points = entrees.filter { it.total > 0 }.take(30).reversed()
        if (points.size >= 2) item {
            Carte {
                Text("Évolution du stockage utilisé (0 à 100 %)", fontWeight = FontWeight.Bold)
                Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                    val pas = size.width / (points.size - 1)
                    val xy = points.mapIndexed { i, p ->
                        Offset(i * pas, size.height * (1f - p.utilise.toFloat() / p.total))
                    }
                    xy.zipWithNext().forEach { (a, b) -> drawLine(couleur, a, b, strokeWidth = 3.dp.toPx()) }
                    xy.forEach { drawCircle(couleur, 4.dp.toPx(), it) }
                }
            }
        }
        if (entrees.isEmpty()) item { Text("Aucune analyse pour le moment.") }
        items(entrees, key = { it.id }) { e ->
            Carte {
                Text(if (e.nettoyage) "Nettoyage" else "Analyse", fontWeight = FontWeight.Bold)
                Text(date(e.date))
                Text(
                    if (e.nettoyage) "${taille(e.octets)} libérés · ${e.fichiers} élément(s)"
                    else "${taille(e.octets)} récupérables · ${e.fichiers} fichiers examinés"
                )
                if (e.details.isNotBlank()) Text(e.details.trim())
            }
        }
    }
}
