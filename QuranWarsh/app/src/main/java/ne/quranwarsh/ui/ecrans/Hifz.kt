package ne.quranwarsh.ui.ecrans

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import ne.quranwarsh.Rappels
import ne.quranwarsh.audio.LecteurAudio
import ne.quranwarsh.audio.Repetition
import ne.quranwarsh.data.Coran
import ne.quranwarsh.data.PassageHifz
import ne.quranwarsh.data.Revision
import ne.quranwarsh.data.Verset
import ne.quranwarsh.data.debut
import ne.quranwarsh.ui.AppViewModel
import ne.quranwarsh.ui.theme.LocalPalette
import ne.quranwarsh.ui.theme.styleCoran
import java.text.DateFormat
import java.util.Date

private fun libellePassage(coran: Coran, p: PassageHifz) =
    "${coran.sourate(p.sourate).nomLat} " + if (p.de == p.a) "${p.sourate}:${p.de}" else "${p.sourate}:${p.de}–${p.a}"

private fun routeSeance(p: PassageHifz, type: String) = "hifz/seance/${p.sourate}/${p.de}/${p.a}/$type"

// =====================================================================================
// Tableau de bord
// =====================================================================================

@Composable
fun EcranHifz(vm: AppViewModel, coran: Coran, nav: NavHostController) {
    var onglet by rememberSaveable { mutableIntStateOf(0) }
    var choisir by remember { mutableStateOf<PassageHifz?>(null) }
    Scaffold(
        topBar = {
            Column {
                BarreHaut("Mémorisation", "Hifz selon la riwaya Warsh", onRetour = { nav.popBackStack() })
                ScrollableTabRow(selectedTabIndex = onglet, edgePadding = 8.dp) {
                    listOf("Aujourd'hui", "Progression", "Historique", "Programme").forEachIndexed { i, t ->
                        Tab(onglet == i, { onglet = i }, text = { Text(t) })
                    }
                }
            }
        },
        bottomBar = { BarreAudio(vm, coran, compacte = true) },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (onglet) {
                0 -> OngletAujourdhui(vm, coran, nav) { choisir = it }
                1 -> OngletProgression(vm, coran) { choisir = it }
                2 -> OngletHistorique(vm, coran)
                else -> OngletProgramme(vm, coran)
            }
        }
    }
    choisir?.let { p ->
        DialogueChoixPassage(vm, coran, p, onFermer = { choisir = null }) { passage, type -> choisir = null; nav.navigate(routeSeance(passage, type)) }
    }
}

