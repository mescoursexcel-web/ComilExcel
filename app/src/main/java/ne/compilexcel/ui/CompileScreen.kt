package ne.compilexcel.ui

import android.app.Application
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import ne.compilexcel.MainViewModel
import ne.compilexcel.data.FileStatus
import ne.compilexcel.engine.*
import ne.compilexcel.repo

private val STEPS = listOf("Sélection", "Correspondances", "Contrôle")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompileScreen(mainVm: MainViewModel, nav: NavHostController) {
    val vm: CompileViewModel = viewModel()
    LaunchedEffect(mainVm.incrementalBase) { mainVm.incrementalBase?.let { vm.startIncremental(it); mainVm.incrementalBase = null } }
    val app = LocalContext.current.applicationContext as Application
    val templates by app.repo.templates.collectAsStateWithLifecycle(emptyList())
    val allFiles by app.repo.files.collectAsStateWithLifecycle(emptyList())

    Scaffold(
        topBar = {
            Column {
                TopAppBar(title = { Text(if (vm.base != null) "Ajouter à une compilation" else "Compiler") }, actions = {
                    if (vm.step > 0) TextButton(onClick = { vm.reset() }) { Text("Recommencer") }
                })
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    STEPS.forEachIndexed { i, s ->
                        val active = i == vm.step
                        Tag(
                            "${i + 1}. $s",
                            if (active) MaterialTheme.colorScheme.primary else if (i < vm.step) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                vm.progress?.let { p ->
                    Text(vm.progressLabel, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(horizontal = 16.dp))
                    LinearProgressIndicator(progress = { p }, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp))
                }
            }
        },
        contentWindowInsets = WindowInsets(0),
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (vm.step) {
                0 -> SelectionStep(vm, templates, allFiles, mainVm, nav)
                1 -> MappingStep(vm, mainVm)
                else -> ReviewStep(vm, mainVm, nav)
            }
        }
    }
}

@Composable
private fun BottomActions(back: (() -> Unit)?, nextLabel: String, nextEnabled: Boolean, onNext: () -> Unit) {
    Surface(tonalElevation = 3.dp) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (back != null) OutlinedButton(onClick = back, modifier = Modifier.weight(1f)) { Text("Retour") }
            Button(onClick = onNext, enabled = nextEnabled, modifier = Modifier.weight(if (back != null) 1.6f else 1f)) { Text(nextLabel) }
        }
    }
}

