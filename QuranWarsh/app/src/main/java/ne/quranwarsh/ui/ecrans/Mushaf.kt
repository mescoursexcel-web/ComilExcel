package ne.quranwarsh.ui.ecrans

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.TextDecrease
import androidx.compose.material.icons.filled.TextIncrease
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import kotlinx.coroutines.launch
import ne.quranwarsh.audio.LecteurAudio
import ne.quranwarsh.data.Coran
import ne.quranwarsh.data.Verset
import ne.quranwarsh.ui.AppViewModel
import ne.quranwarsh.ui.theme.LocalPalette
import ne.quranwarsh.ui.theme.styleCoran

@Composable
fun EcranMushaf(vm: AppViewModel, coran: Coran, nav: NavHostController, pageInit: Int) {
    val r by vm.reglages.collectAsState()
    val etat = rememberPagerState(initialPage = (pageInit - 1).coerceIn(0, 603)) { 604 }
    var pleinEcran by rememberSaveable { mutableStateOf(false) }
    var selection by remember { mutableStateOf<Verset?>(null) }
    var allerA by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val portee = rememberCoroutineScope()
    val context = LocalContext.current
    val page = etat.currentPage + 1
    val premier = coran.versetsPage(page).first()

    PleinEcran(pleinEcran)
    EcranAllume(r.ecranAllume)

    LaunchedEffect(etat) {
        snapshotFlow { etat.settledPage }.collect { vm.positionMushaf(it + 1) }
    }

    // Verset en cours de récitation : surligné, et la page tourne toute seule si l'option est active.
    val audio by LecteurAudio.etat.collectAsState()
    val recite = if (audio.actif && audio.verset > 0) coran.verset(audio.sourate, audio.verset) else null
    LaunchedEffect(recite?.page) {
        val p = recite?.page ?: return@LaunchedEffect
        if (r.suivreAudio && audio.enLecture && p != etat.currentPage + 1) etat.animateScrollToPage(p - 1)
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            AnimatedVisibility(!pleinEcran) {
                BarreHaut(
                    "Page $page · ${coran.sourate(premier.sourate).nomLat}", "Juz ${premier.juz} · Mushaf de Médine (Warsh)",
                    onRetour = { nav.popBackStack() },
                ) {
                    IconButton(onClick = { vm.modifierReglages { it.copy(tailleMushaf = (it.tailleMushaf - 1f).coerceAtLeast(14f)) } }) {
                        Icon(Icons.Filled.TextDecrease, "Réduire")
                    }
                    IconButton(onClick = { vm.modifierReglages { it.copy(tailleMushaf = (it.tailleMushaf + 1f).coerceAtMost(40f)) } }) {
                        Icon(Icons.Filled.TextIncrease, "Agrandir")
                    }
                    IconButton(onClick = { vm.ecouter(premier.sourate, premier.numero) }) { Icon(Icons.Filled.Headphones, "Écouter cette page") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, "Plus") }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem(text = { Text("Aller à la page…") }, leadingIcon = { Icon(Icons.Filled.FindInPage, null) },
                                onClick = { menu = false; allerA = true })
                            DropdownMenuItem(text = { Text("Placer un signet sur cette page") }, leadingIcon = { Icon(Icons.Filled.Bookmark, null) },
                                onClick = {
                                    menu = false
                                    vm.ajouterSignet("Page $page · ${coran.sourate(premier.sourate).nomLat}", premier)
                                    Toast.makeText(context, "Signet placé sur la page $page", Toast.LENGTH_SHORT).show()
                                })
                            DropdownMenuItem(text = { Text("Mode lecture") }, leadingIcon = { Icon(Icons.Filled.ViewAgenda, null) },
                                onClick = { menu = false; nav.navigate("lecture/${premier.sourate}/${premier.numero}") })
                            DropdownMenuItem(text = { Text("Plein écran") }, leadingIcon = { Icon(Icons.Filled.Fullscreen, null) },
                                onClick = { menu = false; pleinEcran = true })
                        }
                    }
                }
            }
            // Sens de lecture arabe : la page suivante se trouve à gauche.
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HorizontalPager(state = etat, modifier = Modifier.fillMaxWidth().weight(1f), beyondViewportPageCount = 1, key = { it }) { index ->
                    PageMushaf(
                        coran, index + 1, r.tailleMushaf, pleinEcran, selection?.id, recite?.id,
                        onTap = { pleinEcran = !pleinEcran },
                        onLongPress = { selection = it },
                    )
                }
            }
            BarreAudio(vm, coran, compacte = true)
        }
        if (pleinEcran) {
            SmallFloatingActionButton(
                onClick = { pleinEcran = false },
                modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(12.dp),
            ) { Icon(Icons.Filled.FullscreenExit, "Quitter le plein écran") }
        }
    }

    selection?.let { v ->
        ActionsVerset(v, coran, vm, onFermer = { selection = null }, onVoirLecture = { nav.navigate("lecture/${it.sourate}/${it.numero}") })
    }

    if (allerA) {
        var saisie by remember { mutableStateOf("$page") }
        AlertDialog(
            onDismissRequest = { allerA = false },
            title = { Text("Aller à la page") },
            text = {
                OutlinedTextField(saisie, { saisie = it.filter(Char::isDigit).take(3) }, label = { Text("Page (1 à 604)") },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            },
            confirmButton = {
                TextButton(onClick = {
                    val p = saisie.toIntOrNull()
                    if (p != null && p in 1..604) portee.launch { etat.scrollToPage(p - 1) }
                    allerA = false
                }) { Text("Aller") }
            },
            dismissButton = { TextButton(onClick = { allerA = false }) { Text("Annuler") } },
        )
    }
}

