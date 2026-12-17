package ne.quranwarsh.ui.ecrans

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import ne.quranwarsh.audio.Repetition
import ne.quranwarsh.data.Coran
import ne.quranwarsh.data.ExempleTajwid
import ne.quranwarsh.data.Lecon
import ne.quranwarsh.data.Tajwid
import ne.quranwarsh.ui.AppViewModel
import ne.quranwarsh.ui.theme.LocalPalette
import ne.quranwarsh.ui.theme.styleCoran

// =====================================================================================
// Liste des leçons
// =====================================================================================

@Composable
fun EcranTajwid(vm: AppViewModel, coran: Coran, nav: NavHostController) {
    val ecole = vm.ecoleTajwid
    val scores by vm.scoresTajwid.collectAsState()
    val pal = LocalPalette.current
    val reussies = ecole.lecons.count { (scores[it.id] ?: 0) >= Tajwid.SEUIL_REUSSITE }

    Scaffold(topBar = { BarreHaut("École de tajwid Warsh", "$reussies / ${ecole.lecons.size} leçons réussies", onRetour = { nav.popBackStack() }) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Row(Modifier.fillMaxWidth().padding(14.dp)) {
                        Icon(Icons.Filled.Info, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(ecole.avertissement, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(ecole.statut, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(top = 4.dp))
                        }
                    }
                }
            }
            ecole.niveaux.forEach { n ->
                val lecons = ecole.lecons.filter { it.niveau == n.id }
                val ok = lecons.count { (scores[it.id] ?: 0) >= Tajwid.SEUIL_REUSSITE }
                item(key = "n${n.id}") {
                    Column(Modifier.padding(top = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(n.titre, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                            Text("$ok / ${lecons.size}", style = MaterialTheme.typography.labelLarge, color = pal.or)
                        }
                        LinearProgressIndicator(progress = { ok.toFloat() / lecons.size.coerceAtLeast(1) }, modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = pal.or, trackColor = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                items(lecons, key = { it.id }) { l ->
                    val score = scores[l.id]
                    Card(Modifier.fillMaxWidth().clickable { nav.navigate("tajwid/${l.id}") }) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(l.titre, style = MaterialTheme.typography.titleMedium)
                                NomArabe(l.titreAr, 18f, pal.doux)
                                Text(l.resume, style = MaterialTheme.typography.bodySmall, color = pal.doux)
                            }
                            Spacer(Modifier.width(8.dp))
                            when {
                                score == null -> Text("à faire", style = MaterialTheme.typography.labelMedium, color = pal.doux)
                                score >= Tajwid.SEUIL_REUSSITE -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Filled.CheckCircle, "Réussie", tint = pal.or)
                                    Text("$score %", style = MaterialTheme.typography.labelSmall)
                                }
                                else -> Text("$score %", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================================
// Une leçon : explication, exemples, exercices, évaluation
// =====================================================================================

@Composable
fun EcranLecon(vm: AppViewModel, coran: Coran, nav: NavHostController, id: String) {
    val l = vm.ecoleTajwid.lecon(id) ?: run { nav.popBackStack(); return }
    var onglet by rememberSaveable { mutableIntStateOf(0) }
    val ecole = vm.ecoleTajwid
    val index = ecole.lecons.indexOf(l)
    Scaffold(
        topBar = {
            Column {
                BarreHaut(l.titre, "Leçon ${index + 1} / ${ecole.lecons.size}", onRetour = { nav.popBackStack() })
                TabRow(selectedTabIndex = onglet) {
                    Tab(onglet == 0, { onglet = 0 }, text = { Text("Leçon") })
                    Tab(onglet == 1, { onglet = 1 }, text = { Text("Exemples") })
                    Tab(onglet == 2, { onglet = 2 }, text = { Text("Exercices") })
                }
            }
        },
        bottomBar = { BarreAudio(vm, coran, compacte = true) },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            when (onglet) {
                0 -> Explication(l) { onglet = 1 }
                1 -> Exemples(vm, coran, l) { onglet = 2 }
                else -> Exercices(vm, coran, l, suivante = ecole.lecons.getOrNull(index + 1)?.let { s -> { nav.navigate("tajwid/${s.id}") { popUpTo("tajwid") } } })
            }
        }
    }
}

@Composable
private fun Explication(l: Lecon, onSuite: () -> Unit) {
    val pal = LocalPalette.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(l.titreAr, style = styleCoran(26f, MaterialTheme.colorScheme.primary).copy(textAlign = TextAlign.Center, textDirection = TextDirection.Rtl),
            modifier = Modifier.fillMaxWidth())
        Text(l.resume, style = MaterialTheme.typography.bodyMedium, color = pal.doux, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        l.sections.forEachIndexed { i, s ->
            Card {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${i + 1}. ${s.titre}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text(s.texte, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Button(onClick = onSuite, modifier = Modifier.fillMaxWidth()) { Text("Voir les exemples") }
    }
}

@Composable
private fun Exemples(vm: AppViewModel, coran: Coran, l: Lecon, onSuite: () -> Unit) {
    val r by vm.reglages.collectAsState()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Text("Les mots concernés sont surlignés. Écoutez chaque exemple avec un récitateur Warsh, puis répétez-le.",
                style = MaterialTheme.typography.bodySmall, color = LocalPalette.current.doux)
        }
        items(l.exemples) { e -> CarteExemple(vm, coran, e, r.tailleLecture.coerceAtMost(30f)) }
        item { Button(onClick = onSuite, modifier = Modifier.fillMaxWidth()) { Text("Passer aux exercices") } }
    }
}

@Composable
private fun CarteExemple(vm: AppViewModel, coran: Coran, e: ExempleTajwid, taille: Float) {
    val pal = LocalPalette.current
    val v = coran.verset(e.sourate, e.verset) ?: return
    Card {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("${coran.sourate(e.sourate).nomLat} ${e.sourate}:${e.verset}", style = MaterialTheme.typography.labelLarge, color = pal.or)
            VersetSurligne(v.texte, e.mot, taille)
            Text(e.note, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    vm.ecouter(e.sourate, e.verset, Repetition(e.sourate, e.verset, e.verset, 1, pauseALaFin = true))
                }) { Icon(Icons.Filled.Headphones, null); Spacer(Modifier.width(6.dp)); Text("Écouter") }
                OutlinedButton(onClick = {
                    vm.ecouter(e.sourate, e.verset, Repetition(e.sourate, e.verset, e.verset, 3, pauseALaFin = true))
                }) { Icon(Icons.Filled.Repeat, null); Spacer(Modifier.width(6.dp)); Text("3 fois") }
            }
        }
    }
}

/** Verset entier (texte officiel), avec l'expression étudiée surlignée. */
@Composable
fun VersetSurligne(texte: String, mot: String, taille: Float) {
    val pal = LocalPalette.current
    val pos = remember(texte, mot) { Tajwid.reperer(texte, mot) }
    val fond = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
    val couleur = MaterialTheme.colorScheme.primary
    val a = buildAnnotatedString {
        texte.split(' ').forEachIndexed { i, m ->
            if (i > 0) append(' ')
            if (pos != null && i >= pos.first && i < pos.first + pos.second) withStyle(SpanStyle(background = fond, color = couleur)) { append(m) }
            else append(m)
        }
    }
    Text(a, Modifier.fillMaxWidth(), style = styleCoran(taille, pal.texteCoran).copy(textAlign = TextAlign.Right, textDirection = TextDirection.Rtl))
}

@Composable
private fun Exercices(vm: AppViewModel, coran: Coran, l: Lecon, suivante: (() -> Unit)?) {
    val pal = LocalPalette.current
    var i by rememberSaveable(l.id) { mutableIntStateOf(0) }
    var choisi by rememberSaveable(l.id, i) { mutableStateOf<Int?>(null) }
    var bonnes by rememberSaveable(l.id) { mutableIntStateOf(0) }
    var fini by rememberSaveable(l.id) { mutableStateOf(false) }
    val meilleur = vm.scoresTajwid.collectAsState().value[l.id]

    if (fini) {
        val score = bonnes * 100 / l.questions.size.coerceAtLeast(1)
        val reussi = score >= Tajwid.SEUIL_REUSSITE
        Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Évaluation", style = MaterialTheme.typography.titleLarge)
            Text("$score %", style = MaterialTheme.typography.displayMedium, color = if (reussi) pal.or else MaterialTheme.colorScheme.error)
            Text("$bonnes bonne(s) réponse(s) sur ${l.questions.size}", style = MaterialTheme.typography.bodyLarge)
            Text(
                if (reussi) "Leçon réussie, barakAllahu fik ! Faites vérifier votre récitation par votre enseignant."
                else "Il faut ${Tajwid.SEUIL_REUSSITE} % pour réussir. Relisez la leçon, écoutez les exemples, puis recommencez.",
                textAlign = TextAlign.Center,
            )
            meilleur?.let { Text("Meilleur score : $it %", style = MaterialTheme.typography.labelLarge, color = pal.doux) }
            OutlinedButton(onClick = { i = 0; bonnes = 0; choisi = null; fini = false }) { Text("Recommencer") }
            if (reussi && suivante != null) Button(onClick = suivante) { Text("Leçon suivante") }
        }
        return
    }

    val q = l.questions[i]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Question ${i + 1} / ${l.questions.size}", style = MaterialTheme.typography.labelLarge, color = pal.doux)
        LinearProgressIndicator(progress = { i.toFloat() / l.questions.size }, modifier = Modifier.fillMaxWidth().height(6.dp),
            color = pal.or, trackColor = MaterialTheme.colorScheme.outlineVariant)
        q.ref?.let { (s, v) ->
            coran.verset(s, v)?.let { verset ->
                Card {
                    Column(Modifier.padding(12.dp)) {
                        Text("${coran.sourate(s).nomLat} $s:$v", style = MaterialTheme.typography.labelMedium, color = pal.or)
                        TexteCoran(verset.texte, 22f, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        Text(q.question, style = MaterialTheme.typography.titleMedium)
        q.choix.forEachIndexed { k, c ->
            val etat = when {
                choisi == null -> 0
                k == q.bonne -> 1
                k == choisi -> 2
                else -> 0
            }
            val bord = when (etat) { 1 -> MaterialTheme.colorScheme.primary; 2 -> MaterialTheme.colorScheme.error; else -> MaterialTheme.colorScheme.outlineVariant }
            val fond = when (etat) { 1 -> MaterialTheme.colorScheme.primary.copy(alpha = 0.10f); 2 -> MaterialTheme.colorScheme.error.copy(alpha = 0.10f); else -> Color.Transparent }
            Text(
                c,
                modifier = Modifier.fillMaxWidth()
                    .border(1.5.dp, bord, RoundedCornerShape(12.dp))
                    .background(fond, RoundedCornerShape(12.dp))
                    .clickable(enabled = choisi == null) { choisi = k; if (k == q.bonne) bonnes++ }
                    .padding(14.dp),
                style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
            )
        }
        if (choisi != null) {
            Text(
                (if (choisi == q.bonne) "Bonne réponse. " else "Ce n'est pas la bonne réponse. ") + q.explication,
                style = MaterialTheme.typography.bodyMedium,
                color = if (choisi == q.bonne) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            )
            Button(onClick = {
                if (i + 1 < l.questions.size) { i++ } else {
                    fini = true
                    vm.enregistrerScore(l.id, bonnes * 100 / l.questions.size.coerceAtLeast(1))
                }
            }, modifier = Modifier.fillMaxWidth()) { Text(if (i + 1 < l.questions.size) "Question suivante" else "Voir mon résultat") }
        }
        Spacer(Modifier.size(8.dp))
        Text("Ces questions vérifient vos connaissances ; la récitation elle-même se valide avec un enseignant.",
            style = MaterialTheme.typography.labelSmall, color = pal.doux)
    }
}
