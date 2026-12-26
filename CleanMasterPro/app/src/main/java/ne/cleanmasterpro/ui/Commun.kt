package ne.cleanmasterpro.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.storage.StorageManager
import android.provider.Settings
import android.text.format.Formatter
import android.webkit.MimeTypeMap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import ne.cleanmasterpro.core.extension
import ne.cleanmasterpro.data.Theme
import java.io.File
import java.text.DateFormat
import java.util.Date
import android.Manifest

val Bleu = Color(0xFF2F6BFF)
val Violet = Color(0xFF7C4DFF)

@Composable
fun ThemeApp(theme: Theme, contenu: @Composable () -> Unit) {
    val sombre = when (theme) {
        Theme.SYSTEME -> isSystemInDarkTheme()
        Theme.CLAIR -> false
        Theme.SOMBRE -> true
    }
    val couleurs = if (sombre) darkColorScheme(
        primary = Color(0xFF9DB8FF), secondary = Color(0xFFB9A2FF),
        background = Color(0xFF121218), surface = Color(0xFF121218),
        surfaceContainer = Color(0xFF1A1A23), surfaceContainerHighest = Color(0xFF23232F),
        primaryContainer = Color(0xFF26346B), secondaryContainer = Color(0xFF352A66)
    ) else lightColorScheme(
        primary = Bleu, secondary = Violet,
        background = Color(0xFFF6F7FC), surface = Color(0xFFF6F7FC),
        surfaceContainer = Color.White, surfaceContainerHighest = Color.White,
        primaryContainer = Color(0xFFDDE6FF), secondaryContainer = Color(0xFFE9E0FF)
    )
    MaterialTheme(colorScheme = couleurs, content = contenu)
}

@Composable
fun Carte(modifier: Modifier = Modifier, contenu: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = contenu)
    }
}

@Composable
fun taille(octets: Long): String = Formatter.formatFileSize(LocalContext.current, octets)

fun date(ms: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))

fun lancer(c: Context, intent: Intent) {
    try {
        c.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(c, "Aucune application ne peut ouvrir ceci sur ce téléphone", Toast.LENGTH_LONG).show()
    } catch (_: SecurityException) {
        Toast.makeText(c, "Android refuse cette action sur ce téléphone", Toast.LENGTH_LONG).show()
    }
}

fun partager(c: Context, chemin: String, voir: Boolean) {
    val uri = try {
        FileProvider.getUriForFile(c, "${c.packageName}.fichiers", File(chemin))
    } catch (_: IllegalArgumentException) {
        return
    }
    val type = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension(chemin)) ?: "*/*"
    val intent = if (voir) Intent(Intent.ACTION_VIEW).setDataAndType(uri, type)
    else Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri)
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    lancer(c, if (voir) intent else Intent.createChooser(intent, "Partager"))
}

/** Boîte de dialogue officielle d'Android pour vider les caches des autres applications. */
@Composable
fun outilCaches(apres: () -> Unit): () -> Unit {
    val c = LocalContext.current
    // Android exige un « démarrage pour résultat » pour identifier l'application demandeuse.
    val retour = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { apres() }
    return {
        try {
            retour.launch(
                Intent(
                    if (Build.VERSION.SDK_INT >= 30) StorageManager.ACTION_CLEAR_APP_CACHE
                    else Settings.ACTION_INTERNAL_STORAGE_SETTINGS
                )
            )
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(c, "Outil indisponible sur ce téléphone", Toast.LENGTH_LONG).show()
        }
    }
}

@Composable
fun demandeurAcces(apres: () -> Unit): () -> Unit {
    val c = LocalContext.current
    val permissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { apres() }
    return {
        if (Build.VERSION.SDK_INT >= 30) {
            lancer(c, Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${c.packageName}")))
        } else {
            permissions.launch(
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            )
        }
    }
}
