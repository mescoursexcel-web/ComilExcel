package ne.compilexcel.ui

import android.app.Application
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ne.compilexcel.data.ImportedFile
import ne.compilexcel.data.TemplateEntity
import ne.compilexcel.engine.*
import ne.compilexcel.repo

/** Choix de l'utilisateur pour un fichier à l'étape des correspondances. */
data class FileState(
    val file: ImportedFile,
    val analysis: FileAnalysis,
    val mapping: Map<Int, Int?>,
    /** Colonnes du modèle dont la correspondance a été vérifiée par l'utilisateur. */
    val confirmed: Set<Int>,
    val dateOrders: Map<Int, DateOrder>,
    val dateChosen: Set<Int>,
    /** En-têtes supplémentaires : true = ajouté au modèle, false = ignoré, absent = pas encore décidé. */
    val extras: Map<String, Boolean>,
    /** Colonne Établissement du modèle (null si le modèle n'en a pas). */
    val estColumn: Int? = null,
    /** Valeurs données à toutes les lignes pour une colonne absente (nom de l'établissement). */
    val fixedValues: Map<Int, String> = emptyMap(),
    /** L'utilisateur a choisi de laisser l'établissement vide. */
    val estLeftEmpty: Boolean = false,
) {
    val headers get() = analysis.input.table.headers

    fun confidence(ti: Int): MatchConfidence {
        val m = analysis.match.matches[ti]
        return when {
            mapping[ti] == null -> MatchConfidence.AUCUNE
            mapping[ti] != m.sourceIndex -> MatchConfidence.MANUELLE
            else -> m.confidence
        }
    }

    fun needsConfirmation(ti: Int) = mapping[ti] != null && !confidence(ti).certain && ti !in confirmed

    fun dateNeedsChoice(ti: Int): Boolean {
        val d = analysis.dateDetections[ti] ?: return false
        return mapping[ti] == analysis.match.matches[ti].sourceIndex && !d.certain && ti !in dateChosen
    }

    /** Colonne Établissement absente du fichier : à remplir d'office ou par l'utilisateur. */
    fun establishmentAbsent(): Boolean = estColumn != null && mapping[estColumn] == null

    /** Nom de l'établissement introuvable dans le fichier et pas encore proposé par l'utilisateur. */
    fun establishmentNeeded(): Boolean = establishmentAbsent() && fixedValues[estColumn].isNullOrBlank() && !estLeftEmpty

    fun pendingCount(templateSize: Int) =
        (0 until templateSize).count { needsConfirmation(it) || dateNeedsChoice(it) } + unusedHeaders().count { it !in extras } +
            (if (establishmentNeeded()) 1 else 0)

    /** Ce qui reste à décider pour ce fichier, en clair. */
    fun pendingItems(cols: List<ColumnDef>): List<String> = buildList {
        cols.indices.filter { needsConfirmation(it) }.forEach { add("confirmer la colonne « ${cols[it].name} » (${headers[mapping[it]!!]})") }
        cols.indices.filter { dateNeedsChoice(it) }.forEach { add("préciser l'ordre jour/mois des dates de « ${cols[it].name} »") }
        unusedHeaders().filter { it !in extras }.forEach { add("ignorer ou ajouter la colonne supplémentaire « $it »") }
        if (establishmentNeeded()) add("indiquer l'établissement (son nom ne figure pas dans le fichier)")
    }

    fun unusedHeaders(): List<String> {
        val used = mapping.values.filterNotNull().toSet()
        return headers.indices.filter { it !in used && headers[it].isNotBlank() && it !in analysis.emptyColumns }.map { headers[it] }
    }
}

class CompileViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = app.repo

    var step by mutableIntStateOf(0)
    var template by mutableStateOf<TemplateEntity?>(null); private set
    var columns by mutableStateOf<List<ColumnDef>>(emptyList()); private set
    var selected by mutableStateOf(setOf<Long>())
    var name by mutableStateOf("")
    var files by mutableStateOf<List<FileState>>(emptyList()); private set
    var readErrors by mutableStateOf<List<Anomaly>>(emptyList()); private set
    var output by mutableStateOf<CompilationOutput?>(null); private set
    var corrections by mutableStateOf<Map<CellRef, String>>(emptyMap()); private set
    var removedRefs by mutableStateOf<Set<Pair<Long, Int>>>(emptySet()); private set
    var ignored by mutableStateOf<Set<String>>(emptySet()); private set
    var progress by mutableStateOf<Float?>(null); private set
    var progressLabel by mutableStateOf(""); private set

    /** Liste des établissements (« Nom = abréviations »), pour reconnaître les noms trouvés dans les fichiers. */
    var establishmentEntries by mutableStateOf<List<String>>(emptyList()); private set
    private var aliasIndex: Map<String, String> = emptyMap()

    private suspend fun loadEstablishments() {
        establishmentEntries = repo.establishmentEntries()
        aliasIndex = TypeConverter.listAliases(establishmentEntries)
    }

    val establishmentNames: List<String> get() = establishmentEntries.map { it.substringBefore('=').trim() }.filter { it.isNotEmpty() }

    /** Colonne Établissement du modèle. */
    val establishmentColumn: Int? get() = EstablishmentDetector.column(columns)

    /** Nom officiel d'un établissement de la liste (nom ou abréviation), ou null s'il n'est pas reconnu. */
    fun recognizeEstablishment(v: String): String? {
        if (v.isBlank()) return null
        return aliasIndex[TypeConverter.compactKey(v)] ?: TypeConverter.findInText(v, establishmentEntries)
    }

    /** La reconnaissance n'a de sens que si une liste existe ou si la colonne y est rattachée. */
    val establishmentCheckEnabled: Boolean
        get() = establishmentEntries.isNotEmpty() || establishmentColumn?.let { columns[it].listRef == ne.compilexcel.data.Repository.REF_ETABLISSEMENTS } == true

    /** Après un ajout ou une association : liste rechargée, modèle mis à jour, valeurs des fichiers remplacées par le nom officiel. */
    private suspend fun afterEstablishmentChange(found: String, official: String) {
        loadEstablishments()
        // Les colonnes rattachées à la liste (et le statut public/privé) reprennent la liste à jour
        columns = repo.resolveColumns(columns)
        val k = TypeConverter.compactKey(found)
        files = files.map { s ->
            val ti = s.estColumn ?: return@map s
            if (TypeConverter.compactKey(s.fixedValues[ti].orEmpty()) == k) s.copy(fixedValues = s.fixedValues + (ti to official)) else s
        }
        if (step == 2) review()
    }

    fun associateEstablishment(found: String, target: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            repo.addAlias(target, found)
            afterEstablishmentChange(found, target)
            onDone("« $found » est maintenant reconnu comme $target")
        }
    }

    fun addEstablishment(found: String, name: String, status: String, onDone: (String) -> Unit) {
        viewModelScope.launch {
            val official = repo.addEstablishmentFrom(name, status, found)
            afterEstablishmentChange(found, official)
            onDone("« $official » ajouté à la liste des établissements")
        }
    }

    fun anomalyKey(a: Anomaly) = "${a.fileName}|${a.lineNumber}|${a.column}|${a.kind}"

    // ---- Compilation incrémentale
    enum class IncMode(val label: String, val help: String) {
        AJOUTER("Ajouter", "Les nouveaux fichiers s'ajoutent aux données existantes ; les doublons sont recherchés sur l'ensemble."),
        REMPLACER("Remplacer", "Les données existantes sont entièrement remplacées par celles des fichiers choisis."),
        RECOMPILER("Tout recompiler", "Les fichiers déjà traités et les nouveaux sont recompilés ensemble."),
    }
    var base by mutableStateOf<ne.compilexcel.data.CompilationEntity?>(null); private set
    var baseFileIds by mutableStateOf<Set<Long>>(emptySet()); private set
    var mode by mutableStateOf(IncMode.AJOUTER)
    private var existingRows: List<List<TypedValue>> = emptyList()

    /** Compilations existantes faites avec le modèle choisi (dernière version de chacune). */
    var candidates by mutableStateOf<List<ne.compilexcel.data.CompilationEntity>>(emptyList()); private set

    fun chooseTemplate(t: TemplateEntity) {
        val changed = template?.id != t.id
        if (changed && base != null) {
            // Autre modèle : on se détache de la compilation de l'ancien modèle
            base = null; baseFileIds = emptySet(); existingRows = emptyList(); mode = IncMode.AJOUTER; name = ""
        }
        template = t
        if (name.isBlank()) name = repo.examTitle("Compilation ${t.name}")
        viewModelScope.launch {
            columns = repo.resolveColumns(t.columns)
            candidates = repo.latestCompilations().filter { it.templateId == t.id }
            // Par défaut, les nouveaux fichiers s'ajoutent à la compilation existante la plus récente de ce modèle
            if (changed) candidates.firstOrNull()?.let { attachTo(it.id) }
        }
    }

    /**
     * Rattache la compilation en cours à une compilation existante (null : nouvelle compilation).
     * Le modèle et les fichiers déjà cochés sont conservés.
     */
    fun attachTo(baseId: Long?) {
        viewModelScope.launch {
            if (baseId == null) {
                base = null; baseFileIds = emptySet(); existingRows = emptyList(); mode = IncMode.AJOUTER
                template?.let { name = repo.examTitle("Compilation ${it.name}") }
                return@launch
            }
            val b = repo.compilation(baseId) ?: return@launch
            base = b
            baseFileIds = ne.compilexcel.data.Json.longsFrom(b.fileIdsJson).toSet()
            mode = IncMode.AJOUTER
            selected = selected - baseFileIds
            name = b.name
            existingRows = remap(b, columns)
        }
    }

    /** Lignes d'une compilation existante, replacées dans les colonnes actuelles du modèle (par nom de colonne). */
    private suspend fun remap(b: ne.compilexcel.data.CompilationEntity, cols: List<ColumnDef>): List<List<TypedValue>> {
        val old = ne.compilexcel.data.Json.columnsFrom(b.columnsJson).map { it.name }
        val rows = repo.compiledRows(b)
        if (old == cols.map { it.name }) return rows
        val idx = cols.map { c -> old.indexOf(c.name) }
        return rows.map { r -> idx.map { i -> if (i >= 0) r.getOrElse(i) { TypedValue.Empty } else TypedValue.Empty } }
    }

    /** Ouvre l'écran Compiler pour compléter une compilation existante (bouton « Ajouter des fichiers » d'un résultat). */
    fun startIncremental(baseId: Long) {
        viewModelScope.launch {
            val b = repo.compilation(baseId) ?: return@launch
            reset()
            base = b
            baseFileIds = ne.compilexcel.data.Json.longsFrom(b.fileIdsJson).toSet()
            // Le modèle actuel est utilisé s'il existe encore (il a pu recevoir de nouvelles colonnes)
            val t = b.templateId?.let { repo.template(it) }
            template = t ?: TemplateEntity(id = b.templateId ?: 0, name = b.templateName, columnsJson = b.columnsJson, createdAt = 0, updatedAt = 0)
            columns = repo.resolveColumns(t?.columns ?: ne.compilexcel.data.Json.columnsFrom(b.columnsJson))
            candidates = if (t != null) repo.latestCompilations().filter { it.templateId == t.id } else listOf(b)
            name = b.name
            existingRows = remap(b, columns)
        }
    }

    fun setIncMode(m: IncMode) {
        mode = m
        selected = if (m == IncMode.RECOMPILER) selected + baseFileIds else selected - baseFileIds
    }

    fun reset() {
        step = 0; files = emptyList(); output = null; corrections = emptyMap(); removedRefs = emptySet(); ignored = emptySet(); readErrors = emptyList()
        selected = emptySet(); name = ""; template = null; base = null; baseFileIds = emptySet(); existingRows = emptyList(); mode = IncMode.AJOUTER
        candidates = emptyList()
    }

    /** Étape 1 → 2 : lecture des fichiers et proposition des correspondances. */
    fun analyse(all: List<ImportedFile>, onError: (String) -> Unit) {
        val t = template ?: return onError("Choisissez un modèle")
        val chosen = all.filter { it.id in selected }
        if (chosen.isEmpty()) return onError("Sélectionnez au moins un fichier")
        viewModelScope.launch {
            progress = 0f; progressLabel = "Lecture des fichiers…"
            try {
                loadEstablishments()
                val memory = repo.memoryFor(t.id)
                val states = ArrayList<FileState>()
                val errors = ArrayList<Anomaly>()
                chosen.forEachIndexed { i, f ->
                    progressLabel = "Lecture de ${f.displayName}…"
                    try {
                        val table = repo.readSource(f)
                        val a = withContext(Dispatchers.Default) { Compiler.analyse(columns, SourceInput(f.id, f.displayName, table), memory) }
                        val plan = Compiler.defaultPlan(a)
                        states += FileState(f, a, plan.mapping, emptySet(), plan.dateOrders, emptySet(), emptyMap(),
                            estColumn = EstablishmentDetector.column(columns),
                            // Abréviation trouvée dans le fichier : remplacée par le nom officiel de la liste
                            fixedValues = plan.fixedValues.mapValues { (_, v) -> recognizeEstablishment(v) ?: v })
                    } catch (e: Exception) {
                        errors += Anomaly(f.displayName, null, null, null, AnomalyKind.ERREUR_LECTURE, e.message ?: "Lecture impossible")
                    }
                    progress = (i + 1f) / chosen.size
                }
                files = states; readErrors = errors
                if (states.isEmpty()) onError("Aucun fichier n'a pu être lu") else step = 1
            } finally { progress = null }
        }
    }

    private fun update(i: Int, f: (FileState) -> FileState) { files = files.toMutableList().also { it[i] = f(it[i]) } }

    fun setMapping(fi: Int, ti: Int, si: Int?) = update(fi) { it.copy(mapping = it.mapping + (ti to si), confirmed = it.confirmed + ti) }
    fun confirm(fi: Int, ti: Int) = update(fi) { it.copy(confirmed = it.confirmed + ti) }
    fun confirmAll(fi: Int) = update(fi) { s -> s.copy(confirmed = s.confirmed + columns.indices) }

    /**
     * Valide d'un coup toutes les propositions : correspondances probables confirmées,
     * dates lues dans l'ordre détecté (jj/mm par défaut), colonnes supplémentaires ignorées.
     * Action explicite de l'utilisateur, jamais automatique.
     */
    fun acceptAll() {
        files = files.map { s ->
            val dates = s.analysis.dateDetections.keys.filter { s.dateNeedsChoice(it) }
            s.copy(
                confirmed = s.confirmed + columns.indices,
                dateOrders = s.dateOrders + dates.associateWith { s.dateOrders[it] ?: DateOrder.DAY_FIRST },
                dateChosen = s.dateChosen + dates,
                extras = s.extras + s.unusedHeaders().filter { it !in s.extras }.associateWith { false },
            )
        }
    }
    fun setDateOrder(fi: Int, ti: Int, o: DateOrder) = update(fi) { it.copy(dateOrders = it.dateOrders + (ti to o), dateChosen = it.dateChosen + ti) }
    /** Nom de l'établissement saisi ou corrigé par l'utilisateur pour un fichier. */
    fun setEstablishment(fi: Int, value: String) = update(fi) { s ->
        val ti = s.estColumn ?: return@update s
        s.copy(fixedValues = s.fixedValues + (ti to (recognizeEstablishment(value) ?: value)), estLeftEmpty = false)
    }
    fun leaveEstablishmentEmpty(fi: Int) = update(fi) { s ->
        val ti = s.estColumn ?: return@update s
        s.copy(fixedValues = s.fixedValues - ti, estLeftEmpty = true)
    }

    /** Propositions de la liste des établissements, les plus proches du texte saisi ou du nom du fichier. */
    fun establishmentSuggestions(fi: Int, typed: String): List<String> {
        val s = files.getOrNull(fi) ?: return emptyList()
        val col = s.estColumn?.let { columns.getOrNull(it) } ?: return emptyList()
        val ref = TypeConverter.key(typed.ifBlank { TypeConverter.fileLabel(s.file.displayName) })
        return (establishmentNames.ifEmpty { col.listCanonical }).sortedByDescending { c ->
            val k = TypeConverter.key(c)
            if (typed.isNotBlank() && k.contains(TypeConverter.key(typed))) 2.0 else Similarity.ratio(k, ref)
        }.take(5)
    }

    fun ignoreExtra(fi: Int, header: String) = update(fi) { it.copy(extras = it.extras + (header to false)) }

    /** Ajoute une colonne supplémentaire au modèle (après validation de l'utilisateur). */
    fun addExtraToTemplate(fi: Int, header: String, onDone: (String) -> Unit) {
        val t = template ?: return
        val st = files[fi]
        val si = st.headers.indexOf(header)
        val sample = st.analysis.input.table.rows.take(200).map { st.analysis.input.table.cell(it, si) }
        val newCol = ColumnDef(header, TypeConverter.guessType(header, sample))
        viewModelScope.launch {
            val newCols = columns + newCol
            if (t.id > 0) repo.saveTemplate(t.id, t.name, t.columns + newCol)
            if (t.id > 0) template = repo.template(t.id) ?: t
            columns = newCols
            val ti = newCols.size - 1
            files = files.mapIndexed { i, s ->
                // Dans les autres fichiers, seule une colonne de même nom est associée d'office
                val match = if (i == fi) si else s.headers.indexOfFirst { ColumnMatcher.normalize(it) == ColumnMatcher.normalize(header) }.takeIf { it >= 0 }
                val newMatches = s.analysis.match.matches + ColumnMatch(ti, match, if (match != null) MatchConfidence.EXACTE else MatchConfidence.AUCUNE, if (match != null) 1.0 else 0.0)
                s.copy(
                    analysis = s.analysis.copy(match = s.analysis.match.copy(matches = newMatches)),
                    mapping = s.mapping + (ti to match),
                    extras = if (i == fi) s.extras + (header to true) else s.extras,
                )
            }
            onDone("Colonne « $header » ajoutée au modèle (${newCol.type.label})")
        }
    }

    fun canReview(): Boolean = files.all { it.pendingCount(columns.size) == 0 }

    private fun plans(): List<FilePlan> = files.map { s ->
        FilePlan(
            input = s.analysis.input,
            mapping = s.mapping,
            dateOrders = s.dateOrders,
            uncertainDates = s.analysis.dateDetections.filter { (ti, d) -> d.conflict && ti !in s.dateChosen }.keys,
            ignoredExtras = s.unusedHeaders(),
            fixedValues = s.fixedValues.filter { (ti, v) -> s.mapping[ti] == null && v.isNotBlank() },
        )
    }

    /**
     * Colonne Établissement non rattachée à la liste du modèle : les abréviations reconnues
     * sont tout de même remplacées par le nom officiel.
     */
    private fun canonicalEstablishments(out: CompilationOutput): CompilationOutput {
        val ec = establishmentColumn ?: return out
        if (establishmentEntries.isEmpty() || columns[ec].listRef == ne.compilexcel.data.Repository.REF_ETABLISSEMENTS) return out
        return out.copy(rows = out.rows.map { r ->
            val v = r.values.getOrNull(ec) as? TypedValue.Text ?: return@map r
            val official = recognizeEstablishment(v.value)
            if (official == null || official == v.value) r else r.copy(values = r.values.toMutableList().also { it[ec] = TypedValue.Text(official) })
        })
    }

    /** Étape 2 → 3 : compilation d'essai pour l'écran de contrôle. */
    /** Ajout : les anciennes lignes d'un établissement présent dans les nouveaux fichiers sont remplacées. */
    var replaceSameEstablishment by mutableStateOf(true)
    /** Établissements dont les anciennes lignes ont été remplacées → nombre de lignes retirées. */
    var replaced by mutableStateOf<Map<String, Int>>(emptyMap()); private set

    fun review() {
        viewModelScope.launch {
            progress = 0f; progressLabel = "Contrôle des données…"
            try {
                val keys = Compiler.duplicateKeysOf(columns)
                val out = withContext(Dispatchers.Default) {
                    val compiled = Compiler.compile(columns, plans(), corrections, keys) { d, t -> progress = d.toFloat() / t }
                    val ec = establishmentColumn
                    var kept = existingRows
                    replaced = emptyMap()
                    if (base != null && mode == IncMode.AJOUTER && ec != null && replaceSameEstablishment) {
                        val (k, r) = Compiler.dropReplacedEstablishments(existingRows, compiled, ec, keys)
                        kept = k; replaced = r
                    }
                    val raw = if (base != null && mode == IncMode.AJOUTER) Compiler.mergeWithExisting(columns, kept, compiled, keys) else compiled
                    val toRemove = raw.rows.indices.filter { (raw.rows[it].fileId to raw.rows[it].lineNumber) in removedRefs }.toSet()
                    if (toRemove.isEmpty()) raw else Compiler.removeRows(raw, toRemove, keys)
                }
                output = canonicalEstablishments(out).copy(anomalies = readErrors + out.anomalies)
                step = 2
            } finally { progress = null }
        }
    }

    fun correct(a: Anomaly, value: String) {
        val st = files.firstOrNull { it.file.displayName == a.fileName } ?: return
        val ti = columns.indexOfFirst { it.name == a.column }
        if (ti < 0 || a.lineNumber == null) return
        corrections = corrections + (CellRef(st.file.id, a.lineNumber, ti) to value)
        review()
    }

    fun ignore(a: Anomaly) { ignored = ignored + anomalyKey(a) }
    fun unignore(a: Anomaly) { ignored = ignored - anomalyKey(a) }

    /** Supprime les lignes cochées après validation (jamais automatiquement). */
    fun removeRows(indices: Set<Int>) {
        val out = output ?: return
        removedRefs = removedRefs + indices.map { out.rows[it].fileId to out.rows[it].lineNumber }
        review()
    }

    fun save(onSaved: (Long) -> Unit, onError: (String) -> Unit) {
        val t = template ?: return
        val out = output ?: return
        viewModelScope.launch {
            progress = null; progressLabel = "Génération du fichier compilé…"
            progress = 0.5f
            try {
                val final = out.copy(anomalies = out.anomalies.filterNot { anomalyKey(it) in ignored })
                val newIds = files.map { it.file.id }
                val b = base
                val id = if (b == null) repo.saveCompilation(name, t, final, newIds)
                else {
                    val label = when (mode) {
                        IncMode.AJOUTER -> "Ajout de ${newIds.size} fichier(s)"
                        IncMode.REMPLACER -> "Remplacement par ${newIds.size} fichier(s)"
                        IncMode.RECOMPILER -> "Recompilation de ${newIds.size} fichier(s)"
                    }
                    val ids = if (mode == IncMode.AJOUTER) (baseFileIds + newIds).toList() else newIds
                    repo.saveCompilation(name, t, final, ids, base = b, label = label)
                }
                // Mémorisation des correspondances vérifiées (hors noms identiques)
                for (s in files) for ((ti, si) in s.mapping) {
                    if (si == null || ti >= columns.size) continue
                    if (s.confidence(ti) == MatchConfidence.EXACTE || t.id == 0L) continue
                    repo.memorize(t.id, s.headers[si], columns[ti].name)
                }
                onSaved(id)
                reset()
            } catch (e: Exception) {
                onError("Échec de l'enregistrement : ${e.message}")
            } finally { progress = null }
        }
    }
}
