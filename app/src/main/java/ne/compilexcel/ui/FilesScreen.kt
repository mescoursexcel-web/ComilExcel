package ne.compilexcel.ui

import android.app.Application
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import ne.compilexcel.data.*
import ne.compilexcel.engine.TypeConverter
import ne.compilexcel.repo

private enum class DateFilter(val label: String, val days: Int?) {
    TOUT("Toutes les dates", null), JOUR("Aujourd'hui", 1), SEMAINE("7 derniers jours", 7), MOIS("30 derniers jours", 30)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FilesScreen(mainVm: MainViewModel, nav: NavHostController) {
    val app = LocalContext.current.applicationContext as Application
    val repo = app.repo
    val files by repo.files.collectAsStateWithLifecycle(emptyList())
    val templates by repo.templates.collectAsStateWithLifecycle(emptyList())
    val importer = rememberImportLauncher(mainVm)
    var query by rememberSaveable { mutableStateOf("") }
    var source by remember { mutableStateOf<FileSource?>(null) }
    var dateFilter by remember { mutableStateOf(DateFilter.TOUT) }
    var selected by remember { mutableStateOf(setOf<Long>()) }
    var confirmDelete by remember { mutableStateOf<List<ImportedFile>?>(null) }
    var renaming by remember { mutableStateOf<ImportedFile?>(null) }

    val visible = remember(files, query, source, dateFilter) {
        val k = TypeConverter.key(query)
        val since = dateFilter.days?.let { System.currentTimeMillis() - it * 86_400_000L }
        files.filter { f ->
            (k.isEmpty() || TypeConverter.key(f.displayName).contains(k)) &&
                (source == null || f.source == source!!.name) &&
                (since == null || f.importedAt >= since)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (selected.isEmpty()) "Fichiers importés" else "${selected.size} sélectionné(s)") },
                navigationIcon = {
                    if (selected.isNotEmpty()) IconButton(onClick = { selected = emptySet() }) { Icon(Icons.Default.Close, "Annuler la sélection") }
                },
                actions = {
                    if (selected.isNotEmpty()) {
                        IconButton(onClick = { selected = visible.map { it.id }.toSet() }) { Icon(Icons.Default.SelectAll, "Tout sélectionner") }
                        IconButton(onClick = { confirmDelete = files.filter { it.id in selected } }) { Icon(Icons.Default.Delete, "Supprimer") }
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { importer.start(null) }, icon = { Icon(Icons.Default.UploadFile, null) }, text = { Text("Importer") })
        },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            SearchField(query, { query = it }, "Rechercher un fichier", Modifier.padding(horizontal = 16.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = source == null, onClick = { source = null }, label = { Text("Toutes sources") })
                FileSource.entries.filter { s -> files.any { it.source == s.name } }.forEach { s ->
                    FilterChip(selected = source == s, onClick = { source = if (source == s) null else s }, label = { Text(s.label) })
                }
            }
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DateFilter.entries.forEach { d -> FilterChip(selected = dateFilter == d, onClick = { dateFilter = d }, label = { Text(d.label) }) }
            }
            if (visible.isEmpty()) {
                EmptyState(Icons.Default.FolderOpen, if (files.isEmpty()) "Aucun fichier importé" else "Aucun résultat",
                    if (files.isEmpty()) "Importez des fichiers .xlsx, .xls ou .csv, ou partagez-les depuis WhatsApp vers CompilExcel." else "Modifiez la recherche ou les filtres.")
            }
            LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.id }) { f ->
                    val isSel = f.id in selected
                    var menu by remember { mutableStateOf(false) }
                    val tpl = templates.firstOrNull { it.id == f.templateId }?.name
                    Card(
                        colors = CardDefaults.cardColors(containerColor = if (isSel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer),
                        modifier = Modifier.fillMaxWidth().combinedClickable(
                            onClick = { if (selected.isNotEmpty()) selected = if (isSel) selected - f.id else selected + f.id else nav.navigate("file/${f.id}") },
                            onLongClick = { selected = selected + f.id },
                        ),
                    ) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            if (selected.isNotEmpty()) Checkbox(checked = isSel, onCheckedChange = { selected = if (it) selected + f.id else selected - f.id })
                            Column(Modifier.weight(1f)) {
                                Text(f.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${FileSource.of(f.source).label} · ${formatDateTime(f.importedAt)} · ${f.rowCount} ligne(s) · ${formatSize(f.sizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(4.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val st = FileStatus.entries.firstOrNull { it.name == f.status } ?: FileStatus.EN_ATTENTE
                                    val (bg, fg) = when (st) {
                                        FileStatus.EN_ATTENTE -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                                        FileStatus.COMPILE -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                                        FileStatus.ERREUR -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.error
                                    }
                                    Tag(st.label, bg, fg)
                                    if (tpl != null) Tag("Modèle : $tpl", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                f.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                            }
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Actions") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text("Consulter") }, leadingIcon = { Icon(Icons.Default.Visibility, null) }, onClick = { menu = false; nav.navigate("file/${f.id}") })
                                    DropdownMenuItem(text = { Text("Renommer") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menu = false; renaming = f })
                                    DropdownMenuItem(text = { Text("Réimporter (nouvelle version)") }, leadingIcon = { Icon(Icons.Default.Refresh, null) }, onClick = { menu = false; importer.start(FileSource.of(f.source)) })
                                    DropdownMenuItem(text = { Text("Supprimer") }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { menu = false; confirmDelete = listOf(f) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    confirmDelete?.let { list ->
        ConfirmDialog(
            title = "Supprimer ${list.size} fichier(s) ?",
            message = "La copie enregistrée dans l'application sera supprimée. Le fichier d'origine sur le téléphone n'est pas touché, et les compilations déjà faites sont conservées.",
            onConfirm = {
                mainVm.run("Suppression…", { repo.deleteFiles(list) }) { selected = emptySet(); mainVm.notify("${list.size} fichier(s) supprimé(s)") }
            },
            onDismiss = { confirmDelete = null },
        )
    }
    renaming?.let { f ->
        TextInputDialog("Renommer le fichier", f.displayName.substringBeforeLast('.'), "Nouveau nom", onConfirm = { n ->
            mainVm.run("Renommage…", { repo.renameFile(f, n) }) { mainVm.notify("Fichier renommé") }
        }, onDismiss = { renaming = null })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileViewScreen(mainVm: MainViewModel, nav: NavHostController, id: Long) {
    val app = LocalContext.current.applicationContext as Application
    var file by remember { mutableStateOf<ImportedFile?>(null) }
    var table by remember { mutableStateOf<ViewTable?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(id) {
        try {
            val f = app.repo.file(id) ?: run { error = "Fichier introuvable"; return@LaunchedEffect }
            file = f
            table = app.repo.sourceView(f)
        } catch (e: Exception) { error = e.message ?: "Lecture impossible" }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(file?.displayName ?: "Fichier", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when {
                error != null -> EmptyState(Icons.Default.ErrorOutline, "Lecture impossible", error!!)
                table == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> DataTable(table!!.headers, table!!.rows, Modifier.fillMaxSize())
            }
        }
    }
}
