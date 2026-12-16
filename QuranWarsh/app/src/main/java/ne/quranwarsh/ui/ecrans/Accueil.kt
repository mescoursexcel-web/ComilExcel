package ne.quranwarsh.ui.ecrans

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import ne.quranwarsh.R
import ne.quranwarsh.data.Coran
import ne.quranwarsh.ouvrir
import ne.quranwarsh.ui.AppViewModel
import ne.quranwarsh.ui.theme.Emeraude
import ne.quranwarsh.ui.theme.Ivoire
import ne.quranwarsh.ui.theme.LocalPalette
import ne.quranwarsh.ui.theme.Or
import ne.quranwarsh.ui.theme.OrClair
import ne.quranwarsh.ui.theme.PoliceWarsh
import ne.quranwarsh.ui.theme.VertFonce

@Composable
fun EcranAccueil(vm: AppViewModel, coran: Coran, nav: NavHostController) {
    val r by vm.reglages.collectAsState()
    val stats by vm.stats.collectAsState()
    val citation by vm.versetDuJour.collectAsState()
    val pal = LocalPalette.current

    Column(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
        // En-tête
        Box(
            Modifier.fillMaxWidth()
                .background(Brush.verticalGradient(listOf(VertFonce, Emeraude)), RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
        ) {
            MotifIslamique(Modifier.matchParentSize(), Or.copy(alpha = 0.16f))
            Column(
                Modifier.fillMaxWidth().statusBarsPadding().padding(top = 18.dp, bottom = 22.dp, start = 20.dp, end = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    IconButton(onClick = { nav.navigate("recherche") }) { Icon(Icons.Filled.Search, "Rechercher", tint = Ivoire) }
                    IconButton(onClick = { nav.navigate("parametres") }) { Icon(Icons.Filled.Settings, "Paramètres", tint = Ivoire) }
                }
                Image(painterResource(R.mipmap.ic_launcher_foreground), null, Modifier.size(96.dp))
                Text("AL-QURAN WARSH", color = OrClair, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, fontSize = 20.sp)
                Text(
                    "القرآن الكريم برواية ورش", fontFamily = PoliceWarsh, color = Ivoire, fontSize = 26.sp,
                    lineHeight = 46.sp, textAlign = TextAlign.Center,
                )
                Text("Riwaya Warsh ‘an Nafi‘ · Mushaf de Médine", color = Ivoire.copy(alpha = 0.8f), fontSize = 12.sp)
            }
        }

        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            // Reprendre
            val aDejaLu = r.dernierMode.isNotEmpty()
            val sDerniere = coran.sourate(r.derniereSourate)
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (aDejaLu) "Reprendre ma lecture" else "Commencer la lecture", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(
                            if (!aDejaLu) "Al-Fātiḥah, page 1"
                            else if (r.dernierMode == "mushaf") "Mushaf · page ${r.dernierePage} (${sDerniere.nomLat})"
                            else "${sDerniere.nomLat} · verset ${r.dernierVerset}",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                    NomArabe(sDerniere.nomAr, 22f, MaterialTheme.colorScheme.onPrimaryContainer)
                    Spacer(Modifier.width(10.dp))
                    Button(onClick = {
                        if (r.dernierMode == "mushaf") nav.navigate("mushaf/${r.dernierePage}")
                        else nav.navigate("lecture/${r.derniereSourate}/${r.dernierVerset}")
                    }, shape = CircleShape) { Icon(Icons.Filled.PlayArrow, "Reprendre") }
                }
            }

            // Lecture du jour / objectif
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Lecture du jour", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("${stats.pagesAujourdhui} / ${r.objectifPages} pages", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { (stats.pagesAujourdhui.toFloat() / r.objectifPages.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = pal.or, trackColor = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Spacer(Modifier.height(10.dp))
                    val suivante = if (r.dernierMode.isEmpty()) 1 else (r.dernierePage + if (r.dernierMode == "mushaf") 1 else 0).coerceAtMost(604)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (stats.pagesAujourdhui >= r.objectifPages) "Objectif atteint, qu'Allah vous récompense."
                            else "Continuer au Mushaf à partir de la page $suivante.",
                            style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(onClick = { nav.navigate("mushaf/$suivante") }) { Text("Lire") }
                    }
                }
            }

            // Mémorisation
            val hifz by vm.hifz.collectAsState()
            if (hifz.versetsAppris > 0 || hifz.prochain != null) {
                Card(Modifier.clickable { nav.navigate("hifz") }) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Psychology, null, tint = pal.or)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Mémorisation", style = MaterialTheme.typography.titleMedium)
                            Text(
                                (if (hifz.nbDus > 0) "${hifz.nbDus} versets à réviser" else "Révisions à jour") +
                                    (hifz.prochain?.let { " · à apprendre : ${coran.sourate(it.sourate).nomLat} ${it.de}–${it.a}" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                        Text("${hifz.versetsAppris}", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Verset du jour (texte authentique tiré de la base vérifiée)
            citation?.let { v ->
                Card(colors = CardDefaults.cardColors(containerColor = pal.page)) {
                    Box {
                        MotifIslamique(Modifier.matchParentSize(), pal.or.copy(alpha = 0.10f), 56.dp)
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Verset à méditer", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { vm.nouvelleCitation() }) { Icon(Icons.Filled.Refresh, "Autre verset") }
                            }
                            TexteCoran(v.texte, 25f, Modifier.fillMaxWidth().clickable { nav.navigate("lecture/${v.sourate}/${v.numero}") })
                            Text(
                                "— ${coran.sourate(v.sourate).nomLat} (${v.sourate}:${v.numero}), page ${v.page}",
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.End,
                            )
                        }
                    }
                }
            }

            // Accès
            Text("Parcourir", style = MaterialTheme.typography.titleMedium)
            val tuiles = listOf(
                Tuile("114 sourates", Icons.Filled.FormatListNumbered) { nav.navigate("index?onglet=0") },
                Tuile("Juz et hizb", Icons.Filled.ViewModule) { nav.navigate("index?onglet=1") },
                Tuile("Mushaf", Icons.Filled.AutoStories) { nav.navigate("mushaf/${if (r.dernierMode.isEmpty()) 1 else r.dernierePage}") },
                Tuile("Lecteur audio", Icons.Filled.Headphones) { nav.navigate("audio") },
                Tuile("Recherche", Icons.Filled.Search) { nav.navigate("recherche") },
                Tuile("Favoris", Icons.Filled.Star) { nav.navigate("carnet?onglet=0") },
                Tuile("Signets", Icons.Filled.Bookmark) { nav.navigate("carnet?onglet=2") },
                Tuile("Historique", Icons.Filled.History) { nav.navigate("carnet?onglet=3") },
                Tuile("Mémorisation", Icons.Filled.Psychology) { nav.navigate("hifz") },
            )
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp), maxItemsInEachRow = 3) {
                tuiles.forEach { t -> CarteTuile(t, Modifier.weight(1f)) }
            }

            // Progression
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("Ma progression", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("${stats.pagesLues} pages consultées sur 604", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { stats.pagesLues / 604f },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Pages lues ces 7 derniers jours", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    val max = (stats.semaine.maxOrNull() ?: 0).coerceAtLeast(1)
                    Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                        stats.semaine.forEachIndexed { i, n ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("$n", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Box(
                                    Modifier.fillMaxWidth().height((4 + 40f * n / max).dp)
                                        .background(if (i == 6) pal.or else MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(3.dp))
                                )
                            }
                        }
                    }
                }
            }

            // Modules des prochaines versions
            Text("Prochaines versions", style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Bientot("Tajwid", Icons.Filled.School, Modifier.weight(1f))
                Bientot("Traduction", Icons.Filled.Translate, Modifier.weight(1f))
            }
            Spacer(Modifier.navigationBarsPadding().height(8.dp))
        }
    }
    BarreAudio(vm, coran, compacte = true)
    }
}

private class Tuile(val titre: String, val icone: ImageVector, val action: () -> Unit)

@Composable
private fun CarteTuile(t: Tuile, modifier: Modifier) {
    Card(modifier.clickable(onClick = t.action)) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                Icon(t.icone, null, tint = MaterialTheme.colorScheme.primary)
            }
            Spacer(Modifier.height(6.dp))
            Text(t.titre, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, maxLines = 2)
        }
    }
}

@Composable
private fun Bientot(titre: String, icone: ImageVector, modifier: Modifier) {
    Column(
        modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(12.dp)).padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icone, null, tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
        Text(titre, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center, maxLines = 1)
        Text("bientôt", fontSize = 9.sp, color = Color.Gray)
    }
}
