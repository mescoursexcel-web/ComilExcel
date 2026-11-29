package ne.compilexcel.ui

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import ne.compilexcel.MainViewModel
import ne.compilexcel.data.CompilationEntity
import ne.compilexcel.data.Repository
import ne.compilexcel.data.ViewTable
import ne.compilexcel.engine.TypeConverter
import ne.compilexcel.repo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(mainVm: MainViewModel, nav: NavHostController) {
    val app = LocalContext.current.applicationContext as Application
    val list by app.repo.compilations.collectAsStateWithLifecycle(emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<CompilationEntity?>(null) }
    val visible = list.filter { query.isBlank() || TypeConverter.key(it.name + " " + it.templateName).contains(TypeConverter.key(query)) }

    Scaffold(topBar = { TopAppBar(title = { Text("Résultats") }) }, contentWindowInsets = WindowInsets(0)) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            SearchField(query, { query = it }, "Rechercher une compilation", Modifier.padding(horizontal = 16.dp))
            if (visible.isEmpty()) EmptyState(Icons.Default.TableChart, "Aucune compilation", "Les compilations enregistrées apparaîtront ici.")
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.id }) { c ->
                    Card(onClick = { nav.navigate("result/${c.id}") }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Modèle : ${c.templateName} · version ${c.version}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${c.fileCount} fichier(s) · ${c.rowCount} ligne(s) · ${c.duplicateCount} doublon(s) · ${c.anomalyCount} anomalie(s)",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(formatDateTime(c.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            }
                            IconButton(onClick = { toDelete = c }) { Icon(Icons.Default.Delete, "Supprimer") }
                        }
                    }
                }
            }
        }
    }
    toDelete?.let { c ->
        ConfirmDialog("Supprimer « ${c.name} » ?", "Le tableau compilé et son rapport d'anomalies seront supprimés de l'application. Les fichiers sources ne sont pas touchés.",
            onConfirm = { mainVm.run("Suppression…", { app.repo.deleteCompilation(c) }) { mainVm.notify("Compilation supprimée") } },
            onDismiss = { toDelete = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultDetailScreen(mainVm: MainViewModel, nav: NavHostController, id: Long) {
    val app = LocalContext.current.applicationContext as Application
    val repo = app.repo
    var comp by remember { mutableStateOf<CompilationEntity?>(null) }
    var data by remember { mutableStateOf<ViewTable?>(null) }
    var anomalies by remember { mutableStateOf<ViewTable?>(null) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var exportMenu by remember { mutableStateOf(false) }
    var pendingKind by remember { mutableStateOf(Repository.ExportKind.XLSX) }

    LaunchedEffect(id) {
        try {
            val c = repo.compilation(id) ?: return@LaunchedEffect
            comp = c
            data = repo.compiledTable(c)
            anomalies = repo.anomalyTable(c)
        } catch (e: Exception) { mainVm.notify("Lecture impossible : ${e.message}") }
    }

    val onCreated: (android.net.Uri?) -> Unit = { uri ->
        val c = comp
        if (uri != null && c != null) mainVm.run("Exportation…", { repo.export(c, pendingKind, uri) }) { mainVm.notify("Fichier exporté") }
    }
    val xlsxSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), onCreated)
    val csvSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv"), onCreated)

    fun baseName(c: CompilationEntity) = c.name.replace(Regex("[\\\\/:*?\"<>|]"), " ").trim()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(comp?.name ?: "Résultat", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
                actions = {
                    Box {
                        IconButton(onClick = { exportMenu = true }, enabled = comp != null) { Icon(Icons.Default.Download, "Exporter") }
                        DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                            val c = comp
                            DropdownMenuItem(text = { Text("Exporter en Excel (.xlsx)") }, leadingIcon = { Icon(Icons.Default.GridOn, null) }, onClick = {
                                exportMenu = false; pendingKind = Repository.ExportKind.XLSX; if (c != null) xlsxSaver.launch(baseName(c) + ".xlsx")
                            })
                            DropdownMenuItem(text = { Text("Exporter en CSV (.csv)") }, leadingIcon = { Icon(Icons.Default.Description, null) }, onClick = {
                                exportMenu = false; pendingKind = Repository.ExportKind.CSV; if (c != null) csvSaver.launch(baseName(c) + ".csv")
                            })
                            DropdownMenuItem(text = { Text("Exporter le rapport d'anomalies") }, leadingIcon = { Icon(Icons.Default.ReportProblem, null) }, onClick = {
                                exportMenu = false; pendingKind = Repository.ExportKind.ANOMALIES; if (c != null) xlsxSaver.launch(baseName(c) + " - anomalies.xlsx")
                            })
                        }
                    }
                },
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            comp?.let { c ->
                Text(
                    "${c.templateName} · ${c.fileCount} fichier(s) · ${c.rowCount} ligne(s) · ${c.duplicateCount} doublon(s) · v${c.version} · ${formatDateTime(c.createdAt)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            TabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Données") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Anomalies (${comp?.anomalyCount ?: 0})") })
            }
            val t = if (tab == 0) data else anomalies
            Box(Modifier.fillMaxSize()) {
                if (t == null) CircularProgressIndicator(Modifier.align(Alignment.Center))
                else if (t.rows.isEmpty()) EmptyState(Icons.Default.CheckCircle, if (tab == 0) "Tableau vide" else "Aucune anomalie", "")
                else DataTable(t.headers, t.rows, Modifier.fillMaxSize())
            }
        }
    }
}
