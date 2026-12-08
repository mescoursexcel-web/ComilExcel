package ne.compilexcel.ui

import android.app.Application
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import ne.compilexcel.MainViewModel
import ne.compilexcel.data.CompilationEntity
import ne.compilexcel.data.Repository
import ne.compilexcel.data.ViewTable
import ne.compilexcel.engine.*
import ne.compilexcel.repo

/** État de l'écran d'un résultat : données typées, modifications en attente, statistiques, suivi. */
class ResultViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo
    var comp by mutableStateOf<CompilationEntity?>(null); private set
    var cols by mutableStateOf<List<ColumnDef>>(emptyList()); private set
    var rows by mutableStateOf<List<List<TypedValue>>?>(null); private set
    var anomalies by mutableStateOf<ViewTable?>(null); private set
    var establishments by mutableStateOf<List<String>>(emptyList()); private set
    var statuses by mutableStateOf<Map<String, String>>(emptyMap()); private set
    var edits by mutableIntStateOf(0); private set
    var error by mutableStateOf<String?>(null); private set
    private var loadedId = -1L

    fun load(id: Long, force: Boolean = false) {
        if (id == loadedId && !force) return
        loadedId = id
        viewModelScope.launch {
            try {
                val c = repo.compilation(id) ?: run { error = "Compilation introuvable"; return@launch }
                comp = c
                cols = repo.resolveColumns(repo.columnsOf(c))
                rows = repo.compiledRows(c)
                anomalies = repo.anomalyTable(c)
                establishments = repo.establishmentEntries()
                statuses = repo.establishmentStatuses()
                edits = 0
            } catch (e: Exception) { error = e.message ?: "Lecture impossible" }
        }
    }

    /** Modifie une cellule ; la valeur est convertie selon le type de la colonne. Renvoie un avertissement éventuel. */
    fun editCell(row: Int, col: Int, text: String): String? {
        val r = rows ?: return null
        val conv = TypeConverter.convert(if (text.isBlank()) RawValue.Empty else RawValue.Text(text), cols[col])
        rows = r.toMutableList().also { list -> list[row] = list[row].toMutableList().also { it[col] = conv.value } }
        edits++
        return conv.kind?.let { "${it.label} : ${conv.message ?: ""}".trim() }
    }

    fun deleteRow(row: Int) {
        val r = rows ?: return
        rows = r.toMutableList().also { it.removeAt(row) }
        edits++
    }

    fun discardEdits() { comp?.let { load(it.id, force = true) } }

    fun saveEdits(onSaved: (Long) -> Unit) {
        val c = comp ?: return
        val r = rows ?: return
        val n = edits
        viewModelScope.launch {
            // Renumérotation de la colonne N° si des lignes ont été supprimées
            val ci = cols.indices.filter { Compiler.isOrderColumn(cols[it]) }
            val final = if (ci.isEmpty()) r else r.mapIndexed { i, v -> v.toMutableList().also { l -> ci.forEach { l[it] = TypedValue.Number(i + 1.0) } } }
            val id = repo.saveEdited(c, final, "Modification manuelle ($n changement(s))")
            onSaved(id)
        }
    }
}