/** Une page du Mushaf : versets de la page, cartouches des sourates qui y commencent, numéro de page. */
@Composable
private fun PageMushaf(
    coran: Coran, page: Int, taille: Float, pleinEcran: Boolean, selectionId: Int?, reciteId: Int?,
    onTap: () -> Unit, onLongPress: (Verset) -> Unit,
) {
    val pal = LocalPalette.current
    val versets = coran.versetsPage(page)
    // Blocs : une sourate qui commence sur la page ouvre un nouveau bloc précédé de son cartouche.
    val blocs = remember(page) {
        val res = mutableListOf<MutableList<Verset>>()
        versets.forEach { v -> if (res.isEmpty() || v.numero == 1) res += mutableListOf(v) else res.last() += v }
        res
    }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .then(if (pleinEcran) Modifier.statusBarsPadding() else Modifier)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
            NomArabe(coran.sourate(versets.first().sourate).nomAr, 17f, pal.or)
            Spacer(Modifier.weight(1f))
            Text("Juz ${versets.first().juz}", style = MaterialTheme.typography.labelMedium, color = pal.or)
        }
        Box(
            Modifier.fillMaxWidth()
                .background(pal.page, RoundedCornerShape(6.dp))
                .border(BorderStroke(2.dp, pal.cadre), RoundedCornerShape(6.dp))
                .padding(4.dp)
                .border(BorderStroke(0.8.dp, pal.cadre.copy(alpha = 0.6f)), RoundedCornerShape(4.dp))
                .padding(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Column {
                blocs.forEach { bloc ->
                    if (bloc.first().numero == 1) CartoucheSourate(coran, bloc.first().sourate, avecBasmala = true, taille = taille)
                    BlocTexte(bloc, taille, selectionId, reciteId, pal.or, onTap, onLongPress)
                }
            }
        }
        Text(
            "﴿ $page ﴾", modifier = Modifier.fillMaxWidth().padding(top = 6.dp), textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge, color = pal.or,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun BlocTexte(
    bloc: List<Verset>, taille: Float, selectionId: Int?, reciteId: Int?, or: androidx.compose.ui.graphics.Color,
    onTap: () -> Unit, onLongPress: (Verset) -> Unit,
) {
    val pal = LocalPalette.current
    // Plages de caractères de chaque verset, pour retrouver le verset touché.
    val vert = MaterialTheme.colorScheme.primary
    val (texte, plages) = remember(bloc, selectionId, reciteId) {
        val p = mutableListOf<Pair<IntRange, Verset>>()
        val t: AnnotatedString = buildAnnotatedString {
            bloc.forEachIndexed { i, v ->
                if (i > 0) append(" ")
                val debut = length
                when (v.id) {
                    selectionId -> { pushStyle(SpanStyle(background = or.copy(alpha = 0.25f))); append(v.texte); pop() }
                    reciteId -> { pushStyle(SpanStyle(background = vert.copy(alpha = 0.16f))); append(v.texte); pop() }
                    else -> append(v.texte)
                }
                p += (debut until length) to v
            }
        }
        t to p
    }
    var mise by remember { mutableStateOf<TextLayoutResult?>(null) }
    Text(
        texte,
        modifier = Modifier.fillMaxWidth().pointerInput(bloc) {
            detectTapGestures(
                onTap = { onTap() },
                onLongPress = { pos ->
                    val m = mise ?: return@detectTapGestures
                    val o = m.getOffsetForPosition(pos)
                    plages.firstOrNull { o in it.first }?.second?.let(onLongPress)
                        ?: plages.minByOrNull { kotlin.math.abs(it.first.first - o) }?.second?.let(onLongPress)
                },
            )
        },
        style = styleCoran(taille, pal.texteCoran).copy(textAlign = TextAlign.Justify, textDirection = TextDirection.Rtl),
        onTextLayout = { mise = it },
    )
}