@Composable
private fun OngletAujourdhui(vm: AppViewModel, coran: Coran, nav: NavHostController, onChoisir: (PassageHifz) -> Unit) {
    val t by vm.hifz.collectAsState()
    val r by vm.reglages.collectAsState()
    val pal = LocalPalette.current
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Objectifs du jour", style = MaterialTheme.typography.titleMedium)
                    Jauge("Nouveaux versets", t.nouveauxAujourdhui, r.hifzVersetsParJour)
                    val cibleRev = minOf(r.hifzRevisionsParJour, t.nbDus + t.revisesAujourdhui).coerceAtLeast(1)
                    Jauge("Versets révisés", t.revisesAujourdhui, cibleRev)
                    Spacer(Modifier.height(4.dp))
                    Text("Cette semaine : ${t.nouveauxSemaine.sum()} / ${r.hifzVersetsParJour * 7} nouveaux versets, ${t.revisesSemaine.sum()} révisés",
                        style = MaterialTheme.typography.bodySmall, color = pal.doux)
                    Graphique(t.nouveauxSemaine, t.revisesSemaine)
                }
            }
        }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Apprendre la suite", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    val p = t.prochain
                    if (p == null) {
                        Text(if (t.programmeTermine) "Programme terminé, alhamdulillah ! Choisissez un nouveau programme ou continuez vos révisions."
                        else "Choisissez un programme dans l'onglet « Programme ».", color = MaterialTheme.colorScheme.onPrimaryContainer)
                    } else {
                        Text(libellePassage(coran, p) + " · ${p.nb} verset" + if (p.nb > 1) "s" else "", color = MaterialTheme.colorScheme.onPrimaryContainer)
                        coran.verset(p.sourate, p.de)?.let { TexteCoran(it.debut(6), 21f, Modifier.fillMaxWidth()) }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { nav.navigate(routeSeance(p, "nouveau")) }) { Text("Commencer") }
                            OutlinedButton(onClick = { onChoisir(p) }) { Text("Modifier") }
                        }
                    }
                }
            }
        }
        item {
            Text(if (t.nbDus == 0) "Révisions du jour : rien à réviser" else "Révisions du jour : ${t.nbDus} versets",
                style = MaterialTheme.typography.titleMedium)
        }
        items(t.dus, key = { "${it.sourate}-${it.de}" }) { p ->
            Card(Modifier.fillMaxWidth().clickable { nav.navigate(routeSeance(p, "revision")) }) {
                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(libellePassage(coran, p), style = MaterialTheme.typography.titleSmall)
                        coran.verset(p.sourate, p.de)?.let { TexteCoran(it.debut(4), 19f, Modifier.fillMaxWidth()) }
                    }
                    Spacer(Modifier.width(8.dp))
                    FilledTonalButton(onClick = { nav.navigate(routeSeance(p, "revision")) }) { Text("Réviser") }
                }
            }
        }
        item {
            OutlinedButton(onClick = { onChoisir(PassageHifz(1, 1, 1)) }, modifier = Modifier.fillMaxWidth()) { Text("Choisir un autre passage") }
        }
    }
}

@Composable
private fun Jauge(titre: String, n: Int, cible: Int) {
    val pal = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(titre, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text("$n / $cible", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        if (n >= cible) Icon(Icons.Filled.CheckCircle, "Atteint", Modifier.padding(start = 4.dp).size(18.dp), tint = pal.or)
    }
    LinearProgressIndicator(
        progress = { (n.toFloat() / cible.coerceAtLeast(1)).coerceIn(0f, 1f) },
        modifier = Modifier.fillMaxWidth().height(8.dp), color = pal.or, trackColor = MaterialTheme.colorScheme.outlineVariant,
    )
}

@Composable
private fun Graphique(nouveaux: List<Int>, revises: List<Int>) {
    val pal = LocalPalette.current
    val max = (nouveaux.zip(revises).maxOfOrNull { it.first + it.second } ?: 0).coerceAtLeast(1)
    Row(Modifier.fillMaxWidth().height(60.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        nouveaux.indices.forEach { i ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height((40f * revises[i] / max).dp).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp)))
                Box(Modifier.fillMaxWidth().height((2 + 40f * nouveaux[i] / max).dp).background(pal.or))
            }
        }
    }
    Row { Text("■ nouveaux  ", color = pal.or, fontSize = 11.sp); Text("■ révisés", color = MaterialTheme.colorScheme.primary, fontSize = 11.sp) }
}

