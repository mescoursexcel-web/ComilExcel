package ne.quranwarsh.ui.ecrans

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOn
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ne.quranwarsh.audio.EtatMinutage
import ne.quranwarsh.audio.LecteurAudio
import ne.quranwarsh.audio.Recitateurs
import ne.quranwarsh.audio.Repetition
import ne.quranwarsh.data.Coran
import ne.quranwarsh.ui.AppViewModel
import ne.quranwarsh.ui.theme.LocalPalette

fun duree(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, (s / 60) % 60, s % 60) else "%d:%02d".format(s / 60, s % 60)
}

val VITESSES = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/** Barre de lecture audio, affichée en bas des écrans de lecture lorsqu'une récitation est en cours. */
@Composable
fun BarreAudio(vm: AppViewModel, coran: Coran, compacte: Boolean = false) {
    val e by LecteurAudio.etat.collectAsState()
    if (!e.actif) return
    val pal = LocalPalette.current
    var repetition by remember { mutableStateOf(false) }
    var glisse by remember { mutableStateOf<Float?>(null) }
    val s = coran.sourate(e.sourate)

    Surface(tonalElevation = 6.dp, shadowElevation = 8.dp, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        "${s.nomLat} · " + if (e.verset > 0) "verset ${e.verset}" else "début",
                        style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        Recitateurs.parId(e.recitateur).nom + (if (e.horsLigne) " · hors connexion" else "") +
                            (e.repetition?.let { " · ${it.libelle}" } ?: ""),
                        style = MaterialTheme.typography.labelSmall, color = pal.doux, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (e.chargement) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                IconButton(onClick = { LecteurAudio.arreter() }) { Icon(Icons.Filled.Close, "Arrêter l'écoute") }
            }
            if (!compacte) {
                Slider(
                    value = glisse ?: e.position.toFloat(),
                    onValueChange = { glisse = it },
                    onValueChangeFinished = { glisse?.let { LecteurAudio.allerA(it.toLong()) }; glisse = null },
                    valueRange = 0f..(e.duree.coerceAtLeast(1)).toFloat(),
                    modifier = Modifier.height(28.dp),
                )
                Row {
                    Text(duree(e.position), fontSize = 11.sp, color = pal.doux)
                    Spacer(Modifier.weight(1f))
                    Text(duree(e.duree), fontSize = 11.sp, color = pal.doux)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = {
                    val i = VITESSES.indexOf(e.vitesse).let { if (it < 0) 2 else it }
                    vm.choisirVitesse(VITESSES[(i + 1) % VITESSES.size])
                }) { Text("×${e.vitesse.toString().removeSuffix(".0")}") }
                IconButton(onClick = { LecteurAudio.versetPrecedent() }) { Icon(Icons.Filled.SkipPrevious, "Verset précédent") }
                FilledIconButton(onClick = { LecteurAudio.basculer() }, modifier = Modifier.size(52.dp), shape = CircleShape) {
                    Icon(if (e.enLecture) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (e.enLecture) "Pause" else "Lecture", Modifier.size(30.dp))
                }
                IconButton(onClick = { LecteurAudio.versetSuivant() }) { Icon(Icons.Filled.SkipNext, "Verset suivant") }
                IconButton(onClick = { repetition = true }, enabled = e.synchronise) {
                    Icon(if (e.repetition != null) Icons.Filled.RepeatOn else Icons.Filled.Repeat, "Répétition",
                        tint = if (e.repetition != null) pal.or else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val m = e.minutage
            if (m is EtatMinutage.Refuse || (m is EtatMinutage.Absent && !e.chargement && e.enLecture)) {
                Text(
                    "Suivi verset par verset indisponible pour cette sourate avec ce récitateur" +
                        (if (m is EtatMinutage.Refuse) " (${m.raison})" else "") + " : écoute de la sourate entière.",
                    style = MaterialTheme.typography.labelSmall, color = pal.doux,
                )
            }
            e.erreur?.let {
                Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f), RoundedCornerShape(6.dp)).padding(6.dp))
            }
        }
    }

    if (repetition) {
        DialogueRepetition(e.sourate, e.verset.coerceAtLeast(1), s.nbVersets, actuelle = e.repetition,
            onValider = { LecteurAudio.repeter(it); if (!e.enLecture) LecteurAudio.basculer() },
            onFermer = { repetition = false })
    }
}

