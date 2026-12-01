package ne.compilexcel.ui

import android.app.Application
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import ne.compilexcel.MainViewModel
import ne.compilexcel.data.MappingEntity
import ne.compilexcel.data.TemplateEntity
import ne.compilexcel.engine.ColumnDef
import ne.compilexcel.engine.ColumnType
import ne.compilexcel.engine.AutoFill
import ne.compilexcel.data.Repository
import ne.compilexcel.engine.TypeConverter
import ne.compilexcel.repo
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesScreen(mainVm: MainViewModel, nav: NavHostController) {
    val app = LocalContext.current.applicationContext as Application
    val repo = app.repo
    val templates by repo.templates.collectAsStateWithLifecycle(emptyList())
    val importTemplate = rememberTemplateImportLauncher(mainVm, nav)
    var query by rememberSaveable { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<TemplateEntity?>(null) }
    var toRename by remember { mutableStateOf<TemplateEntity?>(null) }
    val visible = templates.filter { query.isBlank() || TypeConverter.key(it.name).contains(TypeConverter.key(query)) }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text("Modèles") })
        },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { mainVm.templateDraft = null; nav.navigate("template/0") }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Créer un modèle", maxLines = 1)
                }
                FilledTonalButton(onClick = importTemplate, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.FileOpen, null); Spacer(Modifier.width(6.dp)); Text("Depuis un fichier Excel", maxLines = 2)
                }
            }
            SearchField(query, { query = it }, "Rechercher un modèle", Modifier.padding(horizontal = 16.dp))
            if (visible.isEmpty()) EmptyState(
                Icons.Default.ViewColumn, if (templates.isEmpty()) "Aucun modèle" else "Aucun résultat",
                "Un modèle décrit les colonnes du fichier compilé et le type de chacune. Créez-le colonne par colonne, ou à partir des en-têtes d'un fichier Excel existant.",
            )
            LazyColumn(contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.id }) { t ->
                    var menu by remember { mutableStateOf(false) }
                    val cols = remember(t.columnsJson) { t.columns }
                    Card(onClick = { nav.navigate("template/${t.id}") }, modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(t.name, style = MaterialTheme.typography.titleMedium)
                                Text("${cols.size} colonne(s) · modifié le ${formatDateTime(t.updatedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(cols.joinToString(" · ") { it.name }, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Box {
                                IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Actions") }
                                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                    DropdownMenuItem(text = { Text("Modifier") }, leadingIcon = { Icon(Icons.Default.Edit, null) }, onClick = { menu = false; nav.navigate("template/${t.id}") })
                                    DropdownMenuItem(text = { Text("Renommer") }, leadingIcon = { Icon(Icons.Default.TextFields, null) }, onClick = { menu = false; toRename = t })
                                    DropdownMenuItem(text = { Text("Dupliquer") }, leadingIcon = { Icon(Icons.Default.ContentCopy, null) }, onClick = {
                                        menu = false
                                        mainVm.run("Duplication…", { repo.duplicateTemplate(t) }) { mainVm.notify("Modèle dupliqué") }
                                    })
                                    DropdownMenuItem(text = { Text("Supprimer") }, leadingIcon = { Icon(Icons.Default.Delete, null) }, onClick = { menu = false; toDelete = t })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    toDelete?.let { t ->
        ConfirmDialog(
            "Supprimer le modèle « ${t.name} » ?",
            "Ses correspondances mémorisées seront aussi supprimées. Les fichiers importés et les compilations déjà effectuées sont conservés.",
            onConfirm = { mainVm.run("Suppression…", { repo.deleteTemplate(t) }) { mainVm.notify("Modèle supprimé") } },
            onDismiss = { toDelete = null },
        )
    }
    toRename?.let { t ->
        TextInputDialog("Renommer le modèle", t.name, "Nom du modèle", onConfirm = { n ->
            mainVm.run("Enregistrement…", { repo.saveTemplate(t.id, n, t.columns) }) { mainVm.notify("Modèle renommé") }
        }, onDismiss = { toRename = null })
    }
}

/** Colonne en cours d'édition ; [original] garde l'ancien nom pour mettre à jour les correspondances. */
private data class EditCol(
    val key: String = UUID.randomUUID().toString(),
    val original: String? = null,
    val name: String = "",
    val type: ColumnType = ColumnType.TEXTE,
    val required: Boolean = false,
    val duplicateKey: Boolean = false,
    val listValues: String = "",
    val auto: AutoFill = AutoFill.AUCUN,
    val autoFrom: String? = null,
    val useEstablishments: Boolean = false,
) {
    fun toDef() = ColumnDef(
        name.trim(), type, required, duplicateKey,
        if (type != ColumnType.LISTE || useEstablishments) emptyList()
        // Une valeur par ligne ; « Mathématiques = Maths, Math » déclare des équivalences.
        else if ('\n' in listValues || '=' in listValues) listValues.split('\n', ';').map { it.trim() }.filter { it.isNotEmpty() }
        else listValues.split(',').map { it.trim() }.filter { it.isNotEmpty() },
        auto = auto, autoFrom = if (auto.needsSource) autoFrom else null,
        listRef = if (type == ColumnType.LISTE && useEstablishments) Repository.REF_ETABLISSEMENTS else null,
    )

    companion object {
        fun of(c: ColumnDef, keepOriginal: Boolean) = EditCol(
            original = if (keepOriginal) c.name else null, name = c.name, type = c.type, required = c.required, duplicateKey = c.duplicateKey,
            listValues = c.listValues.joinToString("\n"), auto = c.auto, autoFrom = c.autoFrom,
            useEstablishments = c.listRef == Repository.REF_ETABLISSEMENTS,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplateEditorScreen(mainVm: MainViewModel, nav: NavHostController, id: Long) {
    val app = LocalContext.current.applicationContext as Application
    val repo = app.repo
    var name by rememberSaveable { mutableStateOf("") }
    val cols = remember { mutableStateListOf<EditCol>() }
    var loaded by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf<Pair<List<String>, List<List<String>>>?>(null) }
    var confirmRemove by remember { mutableStateOf<EditCol?>(null) }
    var mappingToDelete by remember { mutableStateOf<MappingEntity?>(null) }
    val mappingFlow = remember(id) { if (id > 0) repo.mappings(id) else kotlinx.coroutines.flow.flowOf(emptyList()) }
    val mappings by mappingFlow.collectAsStateWithLifecycle(emptyList())

    LaunchedEffect(id) {
        if (loaded) return@LaunchedEffect
        if (id > 0) {
            repo.template(id)?.let { t ->
                name = t.name
                cols.addAll(t.columns.map { EditCol.of(it, keepOriginal = true) })
            }
        } else {
            mainVm.templateDraft?.let { (n, c) ->
                name = n
                cols.addAll(c.map { EditCol.of(it, keepOriginal = false) })
                preview = mainVm.templateDraftPreview
                mainVm.templateDraft = null
                mainVm.templateDraftPreview = null
            }
            if (cols.isEmpty()) cols.add(EditCol())
        }
        loaded = true
    }

    // Lecture des en-têtes d'un fichier Excel choisi (le fichier n'est pas modifié)
    val pickExcel = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) mainVm.run("Lecture de la structure du fichier…", { repo.readExternal(uri) }) { (fileName, table) ->
            if (name.isBlank()) name = fileName.substringBeforeLast('.')
            cols.clear()
            cols.addAll(ne.compilexcel.engine.Compiler.templateFromTable(table).map { EditCol.of(it, keepOriginal = false) })
            preview = table.headers to table.rows.take(5).map { r -> table.headers.indices.map { table.cell(r, it).display() } }
            mainVm.notify("${table.headers.size} colonne(s) détectée(s) : vérifiez les types puis enregistrez")
        }
    }

    fun validate(): String? {
        if (name.isBlank()) return "Donnez un nom au modèle"
        if (cols.isEmpty()) return "Ajoutez au moins une colonne"
        if (cols.any { it.name.isBlank() }) return "Toutes les colonnes doivent avoir un nom"
        val dup = cols.groupBy { TypeConverter.key(it.name) }.filter { it.value.size > 1 }.keys.firstOrNull()
        if (dup != null) return "Deux colonnes portent le même nom : « $dup »"
        if (cols.any { it.type == ColumnType.LISTE && !it.useEstablishments && it.auto != AutoFill.STATUT_ETABLISSEMENT && it.toDef().listValues.isEmpty() }) return "Indiquez les valeurs des listes déroulantes"
        if (cols.any { it.auto.needsSource && cols.none { o -> o.key != it.key && o.name == it.autoFrom } }) return "Choisissez la colonne servant au remplissage automatique"
        return null
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (id > 0) "Modifier le modèle" else "Nouveau modèle") },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
                actions = {
                    TextButton(onClick = {
                        val err = validate()
                        if (err != null) mainVm.notify(err)
                        else {
                            val defs = cols.map { it.toDef() }
                            val renames = cols.filter { it.original != null && it.original != it.name.trim() }.associate { it.original!! to it.name.trim() }
                            mainVm.run("Enregistrement du modèle…", { repo.saveTemplate(id, name, defs, renames) }) {
                                mainVm.notify("Modèle « ${name.trim()} » enregistré")
                                nav.popBackStack()
                            }
                        }
                    }) { Icon(Icons.Default.Save, null); Spacer(Modifier.width(6.dp)); Text("Enregistrer") }
                },
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                OutlinedTextField(name, { name = it }, label = { Text("Nom du modèle") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            if (id == 0L && preview == null) item {
                OutlinedButton(onClick = { pickExcel.launch(EXCEL_MIME) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.FileOpen, null); Spacer(Modifier.width(6.dp)); Text("Remplir à partir d'un fichier Excel")
                }
            }
            preview?.let { (headers, rows) ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                        Column(Modifier.padding(12.dp)) {
                            Text("Aperçu du fichier importé", style = MaterialTheme.typography.titleMedium)
                            Text("Structure détectée : ${headers.size} colonne(s). Les types proposés ci-dessous sont modifiables. Le fichier d'origine n'a pas été modifié.", style = MaterialTheme.typography.bodySmall)
                            Spacer(Modifier.height(8.dp))
                            Column(Modifier.horizontalScroll(rememberScrollState())) {
                                Row { headers.forEach { Text(it, Modifier.width(130.dp).padding(4.dp), fontWeight = FontWeight.Bold, maxLines = 2) } }
                                rows.forEach { r -> Row { r.forEach { Text(it, Modifier.width(130.dp).padding(4.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall) } } }
                            }
                        }
                    }
                }
            }
            item { Text("Colonnes (${cols.size})", style = MaterialTheme.typography.titleMedium) }
            itemsIndexed(cols, key = { _, c -> c.key }) { i, c ->
                ColumnEditor(
                    index = i, col = c, count = cols.size, others = cols.filter { it.key != c.key }.map { it.name }.filter { it.isNotBlank() },
                    onChange = { cols[i] = it },
                    onMove = { delta -> val j = i + delta; if (j in cols.indices) { val tmp = cols[j]; cols[j] = cols[i]; cols[i] = tmp } },
                    onRemove = { confirmRemove = c },
                )
            }
            item {
                OutlinedButton(onClick = { cols.add(EditCol()) }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Add, null); Spacer(Modifier.width(6.dp)); Text("Ajouter une colonne")
                }
            }
            if (id > 0) {
                item {
                    Spacer(Modifier.height(8.dp))
                    Text("Correspondances mémorisées", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (mappings.isEmpty()) "Aucune pour l'instant. Elles sont enregistrées quand vous validez une compilation."
                        else "Proposées automatiquement lors des prochaines compilations avec ce modèle.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                items(mappings, key = { it.id }) { m ->
                    ListItem(
                        headlineContent = { Text("« ${m.sourceHeader} » → ${m.targetColumn}") },
                        supportingContent = { Text("Mémorisée le ${formatDateTime(m.updatedAt)}") },
                        trailingContent = { IconButton(onClick = { mappingToDelete = m }) { Icon(Icons.Default.Delete, "Supprimer la correspondance") } },
                    )
                }
            }
            item { Spacer(Modifier.height(40.dp)) }
        }
    }
    confirmRemove?.let { c ->
        ConfirmDialog("Supprimer la colonne « ${c.name.ifBlank { "sans nom" }} » ?", "Elle sera retirée du modèle à l'enregistrement.",
            onConfirm = { cols.removeAll { it.key == c.key } }, onDismiss = { confirmRemove = null })
    }
    mappingToDelete?.let { m ->
        ConfirmDialog("Supprimer cette correspondance ?", "« ${m.sourceHeader} » ne sera plus associé automatiquement à « ${m.targetColumn} ».",
            onConfirm = { mainVm.run("Suppression…", { repo.deleteMapping(m.id) }) { mainVm.notify("Correspondance supprimée") } },
            onDismiss = { mappingToDelete = null })
    }
}