@Composable
private fun OngletProgression(vm: AppViewModel, coran: Coran, onChoisir: (PassageHifz) -> Unit) {
    val t by vm.hifz.collectAsState()
    val pal = LocalPalette.current
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Card(Modifier.padding(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Tableau de bord", style = MaterialTheme.typography.titleMedium)
                    Text("${t.versetsAppris} versets appris sur 6214 · ${t.versetsSolides} bien ancrés", style = MaterialTheme.typography.bodyMedium)
                    LinearProgressIndicator(progress = { t.versetsAppris / 6214f }, modifier = Modifier.fillMaxWidth().height(8.dp),
                        color = pal.or, trackColor = MaterialTheme.colorScheme.outlineVariant)
                    Text("${t.souratesCompletes.size} sourates entièrement apprises", style = MaterialTheme.typography.bodyMedium)
                    if (t.souratesCompletes.isNotEmpty()) Text(
                        t.souratesCompletes.joinToString(", ") { coran.sourate(it).nomLat },
                        style = MaterialTheme.typography.bodySmall, color = pal.doux,
                    )
                    Text("« Bien ancré » : verset récité correctement lors de ${Revision.BOITE_SOLIDE} révisions espacées successives.",
                        style = MaterialTheme.typography.labelSmall, color = pal.doux)
                }
            }
        }
        items(coran.sourates, key = { it.numero }) { s ->
            val n = t.parSourate[s.numero] ?: 0
            Row(
                Modifier.fillMaxWidth().clickable { onChoisir(PassageHifz(s.numero, 1, s.nbVersets)) }.padding(horizontal = 16.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                NumeroEtoile(s.numero, 32.dp)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Row {
                        Text(s.nomLat, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text("$n / ${s.nbVersets}", style = MaterialTheme.typography.labelMedium,
                            color = if (n >= s.nbVersets) pal.or else pal.doux)
                    }
                    LinearProgressIndicator(progress = { n.toFloat() / s.nbVersets }, modifier = Modifier.fillMaxWidth().height(5.dp),
                        color = if (n >= s.nbVersets) pal.or else MaterialTheme.colorScheme.primary, trackColor = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun OngletHistorique(vm: AppViewModel, coran: Coran) {
    val seances by vm.seancesHifz.collectAsState()
    val pal = LocalPalette.current
    val format = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT) }
    if (seances.isEmpty()) {
        Text("Aucune séance pour l'instant.", Modifier.padding(24.dp), color = pal.doux); return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(seances, key = { it.id }) { sc ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text((if (sc.type == "nouveau") "Apprentissage · " else "Révision · ") + libellePassage(coran, PassageHifz(sc.sourate, sc.de, sc.a)),
                        style = MaterialTheme.typography.bodyMedium)
                    Text(format.format(Date(sc.date)), style = MaterialTheme.typography.labelSmall, color = pal.doux)
                }
                Text(
                    when (sc.note) { 2 -> "Bien"; 1 -> "Hésitant"; else -> "À revoir" },
                    style = MaterialTheme.typography.labelLarge,
                    color = when (sc.note) { 2 -> MaterialTheme.colorScheme.primary; 1 -> pal.or; else -> MaterialTheme.colorScheme.error },
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun OngletProgramme(vm: AppViewModel, coran: Coran) {
    val r by vm.reglages.collectAsState()
    val context = LocalContext.current
    val pal = LocalPalette.current
    var choix by remember(r.hifzChoix) { mutableStateOf(r.hifzChoix) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { accorde ->
        vm.modifierReglages { it.copy(rappelActif = true) }
        Rappels.planifier(context, true, r.rappelMinutes)
        if (!accorde) Toast.makeText(context, "Autorisez les notifications dans les réglages d'Android pour recevoir le rappel.", Toast.LENGTH_LONG).show()
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ordre d'apprentissage", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    listOf(
                        "amma" to "Al-Fâtiha, puis Juz ‘Amma à rebours (An-Nâs → An-Naba') et la suite",
                        "fin" to "De la dernière sourate à la première (114 → 1)",
                        "debut" to "Dans l'ordre du Mushaf (1 → 114)",
                        "choix" to "Mes sourates (liste personnalisée)",
                    ).forEach { (cle, libelle) ->
                        Row(Modifier.fillMaxWidth().clickable { vm.reglerHifz { it.copy(hifzProgramme = cle) } }, verticalAlignment = Alignment.CenterVertically) {
                            androidx.compose.material3.RadioButton(r.hifzProgramme == cle, { vm.reglerHifz { it.copy(hifzProgramme = cle) } })
                            Text(libelle, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    if (r.hifzProgramme == "choix") {
                        OutlinedTextField(choix, { choix = it.filter { c -> c.isDigit() || c == ',' || c == ' ' } },
                            label = { Text("Numéros des sourates, dans l'ordre (ex. 1, 67, 36, 18)") }, modifier = Modifier.fillMaxWidth())
                        TextButton(onClick = { vm.reglerHifz { it.copy(hifzChoix = choix) } }) { Text("Enregistrer la liste") }
                        val noms = choix.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..114 }.map { coran.sourate(it).nomLat }
                        if (noms.isNotEmpty()) Text(noms.joinToString(" → "), style = MaterialTheme.typography.bodySmall, color = pal.doux)
                    }
                }
            }
        }
        item {
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Objectifs", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text("Nouveaux versets par jour : ${r.hifzVersetsParJour} (${r.hifzVersetsParJour * 7} par semaine)")
                    Slider(r.hifzVersetsParJour.toFloat(), { v -> vm.reglerHifz { it.copy(hifzVersetsParJour = v.toInt()) } }, valueRange = 1f..20f, steps = 18)
                    Text("Révisions par jour (au plus) : ${r.hifzRevisionsParJour} versets")
                    Slider(r.hifzRevisionsParJour.toFloat(), { v -> vm.modifierReglages { it.copy(hifzRevisionsParJour = v.toInt()) } }, valueRange = 5f..100f, steps = 18)
                    Text("Répétitions audio de chaque verset : ${if (r.hifzRepetitions == 0) "en boucle" else r.hifzRepetitions}")
                    Slider(r.hifzRepetitions.toFloat(), { v -> vm.modifierReglages { it.copy(hifzRepetitions = v.toInt()) } }, valueRange = 1f..10f, steps = 8)
                }
            }
        }
        item {
            Card {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Rappel quotidien", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Me rappeler de lire et réviser", Modifier.weight(1f))
                        Switch(r.rappelActif, { actif ->
                            if (actif && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else {
                                vm.modifierReglages { it.copy(rappelActif = actif) }
                                Rappels.planifier(context, actif, r.rappelMinutes)
                            }
                        })
                    }
                    OutlinedButton(onClick = {
                        TimePickerDialog(context, { _, h, m ->
                            vm.modifierReglages { it.copy(rappelMinutes = h * 60 + m) }
                            Rappels.planifier(context, r.rappelActif, h * 60 + m)
                        }, r.rappelMinutes / 60, r.rappelMinutes % 60, true).show()
                    }) { Text("Heure du rappel : %02d:%02d".format(r.rappelMinutes / 60, r.rappelMinutes % 60)) }
                }
            }
        }
        item {
            Text(
                "Méthode : révision espacée. Un passage bien récité revient après 1, 3, 7, 14, 30 puis 60 jours ; " +
                    "un passage hésitant ou à revoir revient dès le lendemain.",
                style = MaterialTheme.typography.bodySmall, color = pal.doux,
            )
        }
    }
}

/** Choix libre d'un passage : sourate et plage de versets. */
@Composable
private fun DialogueChoixPassage(vm: AppViewModel, coran: Coran, initial: PassageHifz, onFermer: () -> Unit, onValider: (PassageHifz, String) -> Unit) {
    var sF by remember { mutableFloatStateOf(initial.sourate.toFloat()) }
    val s = sF.toInt().coerceIn(1, 114)
    val nb = coran.sourate(s).nbVersets
    var de by remember(s) { mutableIntStateOf(if (s == initial.sourate) initial.de else 1) }
    var a by remember(s) { mutableIntStateOf(if (s == initial.sourate) initial.a.coerceAtMost(nb) else minOf(nb, 5)) }
    val appris by vm.appris.collectAsState()
    val dejaAppris = (de..a).all { s * 1000 + it in appris }
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Choisir un passage") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("$s. ${coran.sourate(s).nomLat}", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                    NomArabe(coran.sourate(s).nomAr, 20f, MaterialTheme.colorScheme.primary)
                }
                Slider(sF, { sF = it }, valueRange = 1f..114f, steps = 112)
                Text("Versets $de à $a (sur $nb)", style = MaterialTheme.typography.titleSmall)
                if (nb > 1) {
                    Slider(de.toFloat(), { de = it.toInt().coerceIn(1, nb); if (a < de) a = de }, valueRange = 1f..nb.toFloat())
                    Slider(a.toFloat(), { a = it.toInt().coerceIn(1, nb); if (de > a) de = a }, valueRange = 1f..nb.toFloat())
                }
                if (dejaAppris) Text("Passage déjà appris : la séance comptera comme une révision.", style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onValider(PassageHifz(s, de, a), if (dejaAppris) "revision" else "nouveau") }) { Text("Commencer") } },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}

