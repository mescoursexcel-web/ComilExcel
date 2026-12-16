package ne.quranwarsh.ui.ecrans

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import ne.quranwarsh.audio.LecteurAudio
import ne.quranwarsh.data.Coran
import ne.quranwarsh.data.Verset
import ne.quranwarsh.ui.AppViewModel
import ne.quranwarsh.ui.theme.LocalPalette

@Composable
fun EcranLecture(vm: AppViewModel, coran: Coran, nav: NavHostController, sourateInit: Int, versetInit: Int) {
    var sourate by rememberSaveable { mutableIntStateOf(sourateInit.coerceIn(1, 114)) }
    var cible by rememberSaveable { mutableIntStateOf(versetInit) }
    var pleinEcran by rememberSaveable { mutableStateOf(false) }
    var selection by remember { mutableStateOf<Verset?>(null) }
    val r by vm.reglages.collectAsState()
    val s = coran.sourate(sourate)

    PleinEcran(pleinEcran)
    EcranAllume(r.ecranAllume)

    // Lecture continue : quand la récitation passe à la sourate suivante, le texte suit.
    val audio by LecteurAudio.etat.collectAsState()
    var sourateAudioPrecedente by remember { mutableIntStateOf(audio.sourate) }
    LaunchedEffect(audio.sourate) {
        if (r.suivreAudio && audio.actif && sourateAudioPrecedente == sourate && audio.sourate == sourate + 1) {
            sourate = audio.sourate; cible = 1
        }
        sourateAudioPrecedente = audio.sourate
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(!pleinEcran) {
                BarreHaut(
                    "${s.numero}. ${s.nomLat}", "${s.nbVersets} versets · juz ${s.juzDebut} · page ${s.pageDebut}",
                    onRetour = { nav.popBackStack() },
                ) {
                    IconButton(onClick = { vm.modifierReglages { it.copy(tailleLecture = (it.tailleLecture - 2f).coerceAtLeast(16f)) } }) {
                        Icon(Icons.Filled.TextDecrease, "Réduire le texte")
                    }
                    IconButton(onClick = { vm.modifierReglages { it.copy(tailleLecture = (it.tailleLecture + 2f).coerceAtMost(48f)) } }) {
                        Icon(Icons.Filled.TextIncrease, "Agrandir le texte")
                    }
                    IconButton(onClick = {
                        vm.ecouter(sourate, if (r.derniereSourate == sourate) r.dernierVerset else 1)
                    }) { Icon(Icons.Filled.Headphones, "Écouter") }
                    IconButton(onClick = {
                        val page = coran.verset(r.derniereSourate, r.dernierVerset)?.takeIf { it.sourate == sourate }?.page ?: s.pageDebut
                        nav.navigate("mushaf/$page")
                    }) { Icon(Icons.Filled.AutoStories, "Mode Mushaf") }
                    IconButton(onClick = { pleinEcran = true }) { Icon(Icons.Filled.Fullscreen, "Plein écran") }
                }
            }
            Box(Modifier.weight(1f)) {
                key(sourate) {
                    ListeVersets(
                        vm, coran, sourate, cible, r.tailleLecture, pleinEcran, r.suivreAudio,
                        onSelection = { selection = it },
                        onChanger = { n -> sourate = n; cible = 1 },
                    )
                }
            }
            BarreAudio(vm, coran, compacte = pleinEcran)
        }
        if (pleinEcran) {
            SmallFloatingActionButton(
                onClick = { pleinEcran = false },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp),
            ) { Icon(Icons.Filled.FullscreenExit, "Quitter le plein écran") }
        }
    }

    selection?.let { v ->
        ActionsVerset(v, coran, vm, onFermer = { selection = null }, onVoirMushaf = { nav.navigate("mushaf/${it.page}") })
    }
}

