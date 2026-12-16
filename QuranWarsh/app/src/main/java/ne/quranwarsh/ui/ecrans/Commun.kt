package ne.quranwarsh.ui.ecrans

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ne.quranwarsh.audio.Repetition
import ne.quranwarsh.data.Carnet
import ne.quranwarsh.data.Coran
import ne.quranwarsh.data.Verset
import ne.quranwarsh.ui.AppViewModel
import ne.quranwarsh.ui.theme.LocalPalette
import ne.quranwarsh.ui.theme.PoliceWarsh
import ne.quranwarsh.ui.theme.styleCoran
import kotlin.math.cos
import kotlin.math.sin

/** Étoile à huit branches (khatam), tracée comme deux carrés superposés. */
fun etoile(centre: Offset, rayon: Float): Path {
    val p = Path()
    for (k in 0 until 16) {
        val r = if (k % 2 == 0) rayon else rayon * 0.80f
        val a = Math.PI / 8 * k - Math.PI / 2
        val x = centre.x + r * cos(a).toFloat()
        val y = centre.y + r * sin(a).toFloat()
        if (k == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

/** Motif géométrique discret (réseau d'étoiles à huit branches). */
@Composable
fun MotifIslamique(modifier: Modifier, couleur: Color, pas: Dp = 44.dp) {
    Canvas(modifier) {
        val s = pas.toPx()
        var y = 0f
        var ligne = 0
        while (y < size.height + s) {
            var x = if (ligne % 2 == 0) 0f else s / 2
            while (x < size.width + s) {
                drawPath(etoile(Offset(x, y), s * 0.32f), couleur, style = Stroke(width = 1.2.dp.toPx()))
                x += s
            }
            y += s / 2
            ligne++
        }
    }
}

/** Numéro dans une étoile dorée (liste des sourates). */
@Composable
fun NumeroEtoile(n: Int, taille: Dp = 40.dp) {
    val or = LocalPalette.current.or
    Box(Modifier.size(taille), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(taille)) {
            drawPath(etoile(Offset(size.width / 2, size.height / 2), size.minDimension / 2.1f), or, style = Stroke(1.4.dp.toPx()))
        }
        Text("$n", fontSize = if (n > 99) 11.sp else 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
fun BarreHaut(
    titre: String,
    sousTitre: String? = null,
    onRetour: (() -> Unit)? = null,
    actions: @Composable () -> Unit = {},
) {
    TopAppBar(
        title = {
            Column {
                Text(titre, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                if (sousTitre != null) Text(sousTitre, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        },
        navigationIcon = {
            if (onRetour != null) IconButton(onClick = onRetour) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") }
        },
        actions = { actions() },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

/** Texte coranique, toujours de droite à gauche, avec la police Warsh. */
@Composable
fun TexteCoran(texte: String, taille: Float, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Right, couleur: Color? = null) {
    Text(
        texte,
        modifier = modifier,
        style = styleCoran(taille, couleur ?: LocalPalette.current.texteCoran).copy(textAlign = align, textDirection = TextDirection.Rtl),
    )
}

/** Nom arabe d'une sourate (police Warsh). */
@Composable
fun NomArabe(nom: String, taille: Float = 22f, couleur: Color? = null) {
    Text(nom, fontFamily = PoliceWarsh, fontSize = taille.sp, color = couleur ?: MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Rtl, lineHeight = (taille * 1.7f).sp))
}

/** Bandeau de titre de sourate, inspiré des cartouches du Mushaf. */
@Composable
fun CartoucheSourate(coran: Coran, numero: Int, avecBasmala: Boolean, taille: Float) {
    val pal = LocalPalette.current
    val s = coran.sourate(numero)
    Column(Modifier.fillMaxWidth().padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (pal.sombre) 0.55f else 0.6f), RoundedCornerShape(14.dp))
                .padding(vertical = 4.dp),
            contentAlignment = Alignment.Center,
        ) {
            MotifIslamique(Modifier.matchParentSize(), pal.or.copy(alpha = 0.25f), 30.dp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${s.nbVersets} versets", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(14.dp))
                NomArabe("سُورَةُ " + s.nomAr, taille * 0.95f, MaterialTheme.colorScheme.onPrimaryContainer)
                Spacer(Modifier.width(14.dp))
                Text("n° ${s.numero}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
        if (avecBasmala && numero != 9 && coran.basmala.isNotEmpty()) {
            TexteCoran(coran.basmala, taille, Modifier.fillMaxWidth().padding(top = 6.dp), align = TextAlign.Center)
        }
    }
}

fun referenceLisible(coran: Coran, v: Verset) = "${coran.sourate(v.sourate).nomLat} ${v.sourate}:${v.numero}"

fun texteAPartager(coran: Coran, v: Verset): String {
    val s = coran.sourate(v.sourate)
    return "${v.texte}\n\n— Sourate ${s.nomLat} (${s.nomAr}), verset ${v.numero} · page ${v.page}\nRiwaya Warsh ‘an Nafi‘ · AL-QURAN WARSH"
}

fun copier(context: Context, texte: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText("Verset", texte))
    Toast.makeText(context, "Copié", Toast.LENGTH_SHORT).show()
}

fun partager(context: Context, texte: String) {
    val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, texte) }
    context.startActivity(Intent.createChooser(i, "Partager le verset"))
}

/** Feuille d'actions sur un verset : favoris, note, signet, copier, partager, changer de mode. */
@Composable
fun ActionsVerset(
    verset: Verset,
    coran: Coran,
    vm: AppViewModel,
    onFermer: () -> Unit,
    onVoirLecture: ((Verset) -> Unit)? = null,
    onVoirMushaf: ((Verset) -> Unit)? = null,
) {
    val context = LocalContext.current
    val favoris by vm.favoris.collectAsState()
    val notes by vm.notes.collectAsState()
    val estFavori = favoris.any { it.sourate == verset.sourate && it.verset == verset.numero }
    val noteExistante = notes.firstOrNull { it.sourate == verset.sourate && it.verset == verset.numero }
    var dialogue by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onFermer) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 12.dp)) {
            Text(
                "Sourate ${coran.sourate(verset.sourate).nomLat} · verset ${verset.numero} · page ${verset.page} · juz ${verset.juz}",
                style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(horizontal = 20.dp)
            )
            Box(Modifier.padding(horizontal = 20.dp, vertical = 8.dp).height(110.dp).verticalScroll(rememberScrollState())) {
                TexteCoran(verset.texte, 22f, Modifier.fillMaxWidth())
            }
            HorizontalDivider()
            LigneAction(Icons.Filled.PlayArrow, "Écouter à partir de ce verset") { vm.ecouter(verset.sourate, verset.numero); onFermer() }
            LigneAction(Icons.Filled.Headphones, "Écouter ce verset seul") {
                vm.ecouter(verset.sourate, verset.numero, Repetition(verset.sourate, verset.numero, verset.numero, 1, pauseALaFin = true)); onFermer()
            }
            LigneAction(Icons.Filled.Repeat, "Répéter ce verset ou une plage…") { dialogue = "repetition" }
            LigneAction(if (estFavori) Icons.Filled.Star else Icons.Outlined.StarBorder,
                if (estFavori) "Gérer les favoris" else "Ajouter aux favoris") { dialogue = "favori" }
            LigneAction(Icons.Filled.EditNote, if (noteExistante != null) "Modifier ma note" else "Ajouter une note") { dialogue = "note" }
            LigneAction(Icons.Filled.Bookmark, "Placer un signet ici") { dialogue = "signet" }
            LigneAction(Icons.Filled.ContentCopy, "Copier le verset") { copier(context, texteAPartager(coran, verset)); onFermer() }
            LigneAction(Icons.Filled.Share, "Partager le verset") { partager(context, texteAPartager(coran, verset)); onFermer() }
            if (onVoirLecture != null) LigneAction(Icons.Filled.ViewAgenda, "Ouvrir en mode lecture") { onFermer(); onVoirLecture(verset) }
            if (onVoirMushaf != null) LigneAction(Icons.Filled.AutoStories, "Voir dans le Mushaf (page ${verset.page})") { onFermer(); onVoirMushaf(verset) }
        }
    }

    when (dialogue) {
        "repetition" -> DialogueRepetition(verset.sourate, verset.numero, coran.sourate(verset.sourate).nbVersets, null,
            onValider = { rep -> if (rep != null) vm.ecouter(rep.sourate, rep.de, rep); onFermer() },
            onFermer = { dialogue = "" })
        "favori" -> DialogueFavori(verset, vm, favoris.map { it.collection }.distinct(),
            favoris.filter { it.sourate == verset.sourate && it.verset == verset.numero }.map { it.collection }.toSet()) { dialogue = "" }
        "note" -> DialogueTexte(
            titre = "Note personnelle · ${verset.reference}", initial = noteExistante?.texte ?: "",
            etiquette = "Votre note", multiligne = true,
            onValider = { vm.enregistrerNote(verset, it); Toast.makeText(context, if (it.isBlank()) "Note supprimée" else "Note enregistrée", Toast.LENGTH_SHORT).show() },
            onFermer = { dialogue = "" },
        )
        "signet" -> DialogueTexte(
            titre = "Nouveau signet", initial = "${coran.sourate(verset.sourate).nomLat} ${verset.reference}",
            etiquette = "Nom du signet", multiligne = false,
            onValider = { vm.ajouterSignet(it.ifBlank { verset.reference }, verset); Toast.makeText(context, "Signet placé", Toast.LENGTH_SHORT).show() },
            onFermer = { dialogue = "" },
        )
    }
}

@Composable
private fun LigneAction(icone: ImageVector, texte: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icone, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Text(texte, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun DialogueFavori(verset: Verset, vm: AppViewModel, collections: List<String>, dejaDans: Set<String>, onFermer: () -> Unit) {
    val toutes = (listOf(Carnet.COLLECTION_DEFAUT) + collections).distinct()
    var choix by remember { mutableStateOf(dejaDans.ifEmpty { setOf(Carnet.COLLECTION_DEFAUT) }) }
    var nouvelle by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text("Favoris · ${verset.reference}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Collections", style = MaterialTheme.typography.labelLarge)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    toutes.forEach { c ->
                        FilterChip(selected = c in choix, onClick = { choix = if (c in choix) choix - c else choix + c }, label = { Text(c) })
                    }
                }
                OutlinedTextField(nouvelle, { nouvelle = it }, label = { Text("Nouvelle collection (facultatif)") }, singleLine = true)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cibles = choix + listOfNotNull(nouvelle.trim().ifBlank { null })
                (dejaDans - cibles).forEach { vm.retirerFavori(verset.sourate, verset.numero, it) }
                (cibles - dejaDans).forEach { vm.ajouterFavori(verset, it) }
                onFermer()
            }) { Text("Enregistrer") }
        },
        dismissButton = {
            if (dejaDans.isNotEmpty()) TextButton(onClick = { vm.retirerFavori(verset.sourate, verset.numero); onFermer() }) { Text("Retirer de tout") }
            else TextButton(onClick = onFermer) { Text("Annuler") }
        },
    )
}

@Composable
fun DialogueTexte(titre: String, initial: String, etiquette: String, multiligne: Boolean, onValider: (String) -> Unit, onFermer: () -> Unit) {
    var texte by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onFermer,
        title = { Text(titre) },
        text = {
            OutlinedTextField(texte, { texte = it }, label = { Text(etiquette) }, singleLine = !multiligne,
                minLines = if (multiligne) 4 else 1, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = { TextButton(onClick = { onValider(texte); onFermer() }) { Text("Enregistrer") } },
        dismissButton = { TextButton(onClick = onFermer) { Text("Annuler") } },
    )
}
