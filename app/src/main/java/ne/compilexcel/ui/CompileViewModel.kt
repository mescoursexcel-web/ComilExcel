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

    fun pendingCount(templateSize: Int) =
        (0 until templateSize).count { needsConfirmation(it) || dateNeedsChoice(it) } + unusedHeaders().count { it !in extras }

    /** Ce qui reste à décider pour ce fichier, en clair. */
    fun pendingItems(cols: List<ColumnDef>): List<String> = buildList {
        cols.indices.filter { needsConfirmation(it) }.forEach { add("confirmer la colonne « ${cols[it].name} » (${headers[mapping[it]!!]})") }
        cols.indices.filter { dateNeedsChoice(it) }.forEach { add("préciser l'ordre jour/mois des dates de « ${cols[it].name} »") }
        unusedHeaders().filter { it !in extras }.forEach { add("ignorer ou ajouter la colonne supplémentaire « $it »") }
    }

    fun unusedHeaders(): List<String> {
        val used = mapping.values.filterNotNull().toSet()
        return headers.indices.filter { it !in used && headers[it].isNotBlank() }.map { headers[it] }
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

    fun anomalyKey(a: Anomaly) = "${a.fileName}|${a.lineNumber}|${a.column}|${a.kind}"

    fun chooseTemplate(t: TemplateEntity) {
        template = t; columns = t.columns
        if (name.isBlank()) name = "Compilation ${t.name}"
    }

    fun reset() {
        step = 0; files = emptyList(); output = null; corrections = emptyMap(); removedRefs = emptySet(); ignored = emptySet(); readErrors = emptyList()
        selected = emptySet(); name = ""; template = null
    }

    /** Étape 1 → 2 : lecture des fichiers et proposition des correspondances. */
    fun analyse(all: List<ImportedFile>, onError: (String) -> Unit) {
        val t = template ?: return onError("Choisissez un modèle")
        val chosen = all.filter { it.id in selected }
        if (chosen.isEmpty()) return onError("Sélectionnez au moins un fichier")
        viewModelScope.launch {
            progress = 0f; progressLabel = "Lecture des fichiers…"
            try {
                val memory = repo.memoryFor(t.id)
                val states = ArrayList<FileState>()
                val errors = ArrayList<Anomaly>()
                chosen.forEachIndexed { i, f ->
                    progressLabel = "Lecture de ${f.displayName}…"
                    try {
                        val table = repo.readSource(f)
                        val a = withContext(Dispatchers.Default) { Compiler.analyse(columns, SourceInput(f.id, f.displayName, table), memory) }
                        val plan = Compiler.defaultPlan(a)
                        states += FileState(f, a, plan.mapping, emptySet(), plan.dateOrders, emptySet(), emptyMap())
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
            repo.saveTemplate(t.id, t.name, newCols)
            template = repo.template(t.id); columns = newCols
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
        )
    }

    /** Étape 2 → 3 : compilation d'essai pour l'écran de contrôle. */
    fun review() {
        viewModelScope.launch {
            progress = 0f; progressLabel = "Contrôle des données…"
            try {
                val keys = columns.indices.filter { columns[it].duplicateKey }
                val out = withContext(Dispatchers.Default) {
                    val raw = Compiler.compile(columns, plans(), corrections, keys) { d, t -> progress = d.toFloat() / t }
                    val toRemove = raw.rows.indices.filter { (raw.rows[it].fileId to raw.rows[it].lineNumber) in removedRefs }.toSet()
                    if (toRemove.isEmpty()) raw else Compiler.removeRows(raw, toRemove, keys)
                }
                output = out.copy(anomalies = readErrors + out.anomalies)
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
                val id = repo.saveCompilation(name, t, final, files.map { it.file.id })
                // Mémorisation des correspondances vérifiées (hors noms identiques)
                for (s in files) for ((ti, si) in s.mapping) {
                    if (si == null || ti >= columns.size) continue
                    if (s.confidence(ti) == MatchConfidence.EXACTE) continue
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