@OptIn(FlowPreview::class)
@Composable
private fun ListeVersets(
    vm: AppViewModel, coran: Coran, sourate: Int, cible: Int, taille: Float, pleinEcran: Boolean, suivre: Boolean,
    onSelection: (Verset) -> Unit, onChanger: (Int) -> Unit,
) {
    val versets = coran.versetsDe(sourate)
    val favoris by vm.favoris.collectAsState()
    val notes by vm.notes.collectAsState()
    val pal = LocalPalette.current
    // Élément 0 = cartouche de la sourate ; l'élément n correspond au verset n.
    val etat = rememberLazyListState(initialFirstVisibleItemIndex = cible.coerceIn(1, versets.size).let { if (it == 1) 0 else it })

    LaunchedEffect(sourate) { versets.getOrNull(cible - 1)?.let { vm.ouvrirSourate(it) } }
    LaunchedEffect(etat) {
        snapshotFlow { etat.firstVisibleItemIndex }
            .distinctUntilChanged()
            .debounce(700)
            .collect { i -> versets.getOrNull((i - 1).coerceAtLeast(0))?.let { vm.positionLecture(it) } }
    }

    // Verset en cours de récitation : surligné, et la liste le suit si l'option est active.
    val audio by LecteurAudio.etat.collectAsState()
    val recite = if (audio.actif && audio.sourate == sourate && audio.verset > 0) audio.verset else 0
    LaunchedEffect(recite) {
        if (suivre && recite > 0 && audio.enLecture) {
            val visibles = etat.layoutInfo.visibleItemsInfo.map { it.index }
            if (recite !in visibles.dropLast(1)) etat.animateScrollToItem(recite)
        }
    }

    val favSet = remember(favoris) { favoris.map { it.sourate * 1000 + it.verset }.toSet() }
    val noteSet = remember(notes) { notes.map { it.sourate * 1000 + it.verset }.toSet() }

    LazyColumn(
        state = etat, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = if (pleinEcran) 8.dp else 0.dp, bottom = 24.dp),
    ) {
        item(key = "titre") {
            Column(if (pleinEcran) Modifier.statusBarsPadding() else Modifier) {
                CartoucheSourate(coran, sourate, avecBasmala = true, taille = taille)
            }
        }
        itemsIndexed(versets, key = { _, v -> v.id }) { _, v ->
            val surligne = v.numero == cible && cible > 1
            val fond = when {
                v.numero == recite -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                surligne -> pal.or.copy(alpha = 0.10f)
                else -> androidx.compose.ui.graphics.Color.Transparent
            }
            Column(
                Modifier.fillMaxWidth()
                    .background(fond, RoundedCornerShape(10.dp))
                    .clickable { onSelection(v) }
                    .padding(horizontal = 6.dp, vertical = 8.dp)
            ) {
                TexteCoran(v.texte, taille, Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${v.sourate}:${v.numero}", style = MaterialTheme.typography.labelSmall, color = pal.doux)
                    if (v.page != versets.getOrNull(v.numero - 2)?.page) {
                        Spacer(Modifier.width(8.dp))
                        Text("page ${v.page}", style = MaterialTheme.typography.labelSmall, color = pal.or)
                    }
                    Spacer(Modifier.weight(1f))
                    val k = v.sourate * 1000 + v.numero
                    if (k in noteSet) Icon(Icons.Filled.EditNote, "Note", Modifier.size(16.dp), tint = pal.doux)
                    if (k in favSet) Icon(Icons.Filled.Star, "Favori", Modifier.size(16.dp), tint = pal.or)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }
        item(key = "fin") {
            Row(Modifier.fillMaxWidth().padding(top = 20.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                if (sourate > 1) FilledTonalButton(onClick = { onChanger(sourate - 1) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null); Spacer(Modifier.width(6.dp)); Text(coran.sourate(sourate - 1).nomLat)
                } else Spacer(Modifier.width(1.dp))
                if (sourate < 114) FilledTonalButton(onClick = { onChanger(sourate + 1) }) {
                    Text(coran.sourate(sourate + 1).nomLat); Spacer(Modifier.width(6.dp)); Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                }
            }
            Spacer(Modifier.navigationBarsPadding())
        }
    }
}
