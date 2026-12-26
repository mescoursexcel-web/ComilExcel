package ne.cleanmasterpro.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ne.cleanmasterpro.Interface
import ne.cleanmasterpro.ModeleVue

@Composable
fun Accueil(ui: Interface, modele: ModeleVue, ouvrir: (Outil) -> Unit, versNettoyage: () -> Unit) {
    val e = ui.etat
    val demander = demandeurAcces(modele::actualiser)
    val part by animateFloatAsState(
        if (e.total > 0) e.utilise.toFloat() / e.total else 0f, tween(900), label = "stockage"
    )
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
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp))
                .background(Brush.linearGradient(listOf(Bleu, Violet))).padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("CLEAN MASTER PRO", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("Votre téléphone, propre et optimisé.", color = Color.White.copy(alpha = 0.85f))
            Box(Modifier.padding(16.dp).size(180.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val trait = Stroke(16.dp.toPx(), cap = StrokeCap.Round)
                    val marge = trait.width / 2
                    val zone = Size(size.width - trait.width, size.height - trait.width)
                    drawArc(Color.White.copy(alpha = 0.25f), 0f, 360f, false, Offset(marge, marge), zone, style = trait)
                    drawArc(Color.White, -90f, 360f * part, false, Offset(marge, marge), zone, style = trait)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${(part * 100).toInt()} %", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                    Text("utilisé", color = Color.White)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf("Total" to e.total, "Utilisé" to e.utilise, "Disponible" to e.libre).forEach { (nom, v) ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(taille(v), color = Color.White, fontWeight = FontWeight.Bold)
                        Text(nom, color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    }
                }
            }
        }

        Button(
            onClick = { lancerAnalyse(true) },
            modifier = Modifier.fillMaxWidth().height(60.dp),
            enabled = !ui.enCours,
            colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
        ) { Text("ANALYSER ET NETTOYER", fontWeight = FontWeight.Bold) }
        OutlinedButton(
            onClick = { lancerAnalyse(false) },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            enabled = !ui.enCours
        ) { Text("NETTOYAGE INTELLIGENT (rapide)") }

        Carte {
            Text("Outils", fontWeight = FontWeight.Bold)
            Outil.entries.forEach { o ->
                OutlinedButton(onClick = { ouvrir(o) }, modifier = Modifier.fillMaxWidth()) { Text(o.titre) }
            }
        }

        if (!ui.acces) Carte {
            Text("Autorisation nécessaire", fontWeight = FontWeight.Bold)
            Text("Pour trouver les fichiers inutiles, Android demande l'« accès à tous les fichiers ». Tout reste sur le téléphone : l'application n'a pas accès à Internet.")
            Button(onClick = demander) { Text("Autoriser") }
        }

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