@Composable
private fun ColumnEditor(index: Int, col: EditCol, count: Int, others: List<String>, onChange: (EditCol) -> Unit, onMove: (Int) -> Unit, onRemove: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(28.dp))
                OutlinedTextField(col.name, { onChange(col.copy(name = it)) }, label = { Text("Nom de la colonne") }, singleLine = true, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            SelectBox("Type de données", ColumnType.entries, col.type, { it.label }, { onChange(col.copy(type = it)) })
            if (col.type == ColumnType.LISTE) Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(col.useEstablishments, { onChange(col.copy(useEstablishments = it)) })
                Text("Utiliser la liste des établissements (avec leurs abréviations)", style = MaterialTheme.typography.bodyMedium)
            }
            if (col.type == ColumnType.LISTE && !col.useEstablishments && col.auto != AutoFill.STATUT_ETABLISSEMENT) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    col.listValues, { onChange(col.copy(listValues = it)) },
                    label = { Text("Valeurs autorisées, une par ligne") },
                    supportingText = { Text("Équivalences : « Mathématiques = Maths, Math ». Les variantes sont remplacées par la première forme. Accents, tirets et espaces sont ignorés (HG = H-G).") },
                    minLines = 3, modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(8.dp))
            SelectBox("Remplissage automatique (si la cellule est vide)", AutoFill.entries, col.auto, { it.label }, { onChange(col.copy(auto = it, autoFrom = col.autoFrom ?: others.firstOrNull())) })
            if (col.auto.needsSource) {
                Spacer(Modifier.height(6.dp))
                SelectBox(
                    when (col.auto) {
                        AutoFill.STATUT_AGENT -> "Colonne du matricule"
                        AutoFill.STATUT_ETABLISSEMENT -> "Colonne de l'établissement"
                        else -> "Colonne du nom (avec Mme, M.…)"
                    },
                    others, col.autoFrom?.takeIf { it in others }, { it }, { onChange(col.copy(autoFrom = it)) },
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Checkbox(col.required, { onChange(col.copy(required = it)) }); Text("Obligatoire", style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.width(8.dp))
                Checkbox(col.duplicateKey, { onChange(col.copy(duplicateKey = it)) }); Text("Critère de doublon", style = MaterialTheme.typography.bodyMedium)
            }
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = { onMove(-1) }, enabled = index > 0) { Icon(Icons.Default.ArrowUpward, "Monter") }
                IconButton(onClick = { onMove(1) }, enabled = index < count - 1) { Icon(Icons.Default.ArrowDownward, "Descendre") }
                IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, "Supprimer la colonne", tint = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