// =====================================================================================
// Séance d'apprentissage ou de révision
// =====================================================================================

private val NIVEAUX = listOf("Tout", "¼ caché", "½ caché", "1er mot", "Caché")

@Composable
fun EcranSeanceHifz(vm: AppViewModel, coran: Coran, nav: NavHostController, sourate: Int, de: Int, a: Int, type: String) {
    val r by vm.reglages.collectAsState()
    val audio by LecteurAudio.etat.collectAsState()
    val context = LocalContext.current
    val pal = LocalPalette.current
    val nb = coran.sourate(sourate).nbVersets
    val p = PassageHifz(sourate, de.coerceIn(1, nb), a.coerceIn(de.coerceIn(1, nb), nb))
    val versets = (p.de..p.a).mapNotNull { coran.verset(sourate, it) }
    var niveau by rememberSaveable { mutableIntStateOf(if (type == "revision") 4 else 0) }
    var reveles by remember { mutableStateOf(setOf<Int>()) }
    var evaluation by remember { mutableStateOf(false) }
    val recite = if (audio.actif && audio.sourate == sourate) audio.verset else 0
    val fois = r.hifzRepetitions

    EcranAllume(true)
    Scaffold(
        topBar = {
            BarreHaut(
                (if (type == "revision") "Révision · " else "Apprentissage · ") + libellePassage(coran, p),
                "${p.nb} verset" + (if (p.nb > 1) "s" else "") + " · page ${versets.firstOrNull()?.page ?: ""}",
                onRetour = { nav.popBackStack() },
            )
        },
        bottomBar = {
            Column {
                BarreAudio(vm, coran, compacte = true)
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Récitation terminée ?", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { LecteurAudio.pause(); evaluation = true }) { Text("M'évaluer") }
                }
            }
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (type == "nouveau") Text(
                        "1. Écoutez chaque verset plusieurs fois.  2. Répétez-le en suivant le texte.  " +
                            "3. Augmentez le masquage.  4. Récitez tout le passage texte caché, puis évaluez-vous.",
                        style = MaterialTheme.typography.bodySmall, color = pal.doux,
                    ) else Text(
                        "Récitez le passage de mémoire, texte caché. Touchez un verset pour le vérifier, puis évaluez-vous.",
                        style = MaterialTheme.typography.bodySmall, color = pal.doux,
                    )
                    Text("Masquage du texte", style = MaterialTheme.typography.labelLarge)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        NIVEAUX.forEachIndexed { i, libelle ->
                            SegmentedButton(niveau == i, { niveau = i; reveles = emptySet() }, SegmentedButtonDefaults.itemShape(i, NIVEAUX.size)) {
                                Text(libelle, fontSize = 11.sp, maxLines = 1)
                            }
                        }
                    }
                    Text("Écoute (${if (fois == 0) "en boucle" else "$fois fois"} — réglable dans Programme)", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilledTonalButton(onClick = {
                            vm.ecouter(sourate, p.de, Repetition(sourate, p.de, p.a, fois, pauseALaFin = true, parVerset = true))
                        }) { Icon(Icons.Filled.Repeat, null); Spacer(Modifier.width(6.dp)); Text("Chaque verset") }
                        FilledTonalButton(onClick = {
                            vm.ecouter(sourate, p.de, Repetition(sourate, p.de, p.a, fois, pauseALaFin = true))
                        }) { Icon(Icons.Filled.Headphones, null); Spacer(Modifier.width(6.dp)); Text("Tout le passage") }
                        if (niveau > 0) OutlinedButton(onClick = { reveles = versets.map { it.id }.toSet() }) {
                            Icon(Icons.Filled.Visibility, null); Spacer(Modifier.width(6.dp)); Text("Tout montrer")
                        }
                    }
                    if (audio.actif && !audio.synchronise) Text(
                        "Avec ce récitateur, le minutage de cette sourate n'est pas disponible : la répétition verset par verset ne peut pas fonctionner. Choisissez un autre récitateur dans le lecteur audio.",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error,
                    )
                    if (p.de == 1) CartoucheSourate(coran, sourate, avecBasmala = true, taille = r.tailleLecture * 0.85f)
                }
            }
            items(versets, key = { it.id }) { v ->
                val montre = v.id in reveles
                Column(
                    Modifier.fillMaxWidth()
                        .background(if (v.numero == recite) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else Color.Transparent, RoundedCornerShape(10.dp))
                        .clickable { reveles = if (montre) reveles - v.id else reveles + v.id }
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    TexteMasque(v, if (montre) 0 else niveau, r.tailleLecture)
                    Text("${v.reference}" + if (niveau > 0 && !montre) " · toucher pour vérifier" else "",
                        style = MaterialTheme.typography.labelSmall, color = pal.doux)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            }
        }
    }

    if (evaluation) {
        AlertDialog(
            onDismissRequest = { evaluation = false },
            title = { Text("Comment s'est passée la récitation ?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Récitez le passage de mémoire (texte caché) avant de répondre. Soyez honnête : la date de la prochaine révision en dépend.",
                        style = MaterialTheme.typography.bodySmall)
                    listOf(
                        Triple(2, "Bien : sans erreur ni hésitation", MaterialTheme.colorScheme.primary),
                        Triple(1, "Hésitant : quelques hésitations", pal.or),
                        Triple(0, "À revoir : erreurs ou oublis", MaterialTheme.colorScheme.error),
                    ).forEach { (note, libelle, couleur) ->
                        Button(
                            onClick = {
                                vm.enregistrerSeance(p, type, note)
                                evaluation = false
                                Toast.makeText(context, when (note) {
                                    2 -> "Bravo, barakAllahu fik ! Séance enregistrée."
                                    1 -> "Séance enregistrée : révision prévue demain."
                                    else -> "Séance enregistrée : ce passage reviendra dès demain."
                                }, Toast.LENGTH_SHORT).show()
                                nav.popBackStack()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = couleur),
                            modifier = Modifier.fillMaxWidth(),
                        ) { Text(libelle) }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { evaluation = false }) { Text("Continuer la séance") } },
        )
    }
}