// ---------------------------------------------------------------------------- Étape 1
@Composable
private fun SelectionStep(
    vm: CompileViewModel, templates: List<ne.compilexcel.data.TemplateEntity>, allFiles: List<ne.compilexcel.data.ImportedFile>,
    mainVm: MainViewModel, nav: NavHostController,
) {
    var onlyPending by remember { mutableStateOf(true) }
    val readable = allFiles.filter { it.status != FileStatus.ERREUR.name }
    val inc = vm.base
    val pool = when {
        inc == null -> readable
        vm.mode == CompileViewModel.IncMode.RECOMPILER -> readable
        else -> readable.filter { it.id !in vm.baseFileIds }
    }
    // « Ce modèle » : fichiers reconnus à l'import comme correspondant au modèle choisi
    val tplId = vm.template?.id
    var onlyTemplate by remember(tplId) { mutableStateOf(tplId != null && pool.any { it.templateId == tplId && it.status == FileStatus.EN_ATTENTE.name }) }
    val shown = pool
        .let { l -> if (onlyPending && inc == null) l.filter { it.status == FileStatus.EN_ATTENTE.name } else l }
        .let { l -> if (onlyTemplate && tplId != null) l.filter { it.templateId == tplId } else l }
    // Le modèle choisi peut avoir été modifié depuis : on le recharge
    LaunchedEffect(templates) { if (vm.base == null) vm.template?.let { cur -> templates.firstOrNull { it.id == cur.id }?.let { vm.chooseTemplate(it) } } }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (inc == null && vm.template != null && vm.candidates.isNotEmpty()) item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Ce modèle a déjà ${vm.candidates.size} compilation(s)", style = MaterialTheme.typography.titleSmall)
                        Text("Vous allez créer une compilation séparée. Pour ajouter les fichiers à une compilation existante :", style = MaterialTheme.typography.bodySmall)
                        vm.candidates.forEach { c -> TextButton(onClick = { vm.attachTo(c.id) }) { Text("Ajouter à « ${c.name} » (v${c.version}, ${c.rowCount} lignes)") } }
                    }
                }
            }
            if (inc != null) item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Ajout à « ${inc.name} » (version ${inc.version})", style = MaterialTheme.typography.titleMedium)
                        Text("Modèle : ${inc.templateName} · ${inc.rowCount} ligne(s) · ${vm.baseFileIds.size} fichier(s) déjà traité(s)", style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CompileViewModel.IncMode.entries.forEach { m -> FilterChip(vm.mode == m, { vm.setIncMode(m) }, label = { Text(m.label) }) }
                        }
                        Text(vm.mode.help, style = MaterialTheme.typography.bodySmall)
                        Text("La version actuelle est conservée : vous pourrez la restaurer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (vm.mode == CompileViewModel.IncMode.AJOUTER && vm.establishmentColumn != null) Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(vm.replaceSameEstablishment, { vm.replaceSameEstablishment = it })
                            Text("Si un établissement est déjà dans la compilation, remplacer ses anciennes lignes par celles du nouveau fichier (liste corrigée ou renvoyée)", style = MaterialTheme.typography.bodySmall)
                        }
                        // Autres compilations du même modèle, ou compilation séparée
                        vm.candidates.filter { it.id != inc.id }.forEach { c ->
                            TextButton(onClick = { vm.attachTo(c.id) }) { Text("Ajouter plutôt à « ${c.name} » (v${c.version})") }
                        }
                        TextButton(onClick = { vm.attachTo(null) }) { Text("Créer plutôt une nouvelle compilation séparée") }
                    }
                }
            }
            item {
                if (templates.isEmpty()) {
                    EmptyState(Icons.Default.ViewColumn, "Aucun modèle", "Créez ou importez d'abord un modèle.") {
                        Button(onClick = { nav.navigate("template/0") }) { Text("Créer un modèle") }
                    }
                } else SelectBox("Modèle", templates, vm.template, { "${it.name} (${it.columns.size} col.)" }, { vm.chooseTemplate(it) })
            }
            item { OutlinedTextField(vm.name, { vm.name = it }, label = { Text("Nom de la compilation") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Fichiers à compiler (${vm.selected.size})", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { vm.selected = if (vm.selected.containsAll(shown.map { it.id })) vm.selected - shown.map { it.id }.toSet() else vm.selected + shown.map { it.id } }) { Text("Tout / rien") }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (tplId != null) FilterChip(onlyTemplate, { onlyTemplate = !onlyTemplate }, label = { Text("Ce modèle (${pool.count { it.templateId == tplId }})") })
                    if (inc == null) {
                        FilterChip(onlyPending, { onlyPending = true }, label = { Text("En attente") })
                        FilterChip(!onlyPending, { onlyPending = false }, label = { Text("Tous les fichiers") })
                    }
                }
            }
            if (shown.isEmpty()) item { EmptyState(Icons.Default.FolderOpen, "Aucun fichier", "Importez des fichiers depuis l'onglet Fichiers.") }
            items(shown, key = { it.id }) { f ->
                val checked = f.id in vm.selected
                Card(
                    onClick = { vm.selected = if (checked) vm.selected - f.id else vm.selected + f.id },
                    colors = CardDefaults.cardColors(containerColor = if (checked) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked, { vm.selected = if (it) vm.selected + f.id else vm.selected - f.id })
                        Column(Modifier.weight(1f)) {
                            Text(f.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${f.rowCount} ligne(s) · importé le ${formatDateTime(f.importedAt)}" + (if (f.id in vm.baseFileIds) " · déjà dans la compilation" else "") +
                                (if (tplId != null && f.templateId == tplId) " · correspond au modèle" else ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        BottomActions(null, "Analyser ${vm.selected.size} fichier(s)", vm.template != null && vm.selected.isNotEmpty() && vm.progress == null) {
            vm.analyse(allFiles) { mainVm.notify(it) }
        }
    }
}

// ---------------------------------------------------------------------------- Étape 2
@Composable
private fun MappingStep(vm: CompileViewModel, mainVm: MainViewModel) {
    var addExtra by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var acceptAll by remember { mutableStateOf(false) }
    var unknown by remember { mutableStateOf<String?>(null) }
    val cols = vm.columns
    val pending = vm.files.sumOf { it.pendingCount(cols.size) }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                if (pending == 0) Text("Tout est vérifié : vous pouvez contrôler les données.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                else Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Il reste $pending point(s) à décider avant de continuer", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Spacer(Modifier.height(4.dp))
                        vm.files.forEach { st ->
                            val items = st.pendingItems(cols)
                            if (items.isNotEmpty()) {
                                Text(st.file.displayName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onTertiaryContainer, modifier = Modifier.padding(top = 4.dp))
                                items.take(8).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer) }
                                if (items.size > 8) Text("• … et ${items.size - 8} autre(s)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Text("Vous pouvez régler chaque point dans les fiches ci-dessous, ou tout valider d'un coup.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Button(onClick = { acceptAll = true }, modifier = Modifier.padding(top = 6.dp)) { Text("Tout valider") }
                    }
                }
            }
            if (vm.readErrors.isNotEmpty()) item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Fichiers illisibles (exclus)", fontWeight = FontWeight.Bold)
                        vm.readErrors.forEach { Text("${it.fileName} : ${it.message}", style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
            vm.files.forEachIndexed { fi, st -> fileMappingCard(fi, st, cols, vm, { h -> addExtra = fi to h }, { v -> unknown = v }) }
        }
        BottomActions({ vm.step = 0 }, if (pending == 0) "Contrôler les données" else "Encore $pending point(s) à décider", vm.canReview() && vm.progress == null) { vm.review() }
    }
    if (acceptAll) ConfirmDialog(
        "Tout valider ?",
        "Les correspondances proposées seront confirmées, les dates ambiguës lues en jj/mm/aaaa et les colonnes supplémentaires ignorées. L'établissement introuvable dans un fichier reste à indiquer. Vous pourrez vérifier le résultat à l'écran suivant.",
        confirmLabel = "Tout valider", destructive = false,
        onConfirm = { vm.acceptAll(); mainVm.notify("Propositions validées") },
        onDismiss = { acceptAll = false },
    )
    unknown?.let { v ->
        UnknownEstablishmentDialog(
            v, vm.establishmentNames,
            onAssociate = { target -> vm.associateEstablishment(v, target) { mainVm.notify(it) } },
            onAdd = { name, status -> vm.addEstablishment(v, name, status) { mainVm.notify(it) } },
            onDismiss = { unknown = null },
        )
    }
    addExtra?.let { (fi, h) ->
        ConfirmDialog(
            "Ajouter « $h » au modèle ?",
            "La colonne sera ajoutée à la fin du modèle « ${vm.template?.name} » et utilisée pour les prochaines compilations.",
            confirmLabel = "Ajouter", destructive = false,
            onConfirm = { vm.addExtraToTemplate(fi, h) { mainVm.notify(it) } },
            onDismiss = { addExtra = null },
        )
    }
}

private fun LazyListScope.fileMappingCard(fi: Int, st: FileState, cols: List<ColumnDef>, vm: CompileViewModel, onAddExtra: (String) -> Unit, onUnknown: (String) -> Unit) {
    item(key = "f$fi") {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(st.file.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${st.analysis.rowCount} ligne(s) · feuille « ${st.analysis.input.table.sheetName} » · en-têtes ligne ${st.analysis.input.table.headerLine}",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (cols.indices.any { st.needsConfirmation(it) }) TextButton(onClick = { vm.confirmAll(fi) }) { Text("Tout confirmer") }
                }
                Text("Colonnes détectées : " + st.headers.joinToString(", "), style = MaterialTheme.typography.bodySmall, maxLines = 3, overflow = TextOverflow.Ellipsis)
                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                cols.forEachIndexed { ti, c ->
                    val conf = st.confidence(ti)
                    val needs = st.needsConfirmation(ti)
                    Column(Modifier.padding(vertical = 4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.name + if (c.required) " *" else "", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                            val (bg, fg) = when {
                                needs -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.onTertiaryContainer
                                conf == MatchConfidence.AUCUNE -> (if (c.required) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceVariant) to
                                    (if (c.required) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                                else -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                            }
                            Tag(if (needs) "À confirmer" else if (conf == MatchConfidence.AUCUNE) "Absente" else if (conf == MatchConfidence.PROBABLE) "Confirmée" else conf.label, bg, fg)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val options = listOf<Int?>(null) + st.headers.indices.toList()
                            SelectBox("", options, st.mapping[ti], { o -> if (o == null) "— Absente du fichier —" else st.headers[o] }, { vm.setMapping(fi, ti, it) }, Modifier.weight(1f), placeholder = "— Absente du fichier —")
                            if (needs) { Spacer(Modifier.width(6.dp)); FilledTonalButton(onClick = { vm.confirm(fi, ti) }) { Text("Confirmer") } }
                        }
                        if (ti == st.estColumn && st.establishmentAbsent()) EstablishmentField(fi, st, vm, onUnknown)
                        val det = st.analysis.dateDetections[ti]
                        if (c.type == ColumnType.DATE && det != null && st.mapping[ti] != null) {
                            val chosen = st.dateOrders[ti] ?: det.order
                            Text(
                                when {
                                    det.conflict -> "Ordre jour/mois contradictoire dans ce fichier : choisissez, les dates douteuses seront signalées."
                                    !det.certain -> "${det.ambiguousCount} date(s) comme 05/06/2010 : précisez l'ordre utilisé dans ce fichier."
                                    else -> "Ordre détecté : ${det.order.label}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (st.dateNeedsChoice(ti)) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (!det.certain) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DateOrder.entries.forEach { o ->
                                    FilterChip(selected = ti in st.dateChosen && chosen == o, onClick = { vm.setDateOrder(fi, ti, o) }, label = { Text(o.label) })
                                }
                            }
                        }
                    }
                }
                val extras = st.unusedHeaders()
                if (extras.isNotEmpty()) {
                    HorizontalDivider(Modifier.padding(vertical = 8.dp))
                    Text("Colonnes supplémentaires (absentes du modèle)", style = MaterialTheme.typography.titleSmall)
                    extras.forEach { h ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(h, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                            if (st.extras[h] == false) Text("Ignorée", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            else {
                                TextButton(onClick = { vm.ignoreExtra(fi, h) }) { Text("Ignorer") }
                                TextButton(onClick = { onAddExtra(h) }) { Text("Ajouter") }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Colonne Établissement absente : nom trouvé dans le fichier (modifiable) ou proposition demandée à l'utilisateur. */
@Composable
private fun EstablishmentField(fi: Int, st: FileState, vm: CompileViewModel, onUnknown: (String) -> Unit) {
    val ti = st.estColumn ?: return
    val guess = st.analysis.establishment
    val current = st.fixedValues[ti].orEmpty()
    val needed = st.establishmentNeeded()
    Column(Modifier.padding(top = 6.dp)) {
        Text(
            when {
                guess != null && current == guess.value -> "Rempli d'office : « ${guess.value} » trouvé dans le ${guess.source.label}" +
                    if (guess.inList) "." else ". Vérifiez l'orthographe."
                st.estLeftEmpty -> "Établissement laissé vide pour ce fichier."
                current.isNotBlank() -> "Établissement indiqué : toutes les lignes de ce fichier le recevront."
                else -> "Nom de l'établissement introuvable dans le fichier : proposez-le."
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (needed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        var text by remember(fi, current) { mutableStateOf(current) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text, onValueChange = { text = it }, singleLine = true,
                label = { Text("Établissement de ce fichier") }, modifier = Modifier.weight(1f),
                isError = needed,
            )
            Spacer(Modifier.width(6.dp))
            FilledTonalButton(onClick = { vm.setEstablishment(fi, text.trim()) }, enabled = text.isNotBlank() && text.trim() != current) { Text("Valider") }
        }
        val suggestions = vm.establishmentSuggestions(fi, text).filter { it != current }
        if (suggestions.isNotEmpty() && (needed || text != current)) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            suggestions.forEach { s -> SuggestionChip(onClick = { text = s; vm.setEstablishment(fi, s) }, label = { Text(s) }) }
        }
        if (needed) TextButton(onClick = { vm.leaveEstablishmentEmpty(fi) }) { Text("Laisser vide") }
        // Nom validé mais absent de la liste des établissements : l'associer ou l'ajouter
        if (current.isNotBlank() && vm.establishmentCheckEnabled) {
            val official = vm.recognizeEstablishment(current)
            if (official == null) Row(verticalAlignment = Alignment.CenterVertically) {
                Text("« $current » n'est pas dans la liste des établissements.", Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { onUnknown(current) }) { Text("Associer ou ajouter") }
            } else if (official != current) Text("Reconnu comme « $official ».", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

// ---------------------------------------------------------------------------- Étape 3
@Composable
private fun ReviewStep(vm: CompileViewModel, mainVm: MainViewModel, nav: NavHostController) {
    val out = vm.output ?: return
    var kindFilter by remember { mutableStateOf<AnomalyKind?>(null) }
    var editing by remember { mutableStateOf<Anomaly?>(null) }
    var dupChecked by remember(out) { mutableStateOf(setOf<Int>()) }
    var confirmDupDelete by remember { mutableStateOf(false) }
    var limit by remember(kindFilter, out) { mutableIntStateOf(100) }
    var unknown by remember { mutableStateOf<String?>(null) }
    // Établissements des lignes compilées absents de la liste
    val unknownEtabs = remember(out, vm.establishmentEntries) {
        val ec = vm.establishmentColumn
        if (ec == null || !vm.establishmentCheckEnabled) emptyList()
        else out.rows.map { it.values.getOrNull(ec)?.display().orEmpty().trim() }.filter { it.isNotEmpty() && vm.recognizeEstablishment(it) == null }
            .groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.map { it.key to it.value }
    }
    val active = out.anomalies.filter { vm.anomalyKey(it) !in vm.ignored }
    val byKind = active.groupingBy { it.kind }.eachCount()
    val list = out.anomalies.filter { (kindFilter == null || it.kind == kindFilter) && it.kind != AnomalyKind.DOUBLON_POTENTIEL }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard("Lignes à compiler", out.rows.size.toString(), Icons.Default.TableRows, Modifier.weight(1f))
                    StatCard("Anomalies", active.size.toString(), Icons.Default.ReportProblem, Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
                    StatCard("Doublons", out.duplicateCount.toString(), Icons.Default.ContentCopy, Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
                }
            }
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Fichiers", style = MaterialTheme.typography.titleSmall)
                        vm.files.forEach { s ->
                            val n = out.rows.count { it.fileId == s.file.id }
                            val a = active.count { it.fileName == s.file.displayName }
                            Text("• ${s.file.displayName} : $n ligne(s), $a anomalie(s)", style = MaterialTheme.typography.bodySmall)
                        }
                        if (out.emptyRowsRemoved > 0) Text("${out.emptyRowsRemoved} ligne(s) entièrement vide(s) éliminée(s).", style = MaterialTheme.typography.bodySmall)
                        vm.replaced.forEach { (e, n) -> Text("$e : $n ancienne(s) ligne(s) remplacée(s) par le nouveau fichier.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                        if (vm.corrections.isNotEmpty()) Text("${vm.corrections.size} correction(s) appliquée(s).", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            if (unknownEtabs.isNotEmpty()) {
                item {
                    Text("Établissements non reconnus (${unknownEtabs.size})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                    Text("Associez-les à un établissement de la liste s'il s'agit d'une autre écriture, sinon ajoutez-les à la liste.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(unknownEtabs, key = { "u" + it.first }) { (v, n) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("• « $v » — $n ligne(s)", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        TextButton(onClick = { unknown = v }) { Text("Associer ou ajouter") }
                    }
                }
            }
            // Doublons potentiels : présentés avant toute suppression
            if (out.duplicates.isNotEmpty()) {
                item {
                    Text("Doublons potentiels (${out.duplicates.size} groupe(s))", style = MaterialTheme.typography.titleMedium)
                    Text("Critères : " + Compiler.duplicateKeysOf(out.columns).joinToString(" + ") { out.columns[it].name } + ". Cochez les lignes à retirer, rien n'est supprimé sans votre validation.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(out.duplicates.take(200), key = { "d" + it.key }) { g ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(Modifier.padding(8.dp)) {
                            g.rowIndices.forEach { ri ->
                                val r = out.rows[ri]
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(ri in dupChecked, { dupChecked = if (it) dupChecked + ri else dupChecked - ri })
                                    Column(Modifier.weight(1f)) {
                                        Text(r.values.take(4).joinToString(" · ") { it.display() }, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text("${r.fileName}, ligne ${r.lineNumber}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
                item {
                    OutlinedButton(onClick = { confirmDupDelete = true }, enabled = dupChecked.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Delete, null); Spacer(Modifier.width(6.dp)); Text("Retirer ${dupChecked.size} ligne(s) cochée(s)")
                    }
                }
            }
            item {
                Text("Anomalies", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(kindFilter == null, { kindFilter = null }, label = { Text("Toutes") })
                    byKind.filterKeys { it != AnomalyKind.DOUBLON_POTENTIEL }.forEach { (k, n) ->
                        FilterChip(kindFilter == k, { kindFilter = k }, label = { Text("${k.label} ($n)") })
                    }
                }
            }
            if (list.isEmpty()) item { Text("Aucune anomalie dans cette catégorie.", style = MaterialTheme.typography.bodyMedium) }
            items(list.take(limit)) { a ->
                val isIgnored = vm.anomalyKey(a) in vm.ignored
                ListItem(
                    modifier = Modifier.fillMaxWidth(),
                    headlineContent = { Text("${a.kind.label}${if (a.column != null) " – ${a.column}" else ""}", fontWeight = FontWeight.SemiBold) },
                    supportingContent = {
                        Column {
                            Text("${a.fileName}${a.lineNumber?.let { ", ligne $it" } ?: ""} · ${a.message}", style = MaterialTheme.typography.bodySmall)
                            if (!a.value.isNullOrEmpty()) Text("Valeur : « ${a.value} »", style = MaterialTheme.typography.bodySmall)
                            a.suggestion?.let { Text("Proposition : $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
                            if (isIgnored) Text("Ignorée", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                        }
                    },
                    trailingContent = {
                        Row {
                            if (a.lineNumber != null && a.column != null && a.kind != AnomalyKind.COLONNE_NON_RECONNUE)
                                IconButton(onClick = { editing = a }) { Icon(Icons.Default.Edit, "Corriger") }
                            IconButton(onClick = { if (isIgnored) vm.unignore(a) else vm.ignore(a) }) {
                                Icon(if (isIgnored) Icons.Default.Undo else Icons.Default.VisibilityOff, if (isIgnored) "Ne plus ignorer" else "Ignorer")
                            }
                        }
                    },
                )
            }
            if (list.size > limit) item { TextButton(onClick = { limit += 200 }) { Text("Afficher plus (${list.size - limit} restantes)") } }
        }
        BottomActions({ vm.step = 1 }, "Compiler et enregistrer", vm.progress == null && out.rows.isNotEmpty()) {
            vm.save(onSaved = { id -> mainVm.notify("Compilation enregistrée"); nav.navigate("result/$id") }, onError = { mainVm.notify(it) })
        }
    }

    editing?.let { a ->
        TextInputDialog(
            title = "Corriger : ${a.column}", initial = a.suggestion?.takeIf { !it.contains("?") && !it.startsWith("Inverser") && !it.startsWith("Supprimer") } ?: a.value.orEmpty(),
            label = "Nouvelle valeur (${a.fileName}, ligne ${a.lineNumber})", confirmLabel = "Appliquer",
            onConfirm = { v -> vm.correct(a, v); mainVm.notify("Correction appliquée") },
            onDismiss = { editing = null },
        )
    }
    unknown?.let { v ->
        UnknownEstablishmentDialog(
            v, vm.establishmentNames,
            onAssociate = { target -> vm.associateEstablishment(v, target) { mainVm.notify(it) } },
            onAdd = { name, status -> vm.addEstablishment(v, name, status) { mainVm.notify(it) } },
            onDismiss = { unknown = null },
        )
    }
    if (confirmDupDelete) ConfirmDialog(
        "Retirer ${dupChecked.size} ligne(s) ?",
        "Elles ne figureront pas dans le fichier compilé. Les fichiers sources ne sont pas modifiés.",
        confirmLabel = "Retirer",
        onConfirm = { vm.removeRows(dupChecked); dupChecked = emptySet() },
        onDismiss = { confirmDupDelete = false },
    )
}
