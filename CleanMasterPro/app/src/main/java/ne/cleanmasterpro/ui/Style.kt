package ne.cleanmasterpro.ui

import android.graphics.Bitmap
import android.media.ThumbnailUtils
import android.util.LruCache
import android.util.Size
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ne.cleanmasterpro.core.Element
import ne.cleanmasterpro.core.Famille
import ne.cleanmasterpro.core.famille
import java.io.File

/* Palette de la maquette : pastels sur fond bleu clair ou bleu nuit. */
val Corail = Color(0xFFF2A0A0)
val Menthe = Color(0xFFA8F0C0)
val Rose = Color(0xFFF0A8D0)
val Azur = Color(0xFFA8CCF8)
val Lavande = Color(0xFFA29BF4)
val Nuit = Color(0xFF23243A)
val Vert = Color(0xFF12C77A)
val Encre = Color(0xFF181A2A)
val BleuCoche = Color(0xFF2F8CFF)

/** Anneau de progression ; le contenu est centré à l'intérieur. */
@Composable
fun Anneau(
    part: Float,
    diametre: Dp,
    couleur: Color,
    fond: Color,
    modifier: Modifier = Modifier,
    centre: @Composable () -> Unit
) {
    val anime by animateFloatAsState(part.coerceIn(0f, 1f), tween(900), label = "anneau")
    Box(modifier.size(diametre), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val e = size.minDimension * 0.1f
            val trait = Stroke(e, cap = StrokeCap.Round)
            val zone = androidx.compose.ui.geometry.Size(size.width - e, size.height - e)
            drawArc(fond, 0f, 360f, false, Offset(e / 2, e / 2), zone, style = trait)
            drawArc(couleur, -90f, 360f * anime, false, Offset(e / 2, e / 2), zone, style = trait)
        }
        centre()
    }
}

@Composable
fun BoutonPilule(texte: String, onClick: () -> Unit, modifier: Modifier = Modifier, actif: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = actif,
        modifier = modifier,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = Violet, contentColor = Color.White)
    ) { Text(texte) }
}

@Composable
fun Coche(coche: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier.size(24.dp).clip(CircleShape)
            .background(if (coche) BleuCoche else Color.Black.copy(alpha = 0.2f))
            .border(2.dp, Color.White, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (coche) Icon(Icons.Rounded.Check, "Cochée", Modifier.size(16.dp), Color.White)
    }
}

private val cache = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap) = value.byteCount
}

/** Vignette d'une photo ou d'une vidéo : toucher pour cocher, appui long pour ouvrir. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Vignette(e: Element, coche: Boolean, ouvrir: () -> Unit, basculer: () -> Unit, modifier: Modifier = Modifier) {
    val video = famille(e.nom) == Famille.VIDEOS
    val image by produceState(cache.get(e.chemin), e.chemin) {
        if (value == null) value = withContext(Dispatchers.IO) {
            try {
                val cote = Size(240, 240)
                val b = if (video) ThumbnailUtils.createVideoThumbnail(File(e.chemin), cote, null)
                else ThumbnailUtils.createImageThumbnail(File(e.chemin), cote, null)
                cache.put(e.chemin, b)
                b
            } catch (_: Exception) {
                null
            }
        }
    }
    Box(
        modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .combinedClickable(onClick = basculer, onLongClick = ouvrir)
    ) {
        val b = image
        if (b != null) Image(b.asImageBitmap(), e.nom, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Icon(Icons.Rounded.InsertDriveFile, e.nom, Modifier.align(Alignment.Center))
        if (video) Icon(Icons.Rounded.PlayCircle, null, Modifier.align(Alignment.Center).size(32.dp), Color.White)
        Coche(coche, Modifier.align(Alignment.TopEnd).padding(4.dp))
    }
}