/**
 * Affiche un verset avec une partie des mots masqués. Le texte n'est jamais modifié :
 * les mots masqués sont seulement rendus invisibles (même mise en page), recouverts d'un bandeau.
 * niveau : 0 tout visible, 1 dernier quart caché, 2 dernière moitié cachée, 3 premier mot seul, 4 tout caché.
 */
@Composable
fun TexteMasque(v: Verset, niveau: Int, taille: Float) {
    val pal = LocalPalette.current
    val i = v.texte.lastIndexOf(' ')
    val corps = if (i > 0) v.texte.substring(0, i) else v.texte
    val numero = if (i > 0) v.texte.substring(i) else ""
    val mots = corps.split(' ')
    val n = mots.count { it.isNotBlank() }
    val visibles = when (niveau) {
        0 -> n
        1 -> n - kotlin.math.ceil(n * 0.25).toInt()
        2 -> n - kotlin.math.ceil(n * 0.5).toInt()
        3 -> 1
        else -> 0
    }.coerceIn(0, n)
    val bandeau = pal.doux.copy(alpha = if (pal.sombre) 0.35f else 0.22f)
    val texte = buildAnnotatedString {
        var compte = 0
        mots.forEachIndexed { k, mot ->
            if (k > 0) append(' ')
            if (mot.isBlank()) { append(mot); return@forEachIndexed }
            compte++
            if (compte <= visibles) append(mot)
            else withStyle(SpanStyle(color = Color.Transparent, background = bandeau)) { append(mot) }
        }
        append(numero)
    }
    Text(
        texte, Modifier.fillMaxWidth(),
        style = styleCoran(taille, pal.texteCoran).copy(textAlign = TextAlign.Right, textDirection = TextDirection.Rtl),
    )
}