private val TABS = listOf("Données", "Anomalies", "Statistiques", "Suivi des envois", "Versions")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultDetailScreen(mainVm: MainViewModel, nav: NavHostController, id: Long) {
    val app = LocalContext.current.applicationContext as Application
    val repo = app.repo
    val context = LocalContext.current
    val vm: ResultViewModel = viewModel()
    LaunchedEffect(id) { vm.load(id) }
    val comp = vm.comp
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var exportMenu by remember { mutableStateOf(false) }
    var shareMenu by remember { mutableStateOf(false) }
    var pendingKind by remember { mutableStateOf(Repository.ExportKind.XLSX) }
    var editing by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var confirmLeave by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf(false) }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val c = comp
        if (uri != null && c != null) mainVm.run("Exportation…", { repo.export(c, pendingKind, uri) }) { mainVm.notify("Fichier exporté : ${pendingKind.label}") }
    }

    fun share(kind: Repository.ExportKind) {
        val c = comp ?: return
        mainVm.run("Préparation du partage…", { repo.shareUri(c, kind) }) { uri ->
            val send = Intent(Intent.ACTION_SEND).setType(kind.mime).putExtra(Intent.EXTRA_STREAM, uri)
                .putExtra(Intent.EXTRA_SUBJECT, c.name).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(Intent.createChooser(send, "Partager « ${c.name} »"))
        }
    }

    fun back() { if (vm.edits > 0) confirmLeave = true else nav.popBackStack() }

    val toRename = comp
    if (renaming && toRename != null) TextInputDialog("Renommer la compilation", toRename.name, "Nom de la compilation", onConfirm = { n ->
        mainVm.run("Renommage…", { repo.renameCompilation(toRename, n) }) { mainVm.notify("Compilation renommée"); vm.load(toRename.id, force = true) }
    }, onDismiss = { renaming = false })

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(comp?.name ?: "Résultat", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
                actions = {
                    IconButton(onClick = { renaming = true }, enabled = comp != null) { Icon(Icons.Default.Edit, "Renommer") }
                    IconButton(onClick = { comp?.let { mainVm.incrementalBase = it.id; nav.navigate("compile") { launchSingleTop = true } } }, enabled = comp != null) {
                        Icon(Icons.Default.PlaylistAdd, "Ajouter des fichiers")
                    }
                    Box {
                        IconButton(onClick = { shareMenu = true }, enabled = comp != null) { Icon(Icons.Default.Share, "Partager") }
                        DropdownMenu(expanded = shareMenu, onDismissRequest = { shareMenu = false }) {
                            listOf(Repository.ExportKind.XLSX, Repository.ExportKind.PDF, Repository.ExportKind.ANOMALIES).forEach { k ->
                                DropdownMenuItem(text = { Text("Partager : ${k.label}") }, onClick = { shareMenu = false; share(k) })
                            }
                        }
                    }
                    Box {
                        IconButton(onClick = { exportMenu = true }, enabled = comp != null) { Icon(Icons.Default.Download, "Exporter") }
                        DropdownMenu(expanded = exportMenu, onDismissRequest = { exportMenu = false }) {
                            Repository.ExportKind.entries.forEach { k ->
                                DropdownMenuItem(text = { Text("Exporter : ${k.label}") }, onClick = {
                                    exportMenu = false; pendingKind = k
                                    comp?.let { saver.launch(repo.exportFileName(it, k)) }
                                })
                            }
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
                    "${c.templateName} · ${c.fileCount} fichier(s) · ${vm.rows?.size ?: c.rowCount} ligne(s) · ${c.duplicateCount} doublon(s) · v${c.version} · ${formatDateTime(c.createdAt)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            if (vm.edits > 0) Surface(color = MaterialTheme.colorScheme.tertiaryContainer) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${vm.edits} modification(s) non enregistrée(s)", Modifier.weight(1f), color = MaterialTheme.colorScheme.onTertiaryContainer)
                    TextButton(onClick = { vm.discardEdits() }) { Text("Annuler") }
                    Button(onClick = { vm.saveEdits { newId -> mainVm.notify("Nouvelle version enregistrée"); vm.load(newId, force = true) } }) { Text("Enregistrer") }
                }
            }
            ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
                TABS.forEachIndexed { i, t ->
                    Tab(tab == i, { tab = i }, text = { Text(if (i == 1) "Anomalies (${comp?.anomalyCount ?: 0})" else t) })
                }
            }
            Box(Modifier.fillMaxSize()) {
                val rows = vm.rows
                when {
                    vm.error != null -> EmptyState(Icons.Default.ErrorOutline, "Lecture impossible", vm.error!!)
                    rows == null || comp == null -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                    tab == 0 -> if (rows.isEmpty()) EmptyState(Icons.Default.CheckCircle, "Tableau vide", "") else Column {
                        Text("Touchez une cellule pour la modifier.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp))
                        DataTable(vm.cols.map { it.name }, rows.map { r -> r.map { it.display() } }, Modifier.fillMaxSize(), onCellClick = { r, c -> editing = r to c })
                    }
                    tab == 1 -> vm.anomalies?.let { t -> if (t.rows.isEmpty()) EmptyState(Icons.Default.CheckCircle, "Aucune anomalie", "") else DataTable(t.headers, t.rows, Modifier.fillMaxSize()) }
                    tab == 2 -> StatsTab(vm.cols, rows)
                    tab == 3 -> FollowUpTab(vm.cols, rows, nav, comp.name, mainVm)
                    else -> VersionsTab(comp, mainVm) { newId -> vm.load(newId, force = true); tab = 0 }
                }
            }
        }
    }

    editing?.let { (r, c) ->
        val rows = vm.rows
        if (rows != null && r < rows.size) {
            var text by remember(r, c) { mutableStateOf(rows[r][c].display()) }
            var confirmDelete by remember { mutableStateOf(false) }
            AlertDialog(
                onDismissRequest = { editing = null },
                title = { Text("Ligne ${r + 1} · ${vm.cols[c].name}") },
                text = {
                    Column {
                        OutlinedTextField(text, { text = it }, label = { Text("Valeur (${vm.cols[c].type.label})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        TextButton(onClick = { confirmDelete = true }) {
                            Icon(Icons.Default.Delete, null, tint = MaterialTheme.colorScheme.error); Spacer(Modifier.width(6.dp))
                            Text("Supprimer toute la ligne", color = MaterialTheme.colorScheme.error)
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { vm.editCell(r, c, text)?.let { mainVm.notify(it) }; editing = null }) { Text("Appliquer") } },
                dismissButton = { TextButton(onClick = { editing = null }) { Text("Annuler") } },
            )
            if (confirmDelete) ConfirmDialog(
                "Supprimer la ligne ${r + 1} ?", rows[r].take(4).joinToString(" · ") { it.display() },
                onConfirm = { vm.deleteRow(r); editing = null }, onDismiss = { confirmDelete = false },
            )
        }
    }
    if (confirmLeave) ConfirmDialog(
        "Quitter sans enregistrer ?", "Vos ${vm.edits} modification(s) seront perdues.", confirmLabel = "Quitter",
        onConfirm = { vm.discardEdits(); nav.popBackStack() }, onDismiss = { confirmLeave = false },
    )
}

// ---------------------------------------------------------------------------- Statistiques
@Composable
private fun StatsTab(cols: List<ColumnDef>, rows: List<List<TypedValue>>) {
    // Toutes les colonnes de l'en-tête sont proposées ; les colonnes de catégories viennent en premier par défaut
    val cats = remember(cols) { cols.indices.toList() }
    val preferred = remember(cols, rows) { Stats.categoricalColumns(cols, rows).firstOrNull() ?: 0 }
    var sel by remember(cols) { mutableStateOf<Int?>(preferred) }
    var cross by remember(cols) { mutableStateOf<Int?>(null) }
    if (cols.isEmpty()) { EmptyState(Icons.Default.BarChart, "Pas de statistiques", "Ce résultat n'a pas de colonnes."); return }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("${rows.size} ligne(s) au total", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            SelectBox("Compter par (toutes les colonnes)", cats, sel, { cols[it].name + if (cols[it].type == ColumnType.MATRICULE_AGENT) " (statut)" else "" }, { sel = it })
            Spacer(Modifier.height(6.dp))
            SelectBox("Croiser avec (facultatif)", listOf<Int?>(null) + cats.filter { it != sel }, cross, { if (it == null) "— Aucun —" else cols[it].name }, { cross = it }, placeholder = "— Aucun —")
        }
        val s = sel ?: return@LazyColumn
        val c = cross
        val numeric = cols[s].type in setOf(ColumnType.ENTIER, ColumnType.DECIMAL, ColumnType.MONTANT)
        if (numeric) {
            val nums = rows.mapNotNull { (it.getOrElse(s) { TypedValue.Empty } as? TypedValue.Number)?.value }
            if (nums.isNotEmpty()) item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        fun f(d: Double) = if (d == Math.floor(d) && Math.abs(d) < 1e15) "%,d".format(d.toLong()).replace(',', ' ') else "%,.2f".format(d).replace(',', ' ')
                        Text("« ${cols[s].name} » : ${nums.size} valeur(s) renseignée(s)", fontWeight = FontWeight.SemiBold)
                        Text("Total : ${f(nums.sum())}   ·   Moyenne : ${f(nums.average())}")
                        Text("Minimum : ${f(nums.min())}   ·   Maximum : ${f(nums.max())}")
                    }
                }
            }
        }
        if (c == null) {
            val block = Stats.counts(cols, rows, s)
            val max = block.entries.maxOfOrNull { it.second } ?: 1
            item { Text("${block.entries.size} valeur(s) différente(s)" + if (block.entries.size > 200) " — les 200 plus fréquentes sont affichées" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(block.entries.take(200)) { (v, n) ->
                Column {
                    Row { Text(v, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Text("$n  (${"%.1f".format(n * 100.0 / block.total)} %)", fontWeight = FontWeight.SemiBold) }
                    Box(Modifier.fillMaxWidth().height(10.dp).background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.small)) {
                        Box(Modifier.fillMaxWidth(n.toFloat() / max).fillMaxHeight().background(MaterialTheme.colorScheme.primary, MaterialTheme.shapes.small))
                    }
                }
            }
        } else {
            val t = Stats.crossTab(cols, rows, s, c)
            item {
                Column(Modifier.horizontalScroll(rememberScrollState())) {
                    Row(Modifier.background(MaterialTheme.colorScheme.primaryContainer)) {
                        Text(t.rowColumn, Modifier.width(170.dp).padding(6.dp), fontWeight = FontWeight.Bold)
                        t.colLabels.forEach { Text(it, Modifier.width(80.dp).padding(6.dp), fontWeight = FontWeight.Bold, maxLines = 2) }
                        Text("Total", Modifier.width(70.dp).padding(6.dp), fontWeight = FontWeight.Bold)
                    }
                    t.rowLabels.forEachIndexed { i, l ->
                        Row {
                            Text(l, Modifier.width(170.dp).padding(6.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                            t.counts[i].forEach { Text(it.toString(), Modifier.width(80.dp).padding(6.dp)) }
                            Text(t.counts[i].sum().toString(), Modifier.width(70.dp).padding(6.dp), fontWeight = FontWeight.SemiBold)
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
        item { Text("L'export « Excel + statistiques » ajoute une deuxième feuille avec les effectifs des colonnes de catégories (listes, établissement, sexe, statut…).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

// ---------------------------------------------------------------------------- Suivi des envois
@Composable
private fun FollowUpTab(cols: List<ColumnDef>, rows: List<List<TypedValue>>, nav: NavHostController, title: String, mainVm: MainViewModel) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    // Liste suivie en direct : une abréviation ajoutée dans l'écran Établissements est prise en compte tout de suite
    val etabList by app.repo.establishments.collectAsStateWithLifecycle(emptyList())
    val establishments = remember(etabList) { etabList.map { it.asListEntry() } }
    val statuses = remember(etabList) { etabList.filter { it.status.isNotBlank() }.associate { it.name to it.status } }
    var associate by remember { mutableStateOf<String?>(null) }
    if (establishments.isEmpty()) {
        EmptyState(Icons.Default.School, "Aucun établissement enregistré", "Ajoutez ou importez la liste des établissements attendus pour voir qui a envoyé ses données et qui manque.") {
            Button(onClick = { nav.navigate("establishments") }) { Text("Gérer les établissements") }
        }
        return
    }
    val guess = remember(cols) {
        cols.indexOfFirst { it.listRef == Repository.REF_ETABLISSEMENTS }.takeIf { it >= 0 }
            ?: cols.indexOfFirst { c -> listOf("etablissement", "ecole", "structure", "college", "lycee").any { TypeConverter.key(c.name).contains(it) } }.takeIf { it >= 0 }
            ?: 0
    }
    var col by remember(cols) { mutableIntStateOf(guess) }
    val aliases = remember(establishments) { TypeConverter.listAliases(establishments) }
    val canon = remember(establishments) { establishments.map { it.substringBefore('=').trim() } }
    val counts = remember(rows, col, aliases) {
        val m = HashMap<String, Int>(); val unknown = LinkedHashMap<String, Int>()
        for (r in rows) {
            val v = r.getOrElse(col) { TypedValue.Empty }.display()
            if (v.isBlank()) continue
            val k = aliases[TypeConverter.compactKey(v)] ?: TypeConverter.findInText(v, establishments)
            if (k != null) m[k] = (m[k] ?: 0) + 1 else unknown[v] = (unknown[v] ?: 0) + 1
        }
        m to unknown
    }
    var statusFilter by remember { mutableStateOf<String?>(null) }
    val scope = canon.filter { statusFilter == null || statuses[it] == statusFilter }
    val received = scope.filter { (counts.first[it] ?: 0) > 0 }
    val missing = scope.filter { (counts.first[it] ?: 0) == 0 }
    fun withStatus(n: String) = statuses[n]?.let { "$n ($it)" } ?: n
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        item {
            SelectBox("Colonne de l'établissement", cols.indices.toList(), col, { cols[it].name }, { col = it })
            if (statuses.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(statusFilter == null, { statusFilter = null }, label = { Text("Tous") })
                    listOf("Public", "Privé").forEach { st ->
                        val total = canon.count { statuses[it] == st }
                        val sent = canon.count { statuses[it] == st && (counts.first[it] ?: 0) > 0 }
                        FilterChip(statusFilter == st, { statusFilter = if (statusFilter == st) null else st }, label = { Text("$st $sent/$total") })
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatCard("Ont envoyé", "${received.size} / ${scope.size}", Icons.Default.CheckCircle, Modifier.weight(1f))
                StatCard("Manquent", missing.size.toString(), Icons.Default.HourglassTop, Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
            }
            if (missing.isNotEmpty()) OutlinedButton(onClick = {
                val txt = "${app.repo.examTitle(title)} — établissements" + (statusFilter?.let { " ${it.lowercase()}s" } ?: "") + " n'ayant pas encore envoyé leur liste (${missing.size}) :\n" + missing.joinToString("\n") { "• " + withStatus(it) }
                context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, txt), "Envoyer la liste des manquants"))
            }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) { Icon(Icons.Default.Share, null); Spacer(Modifier.width(6.dp)); Text("Envoyer la liste des manquants (WhatsApp…)") }
            if (missing.isNotEmpty()) OutlinedButton(onClick = {
                mainVm.run("Préparation du PDF…", { app.repo.missingPdfUri(title, missing, statuses) }) { uri ->
                    val send = Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri)
                        .putExtra(Intent.EXTRA_SUBJECT, "Établissements n'ayant pas encore envoyé leur liste").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(Intent.createChooser(send, "Partager le PDF des manquants"))
                }
            }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.PictureAsPdf, null); Spacer(Modifier.width(6.dp)); Text("PDF des manquants à signer") }
        }
        if (missing.isNotEmpty()) {
            item { Text("Manquent (${missing.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.padding(top = 8.dp)) }
            items(missing) { Text("• " + withStatus(it)) }
        }
        item { Text("Ont envoyé (${received.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
        items(received) { Text("• " + withStatus(it) + " — ${counts.first[it]} ligne(s)") }
        if (counts.second.isNotEmpty()) {
            item {
                Text("Non reconnus (${counts.second.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
                Text("Associez-les à l'établissement correspondant, ou ajoutez-les à la liste s'ils n'y sont pas.", style = MaterialTheme.typography.bodySmall)
            }
            items(counts.second.entries.toList()) { (v, n) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("• « $v » — $n ligne(s)", Modifier.weight(1f))
                    TextButton(onClick = { associate = v }) { Text("Associer ou ajouter") }
                }
            }
        }
    }
    associate?.let { v ->
        UnknownEstablishmentDialog(
            v, canon,
            onAssociate = { target -> mainVm.run("Enregistrement…", { app.repo.addAlias(target, v) }) { mainVm.notify("« $v » est maintenant reconnu comme $target") } },
            onAdd = { name, status -> mainVm.run("Enregistrement…", { app.repo.addEstablishmentFrom(name, status, v) }) { mainVm.notify("« $name » ajouté à la liste des établissements") } },
            onDismiss = { associate = null },
        )
    }
}

// ---------------------------------------------------------------------------- Versions
@Composable
private fun VersionsTab(comp: CompilationEntity, mainVm: MainViewModel, onOpen: (Long) -> Unit) {
    val app = LocalContext.current.applicationContext as Application
    val flow = remember(comp.groupId) { if (comp.groupId > 0) app.repo.versions(comp.groupId) else flowOf(listOf(comp)) }
    val versions by flow.collectAsStateWithLifecycle(emptyList())
    var toRestore by remember { mutableStateOf<CompilationEntity?>(null) }
    var toDelete by remember { mutableStateOf<CompilationEntity?>(null) }
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text("Chaque ajout de fichiers, modification ou restauration crée une version. Les anciennes restent consultables.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        items(versions, key = { it.id }) { v ->
            val current = v.id == versions.firstOrNull()?.id
            Card(colors = CardDefaults.cardColors(containerColor = if (v.id == comp.id) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Version ${v.version}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        if (current) Tag("Actuelle", MaterialTheme.colorScheme.primaryContainer, MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                    Text("${v.label.ifBlank { "—" }} · ${formatDateTime(v.createdAt)}", style = MaterialTheme.typography.bodySmall)
                    Text("${v.rowCount} ligne(s) · ${v.fileCount} fichier(s) · ${v.anomalyCount} anomalie(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (v.id != comp.id) TextButton(onClick = { onOpen(v.id) }) { Text("Consulter") }
                        if (!current) TextButton(onClick = { toRestore = v }) { Text("Restaurer") }
                        if (!current) TextButton(onClick = { toDelete = v }) { Text("Supprimer", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
    }
    toRestore?.let { v ->
        ConfirmDialog("Restaurer la version ${v.version} ?", "Elle deviendra la version actuelle. Les autres versions sont conservées.", confirmLabel = "Restaurer", destructive = false,
            onConfirm = { mainVm.run("Restauration…", { app.repo.restoreVersion(v) }) { id -> mainVm.notify("Version ${v.version} restaurée"); onOpen(id) } },
            onDismiss = { toRestore = null })
    }
    toDelete?.let { v ->
        ConfirmDialog("Supprimer la version ${v.version} ?", "Cette ancienne version ne pourra plus être consultée ni restaurée.",
            onConfirm = { mainVm.run("Suppression…", { app.repo.deleteVersion(v) }) { mainVm.notify("Version supprimée") } },
            onDismiss = { toDelete = null })
    }
}
