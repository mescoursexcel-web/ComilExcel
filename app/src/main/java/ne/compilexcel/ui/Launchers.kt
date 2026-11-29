package ne.compilexcel.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.navigation.NavHostController
import ne.compilexcel.MainViewModel
import ne.compilexcel.SourcePickerDialog
import ne.compilexcel.data.FileSource
import ne.compilexcel.engine.Compiler
import ne.compilexcel.repo

val EXCEL_MIME = arrayOf(
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.ms-excel",
    "text/csv", "text/comma-separated-values", "text/plain",
    "application/octet-stream",
)

/** Dossier où WhatsApp range les documents reçus (Android 11 et plus). */
private val WHATSAPP_DOCS: Uri = DocumentsContract.buildDocumentUri(
    "com.android.externalstorage.documents",
    "primary:Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents",
)

/** Sélection multiple via le sélecteur Android (Storage Access Framework), avec dossier de départ facultatif. */
private class PickExcelFiles : ActivityResultContracts.OpenMultipleDocuments() {
    var initialUri: Uri? = null
    override fun createIntent(context: Context, input: Array<String>): Intent =
        super.createIntent(context, input).apply {
            initialUri?.let { putExtra(DocumentsContract.EXTRA_INITIAL_URI, it) }
        }
}

class ImportLauncher(val start: (FileSource?) -> Unit)

/**
 * Importer des fichiers : choix de la provenance, puis sélecteur Android multi-sélection.
 * Passer une provenance la présélectionne (ex. WhatsApp ouvre directement le dossier des documents WhatsApp).
 */
@Composable
fun rememberImportLauncher(mainVm: MainViewModel, onDone: () -> Unit = {}): ImportLauncher {
    var askSource by remember { mutableStateOf<FileSource?>(null) }
    var chosen by remember { mutableStateOf(FileSource.AUTRE) }
    val contract = remember { PickExcelFiles() }
    val picker = rememberLauncherForActivityResult(contract) { uris ->
        if (uris.isNotEmpty()) mainVm.import(uris, chosen, onDone)
    }
    askSource?.let { initial ->
        SourcePickerDialog(
            title = "Importer des fichiers Excel",
            initial = initial,
            onConfirm = { src ->
                askSource = null
                chosen = src
                contract.initialUri = if (src == FileSource.WHATSAPP) WHATSAPP_DOCS else null
                picker.launch(EXCEL_MIME)
            },
            onDismiss = { askSource = null },
        )
    }
    return remember { ImportLauncher { askSource = it ?: FileSource.INTERNE } }
}

/** Importer un modèle à partir d'un fichier Excel existant (lecture seule) puis ouvrir l'éditeur. */
@Composable
fun rememberTemplateImportLauncher(mainVm: MainViewModel, nav: NavHostController): () -> Unit {
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext as android.app.Application
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) mainVm.run("Lecture de la structure du fichier…", { app.repo.readExternal(uri) }) { (name, table) ->
            mainVm.templateDraft = name.substringBeforeLast('.') to Compiler.templateFromTable(table)
            mainVm.templateDraftPreview = table.headers to table.rows.take(5).map { r -> table.headers.indices.map { table.cell(r, it).display() } }
            nav.navigate("template/0")
        }
    }
    return { picker.launch(EXCEL_MIME) }
}
