package ne.compilexcel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import ne.compilexcel.data.AppDatabase
import ne.compilexcel.data.FileSource
import ne.compilexcel.data.Repository
import ne.compilexcel.engine.ColumnDef
import ne.compilexcel.ui.*

class CompilExcelApp : Application() {
    lateinit var repo: Repository; private set
    override fun onCreate() {
        super.onCreate()
        repo = Repository(this, AppDatabase.create(this))
        runCatching { ne.compilexcel.data.FolderWatchWorker.schedule(this) }
    }
}

val Application.repo: Repository get() = (this as CompilExcelApp).repo

/** État partagé par tous les écrans : notifications, travaux en cours, fichiers reçus par partage. */
class MainViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("reglages", Context.MODE_PRIVATE)
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages = _messages.asSharedFlow()

    var busy by mutableStateOf<String?>(null); private set
    var themeMode by mutableStateOf(ThemeMode.entries.getOrElse(prefs.getInt("theme", 0)) { ThemeMode.SYSTEME }); private set
    var pendingShare by mutableStateOf<List<Uri>>(emptyList()); private set
    var pendingSource by mutableStateOf(FileSource.AUTRE); private set

    /** Compilation à compléter (compilation incrémentale), transmise à l'écran Compiler. */
    var incrementalBase by mutableStateOf<Long?>(null)

    /** Modèle pré-rempli par l'import d'un fichier Excel, en attente d'enregistrement. */
    var templateDraft by mutableStateOf<Pair<String, List<ColumnDef>>?>(null)
    var templateDraftPreview by mutableStateOf<Pair<List<String>, List<List<String>>>?>(null)

    fun notify(msg: String) { _messages.tryEmit(msg) }

    fun setTheme(m: ThemeMode) { themeMode = m; prefs.edit().putInt("theme", m.ordinal).apply() }

    fun receiveShare(uris: List<Uri>, source: FileSource) { pendingShare = uris; pendingSource = source }
    fun clearShare() { pendingShare = emptyList() }

    fun import(uris: List<Uri>, source: FileSource, then: () -> Unit = {}) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            busy = "Importation de ${uris.size} fichier(s)…"
            try {
                val r = getApplication<Application>().repo.importUris(uris, source)
                notify(r.summary())
                r.errors.firstOrNull()?.let { notify(it) }
                then()
            } catch (e: Exception) {
                notify("Erreur d'importation : ${e.message}")
            } finally { busy = null }
        }
    }

    fun <T> run(label: String, block: suspend () -> T, onDone: (T) -> Unit = {}) {
        viewModelScope.launch {
            busy = label
            try { onDone(block()) } catch (e: Exception) { notify(e.message ?: "Erreur inattendue") } finally { busy = null }
        }
    }
}

class MainActivity : ComponentActivity() {
    private val mainVm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            CompilExcelTheme(mainVm.themeMode) { AppRoot(mainVm) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Fichiers partagés depuis WhatsApp, Telegram, Gmail, Bluetooth, un gestionnaire de fichiers… */
    private fun handleIntent(intent: Intent?) {
        intent ?: return
        val uris: List<Uri> = when (intent.action) {
            Intent.ACTION_SEND -> listOfNotNull(
                if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableExtra(Intent.EXTRA_STREAM)
            )
            Intent.ACTION_SEND_MULTIPLE ->
                (if (Build.VERSION.SDK_INT >= 33) intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                else @Suppress("DEPRECATION") intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)) ?: emptyList()
            Intent.ACTION_VIEW -> listOfNotNull(intent.data)
            else -> emptyList()
        }
        if (uris.isEmpty()) return
        val referrer = ActivityCompat.getReferrer(this)?.host
        mainVm.receiveShare(uris, FileSource.fromPackage(referrer ?: callingPackage))
    }
}

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val TABS = listOf(
    Tab("dashboard", "Accueil", Icons.Default.Dashboard),
    Tab("files", "Fichiers", Icons.Default.FolderOpen),
    Tab("templates", "Modèles", Icons.Default.ViewColumn),
    Tab("compile", "Compiler", Icons.Default.PlayCircle),
    Tab("results", "Résultats", Icons.Default.TableChart),
)

@Composable
fun AppRoot(mainVm: MainViewModel) {
    val nav = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) { mainVm.messages.collect { snackbar.showSnackbar(it, withDismissAction = true) } }
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            NavigationBar {
                TABS.forEach { t ->
                    NavigationBarItem(
                        selected = route == t.route,
                        onClick = { nav.goTab(t.route) },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label, maxLines = 1) },
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.padding(padding).consumeWindowInsets(padding)) {
            NavHost(nav, startDestination = "dashboard") {
                composable("dashboard") { DashboardScreen(mainVm, nav) }
                composable("files") { FilesScreen(mainVm, nav) }
                composable("file/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                    FileViewScreen(mainVm, nav, it.arguments?.getLong("id") ?: 0)
                }
                composable("templates") { TemplatesScreen(mainVm, nav) }
                composable("template/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                    TemplateEditorScreen(mainVm, nav, it.arguments?.getLong("id") ?: 0)
                }
                composable("compile") { CompileScreen(mainVm, nav) }
                composable("establishments") { EstablishmentsScreen(mainVm, nav) }
                composable("history") { HistoryScreen(nav) }
                composable("settings") { SettingsScreen(mainVm, nav) }
                composable("results") { ResultsScreen(mainVm, nav) }
                composable("result/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) {
                    ResultDetailScreen(mainVm, nav, it.arguments?.getLong("id") ?: 0)
                }
            }
            mainVm.busy?.let { label ->
                Surface(tonalElevation = 6.dp, shadowElevation = 6.dp, modifier = Modifier.align(androidx.compose.ui.Alignment.TopCenter).fillMaxWidth()) {
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }

    if (mainVm.pendingShare.isNotEmpty()) {
        SourcePickerDialog(
            title = "Importer ${mainVm.pendingShare.size} fichier(s) reçu(s)",
            initial = mainVm.pendingSource,
            onConfirm = { src ->
                val uris = mainVm.pendingShare
                mainVm.clearShare()
                mainVm.import(uris, src) { nav.goTab("files") }
            },
            onDismiss = { mainVm.clearShare() },
        )
    }
}

fun NavHostController.goTab(route: String) = navigate(route) {
    popUpTo("dashboard") { saveState = true }
    launchSingleTop = true
    restoreState = true
}

/** Choix de la provenance des fichiers à importer. */
@Composable
fun SourcePickerDialog(title: String, initial: FileSource, onConfirm: (FileSource) -> Unit, onDismiss: () -> Unit) {
    var source by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                Text("Provenance des fichiers", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                FileSource.entries.forEach { s ->
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        RadioButton(selected = source == s, onClick = { source = s })
                        Text(s.label)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(source) }) { Text("Importer") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}
