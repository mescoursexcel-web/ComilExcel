package ne.quranwarsh.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import ne.quranwarsh.R

val Emeraude = Color(0xFF0F6B4F)
val VertFonce = Color(0xFF0B3D2E)
val Ivoire = Color(0xFFFBF7EC)
val IvoireFonce = Color(0xFFF2EBD9)
val Or = Color(0xFFC9A227)
val OrClair = Color(0xFFE3C770)
val Nuit = Color(0xFF0E1411)
val NuitCarte = Color(0xFF17201C)

/** Police officielle KFGQPC WARSH Uthmanic Script (non modifiée). */
val PoliceWarsh = FontFamily(Font(R.font.warsh))

/** Couleurs propres à l'application, en plus du schéma Material. */
data class Palette(
    val or: Color,
    val page: Color,
    val cadre: Color,
    val texteCoran: Color,
    val doux: Color,
    val sombre: Boolean,
)

val LocalPalette = staticCompositionLocalOf {
    Palette(Or, Ivoire, Or, Color(0xFF1B1B1B), Color(0xFF6B6B5E), false)
}

private val Clair = lightColorScheme(
    primary = Emeraude,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBDD),
    onPrimaryContainer = VertFonce,
    secondary = Color(0xFF8A6D10),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF5E7B8),
    onSecondaryContainer = Color(0xFF3D2F00),
    background = Ivoire,
    onBackground = Color(0xFF1B1C18),
    surface = Ivoire,
    onSurface = Color(0xFF1B1C18),
    surfaceVariant = IvoireFonce,
    onSurfaceVariant = Color(0xFF4F5048),
    surfaceContainer = Color(0xFFF6F0E1),
    surfaceContainerHigh = Color(0xFFF1EAD8),
    surfaceContainerLow = Color(0xFFFAF5E8),
    outline = Color(0xFFB8AE90),
    outlineVariant = Color(0xFFE2D9C2),
)

private val Sombre = darkColorScheme(
    primary = Color(0xFF6FD3A8),
    onPrimary = Color(0xFF003826),
    primaryContainer = Emeraude,
    onPrimaryContainer = Color(0xFFD8F5E8),
    secondary = OrClair,
    onSecondary = Color(0xFF3D2F00),
    secondaryContainer = Color(0xFF4A3B05),
    onSecondaryContainer = Color(0xFFF5E7B8),
    background = Nuit,
    onBackground = Color(0xFFE5E3DA),
    surface = Nuit,
    onSurface = Color(0xFFE5E3DA),
    surfaceVariant = NuitCarte,
    onSurfaceVariant = Color(0xFFC2C5BC),
    surfaceContainer = NuitCarte,
    surfaceContainerHigh = Color(0xFF1D2723),
    surfaceContainerLow = Color(0xFF131A17),
    outline = Color(0xFF5C665F),
    outlineVariant = Color(0xFF2E3833),
)

private val Typo = Typography().let { t ->
    t.copy(
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.SemiBold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    )
}

@Composable
fun ThemeQuran(theme: String, content: @Composable () -> Unit) {
    val sombre = when (theme) {
        "clair" -> false
        "sombre" -> true
        else -> isSystemInDarkTheme()
    }
    val palette = if (sombre) Palette(OrClair, NuitCarte, Color(0xFF8C7530), Color(0xFFEDE8D8), Color(0xFF9AA39C), true)
    else Palette(Or, Color(0xFFFFFCF3), Or, Color(0xFF161616), Color(0xFF6B6B5E), false)
    androidx.compose.runtime.CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(colorScheme = if (sombre) Sombre else Clair, typography = Typo, content = content)
    }
}

/** Style du texte coranique : interligne large pour que les signes ne se chevauchent pas. */
fun styleCoran(tailleSp: Float, couleur: Color) = TextStyle(
    fontFamily = PoliceWarsh,
    fontSize = tailleSp.sp,
    lineHeight = (tailleSp * 2.05f).sp,
    color = couleur,
)
