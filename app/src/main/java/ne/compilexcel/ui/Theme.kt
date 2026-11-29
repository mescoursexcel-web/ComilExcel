package ne.compilexcel.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF0B5D4B), onPrimary = Color.White,
    primaryContainer = Color(0xFFCFF1E4), onPrimaryContainer = Color(0xFF002118),
    secondary = Color(0xFF4A635B), secondaryContainer = Color(0xFFCCE8DD), onSecondaryContainer = Color(0xFF06201A),
    tertiary = Color(0xFFB4561E), tertiaryContainer = Color(0xFFFFDBC9), onTertiaryContainer = Color(0xFF351000),
    error = Color(0xFFBA1A1A), errorContainer = Color(0xFFFFDAD6),
    background = Color(0xFFF6F8F7), surface = Color(0xFFF6F8F7), surfaceVariant = Color(0xFFDCE5E0),
    surfaceContainer = Color(0xFFEAF0ED), surfaceContainerHigh = Color(0xFFE4EBE7), surfaceContainerLow = Color(0xFFF0F4F2),
    outline = Color(0xFF6F7975), outlineVariant = Color(0xFFBFC9C4),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF7DD8B8), onPrimary = Color(0xFF003828),
    primaryContainer = Color(0xFF00513D), onPrimaryContainer = Color(0xFF9AF5D3),
    secondary = Color(0xFFB1CCC2), secondaryContainer = Color(0xFF334B44), onSecondaryContainer = Color(0xFFCCE8DD),
    tertiary = Color(0xFFFFB68E), tertiaryContainer = Color(0xFF7A3000), onTertiaryContainer = Color(0xFFFFDBC9),
    error = Color(0xFFFFB4AB), errorContainer = Color(0xFF93000A),
    background = Color(0xFF0F1513), surface = Color(0xFF0F1513), surfaceVariant = Color(0xFF3F4945),
    surfaceContainer = Color(0xFF1B211F), surfaceContainerHigh = Color(0xFF252B29), surfaceContainerLow = Color(0xFF171D1B),
    outline = Color(0xFF89938E), outlineVariant = Color(0xFF3F4945),
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
)

enum class ThemeMode(val label: String) { SYSTEME("Selon le téléphone"), CLAIR("Mode clair"), SOMBRE("Mode sombre") }

@Composable
fun CompilExcelTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) { ThemeMode.SYSTEME -> isSystemInDarkTheme(); ThemeMode.CLAIR -> false; ThemeMode.SOMBRE -> true }
    MaterialTheme(colorScheme = if (dark) Dark else Light, typography = AppTypography, content = content)
}