/**
 * Choix d'une répétition : un verset ou une plage de versets.
 * Pour une plage, deux façons : répéter chaque verset N fois avant de passer au suivant,
 * ou répéter toute la plage N fois. N : de 1 à 50, ou en boucle.
 */
@Composable
fun DialogueRepetition(
    sourate: Int, verset: Int, nbVersets: Int, actuelle: Repetition?,
    onValider: (Repetition?) -> Unit, onFermer: () -> Unit,
) {
    var de by remember { mutableIntStateOf(actuelle?.de ?: verset) }
    var a by remember { mutableIntStateOf(actuelle?.a ?: verset) }
    var fois by remember { mutableIntStateOf(actuelle?.fois ?: 3) }
    var parVerset by remember { mutableStateOf(actuelle?.parVerset ?: true) }
    var deF by remember { mutableFloatStateOf(de.toFloat()) }
    var aF by remember { mutableFloatStateOf(a.toFloat()) }
    val plage = a > de
    val chaque = plage && parVerset
    if (chaque && fois == 0) fois = 3
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Répétition") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(if (plage) "Du verset $de au verset $a" else "Verset $de", style = MaterialTheme.typography.titleSmall)
                if (nbVersets > 1) {
                    Text("Premier verset", style = MaterialTheme.typography.labelMedium)
                    Slider(deF, { deF = it; de = it.toInt().coerceIn(1, nbVersets); if (a < de) { a = de; aF = de.toFloat() } },
                        valueRange = 1f..nbVersets.toFloat())
                    Text("Dernier verset", style = MaterialTheme.typography.labelMedium)
                    Slider(aF, { aF = it; a = it.toInt().coerceIn(1, nbVersets); if (de > a) { de = a; deF = a.toFloat() } },
                        valueRange = 1f..nbVersets.toFloat())
                }
                if (plage) {
                    Text("Façon de répéter", style = MaterialTheme.typography.labelMedium)
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        SegmentedButton(parVerset, { parVerset = true }, SegmentedButtonDefaults.itemShape(0, 2)) { Text("Chaque verset", maxLines = 1) }
                        SegmentedButton(!parVerset, { parVerset = false }, SegmentedButtonDefaults.itemShape(1, 2)) { Text("Toute la plage", maxLines = 1) }
                    }
                }
                Text(if (chaque) "Nombre de fois par verset" else if (plage) "Nombre de fois pour la plage" else "Nombre de fois",
                    style = MaterialTheme.typography.labelMedium)
                // Réglage précis (1 à 50) ou en boucle.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilledTonalIconButton(onClick = { fois = if (fois == 0) 50 else (fois - 1).coerceAtLeast(1) }) { Icon(Icons.Filled.Remove, "Moins") }
                    Text(if (fois == 0) "∞" else "$fois", style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.width(56.dp), textAlign = TextAlign.Center)
                    FilledTonalIconButton(onClick = { fois = if (fois == 0) 1 else (fois + 1).coerceAtMost(50) }) { Icon(Icons.Filled.Add, "Plus") }
                    // « En boucle » n'a de sens que pour un verset ou une plage entière.
                    if (!chaque) FilterChip(fois == 0, { fois = if (fois == 0) 3 else 0 }, label = { Text("En boucle") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 3, 5, 7, 10).forEach { n -> FilterChip(fois == n, { fois = n }, label = { Text("$n") }) }
                }
                Text(
                    when {
                        chaque -> "Chaque verset, du $de au $a, sera récité $fois fois avant de passer au suivant, puis la lecture s'arrêtera."
                        plage && fois == 0 -> "Les versets $de à $a seront répétés en boucle."
                        plage -> "Les versets $de à $a seront récités $fois fois de suite, puis la lecture s'arrêtera."
                        fois == 0 -> "Le verset $de sera répété en boucle."
                        else -> "Le verset $de sera récité $fois fois, puis la lecture s'arrêtera."
                    },
                    style = MaterialTheme.typography.bodySmall, color = LocalPalette.current.doux,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val depart = if (verset in de..a) verset else de
                onValider(
                    if (chaque) Repetition(sourate, de, a, fois, pauseALaFin = true, parVerset = true, courant = depart)
                    else Repetition(sourate, de, a, fois, pauseALaFin = true)
                )
                onFermer()
            }) { Text("Répéter") }
        },
        dismissButton = {
            Row {
                if (actuelle != null) TextButton(onClick = { onValider(null); onFermer() }) { Text("Arrêter") }
                TextButton(onClick = onFermer) { Text("Annuler") }
            }
        },
    )
}
