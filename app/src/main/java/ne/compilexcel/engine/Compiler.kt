package ne.compilexcel.engine

import java.io.File

/** Fichier source prêt à compiler. */
data class SourceInput(val fileId: Long, val fileName: String, val table: SourceTable)

/** Analyse d'un fichier par rapport au modèle, présentée à l'écran de contrôle. */
data class FileAnalysis(
    val input: SourceInput,
    val match: MatchResult,
    /** Pour chaque colonne Date du modèle (index modèle) : ordre jour/mois détecté. */
    val dateDetections: Map<Int, DateOrderDetection>,
    /** Colonne Établissement du modèle absente du fichier : index de cette colonne et nom trouvé dans le fichier. */
    val establishmentColumn: Int? = null,
    val establishment: EstablishmentGuess? = null,
    /** Colonnes du fichier entièrement vides (ignorées sans rien demander). */
    val emptyColumns: Set<Int> = emptySet(),
) {
    val rowCount get() = input.table.rows.size
    val extraHeaders get() = match.extraSourceColumns.map { input.table.headers[it] }
}

/** Ce que l'utilisateur a validé pour un fichier. */
data class FilePlan(
    val input: SourceInput,
    /** index colonne modèle → index colonne fichier (null = absente). */
    val mapping: Map<Int, Int?>,
    val dateOrders: Map<Int, DateOrder> = emptyMap(),
    /** Colonnes de dates où l'ordre reste incertain : les dates ambiguës seront signalées. */
    val uncertainDates: Set<Int> = emptySet(),
    val ignoredExtras: List<String> = emptyList(),
    /** Valeur donnée à toutes les lignes pour une colonne absente du fichier (ex. nom de l'établissement). */
    val fixedValues: Map<Int, String> = emptyMap(),
)

/** Correction saisie par l'utilisateur pour une cellule (fichier, ligne, colonne du modèle). */
data class CellRef(val fileId: Long, val lineNumber: Int, val templateIndex: Int)

data class CompiledRow(val values: List<TypedValue>, val fileId: Long, val fileName: String, val lineNumber: Int)

data class DuplicateGroup(val key: String, val rowIndices: List<Int>)

data class CompilationOutput(
    val columns: List<ColumnDef>,
    val rows: List<CompiledRow>,
    val anomalies: List<Anomaly>,
    val duplicates: List<DuplicateGroup>,
    val emptyRowsRemoved: Int,
) {
    val duplicateCount get() = duplicates.sumOf { it.rowIndices.size - 1 }
    fun toSheet(name: String = "Compilation") = SheetSpec(name, columns, rows.map { it.values })
}

object Compiler {

    /** Lit un fichier (.xlsx, .xls, .csv) et retourne son tableau principal. */
    fun readTable(file: File, displayName: String = file.name, xlsReader: SpreadsheetReader? = null): SourceTable {
        val ext = displayName.substringAfterLast('.', "").lowercase()
        val sheets = when (ext) {
            "xlsx", "xlsm" -> XlsxReader.read(file)
            "csv", "txt" -> CsvReader.read(file)
            "xls" -> (xlsReader ?: throw ReadException("Lecture .xls indisponible")).read(file)
            else -> throw ReadException("Format non pris en charge : .$ext")
        }
        return TableExtractor.firstTable(sheets) ?: throw ReadException("Aucun tableau trouvé dans le fichier")
    }

    fun analyse(template: List<ColumnDef>, input: SourceInput, memory: Map<String, String>): FileAnalysis {
        val t = input.table
        // Colonnes du fichier sans aucune donnée (« Colonne 7 » vide) : ni associées au modèle, ni proposées en supplément
        val emptyCols = t.headers.indices.filter { i -> t.rows.none { !t.cell(it, i).isBlank() } }.toSet()
        val raw = ColumnMatcher.match(template, t.headers, memory)
        val match = if (emptyCols.isEmpty()) raw else MatchResult(
            raw.matches.map { if (it.sourceIndex in emptyCols) ColumnMatch(it.templateIndex, null, MatchConfidence.AUCUNE, 0.0) else it },
            raw.extraSourceColumns.filter { it !in emptyCols },
        )
        val dates = HashMap<Int, DateOrderDetection>()
        for (m in match.matches) {
            if (template[m.templateIndex].type != ColumnType.DATE || m.sourceIndex == null) continue
            val values = input.table.rows.map { input.table.cell(it, m.sourceIndex) }
            dates[m.templateIndex] = TypeConverter.detectDateOrder(values)
        }
        // Colonne Établissement absente : on cherche le nom dans le titre, la feuille, le nom du fichier
        val estCol = EstablishmentDetector.column(template)?.takeIf { ti -> match.matches.firstOrNull { it.templateIndex == ti }?.sourceIndex == null }
        val guess = estCol?.let { EstablishmentDetector.detect(input.table, input.fileName, template[it]) }
        return FileAnalysis(input, match, dates, estCol, guess, emptyCols)
    }

    /** Plan par défaut issu de l'analyse (les correspondances probables doivent être confirmées dans l'interface). */
    fun defaultPlan(a: FileAnalysis): FilePlan = FilePlan(
        input = a.input,
        mapping = a.match.matches.associate { it.templateIndex to it.sourceIndex },
        dateOrders = a.dateDetections.mapValues { it.value.order },
        uncertainDates = a.dateDetections.filter { it.value.conflict }.keys,
        ignoredExtras = a.extraHeaders,
        fixedValues = if (a.establishmentColumn != null && a.establishment != null) mapOf(a.establishmentColumn to a.establishment.value) else emptyMap(),
    )

    fun compile(
        template: List<ColumnDef>,
        plans: List<FilePlan>,
        corrections: Map<CellRef, String> = emptyMap(),
        duplicateKeys: List<Int> = duplicateKeysOf(template),
        progress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): CompilationOutput {
        val rows = ArrayList<CompiledRow>()
        val anomalies = ArrayList<Anomaly>()
        var emptyRemoved = 0
        val total = plans.sumOf { it.input.table.rows.size }.coerceAtLeast(1)
        var done = 0

        for (plan in plans) {
            val t = plan.input.table
            val fname = plan.input.fileName
            for ((ti, col) in template.withIndex()) {
                if (plan.mapping[ti] == null && plan.fixedValues[ti].isNullOrBlank() && col.auto == AutoFill.AUCUN && !isOrderColumn(col)) anomalies += Anomaly(
                    fname, null, col.name, null,
                    if (col.required) AnomalyKind.OBLIGATOIRE_MANQUANTE else AnomalyKind.COLONNE_ABSENTE,
                    if (col.required) "Colonne obligatoire absente du fichier : cellules laissées vides"
                    else "Colonne absente du fichier : cellules laissées vides",
                )
            }
            for (extra in plan.ignoredExtras) anomalies += Anomaly(
                fname, t.headerLine, extra, null, AnomalyKind.COLONNE_NON_RECONNUE, "Colonne du fichier ignorée (absente du modèle)",
            )
            var footerSeen = false
            val mappedCols = plan.mapping.values.filterNotNull().distinct()
            // Bloc de signature en fin de tableau : dernières lignes avec au plus une case utile (« Le Proviseur », nom du signataire)
            val trailingFooter = HashSet<Int>()
            if (template.size >= 3 && t.rows.size >= 3) for (r in t.rows.asReversed()) {
                // Lignes vides ou seulement numérotées (canevas prénuméroté) : traitées plus loin comme lignes vides
                if (r.cells.all { it.isBlank() || it is RawValue.Number }) continue
                if (mappedCols.count { !t.cell(r, it).isBlank() } <= 1) trailingFooter += r.lineNumber else break
            }
            val headerKeys = t.headers.map { TypeConverter.compactKey(it) }
            for (row in t.rows) {
                done++
                if (done % 500 == 0) progress(done, total)
                if (row.cells.all { it.isBlank() }) { emptyRemoved++; continue }
                // Ligne d'en-têtes répétée en haut de chaque page imprimée (« N° | NOMS ET PRENOMS | Sexe… »)
                val sameAsHeader = row.cells.indices.count { i -> !row.cells[i].isBlank() && headerKeys.getOrNull(i)?.let { it.isNotEmpty() && it == TypeConverter.compactKey(row.cells[i].display()) } == true }
                if (sameAsHeader >= maxOf(2, headerKeys.count { it.isNotEmpty() && !it.startsWith("colonne") } / 2)) {
                    anomalies += Anomaly(fname, row.lineNumber, null, row.cells.filterNot { it.isBlank() }.joinToString(" | ") { it.display() },
                        AnomalyKind.LIGNE_HORS_TABLEAU, "En-têtes répétés (nouvelle page) : ligne non reprise")
                    continue
                }
                // Mentions de bas de page (« Fait à Niamey le… », « L'Inspecteur », signature) : hors du tableau
                val filled = row.cells.count { !it.isBlank() }
                val filledMapped = mappedCols.count { !t.cell(row, it).isBlank() }
                val isFooter = filled <= 3 && row.cells.any { !it.isBlank() && isFooterText(it.display()) }
                if (isFooter) footerSeen = true
                if (isFooter || row.lineNumber in trailingFooter || (footerSeen && filledMapped <= 1 && template.size >= 3)) {
                    anomalies += Anomaly(fname, row.lineNumber, null, row.cells.filterNot { it.isBlank() }.joinToString(" | ") { it.display() },
                        AnomalyKind.LIGNE_HORS_TABLEAU, "Mention de bas de page ou signature : non reprise dans la compilation")
                    continue
                }
                if (filledMapped >= 2) footerSeen = false
                val values = ArrayList<TypedValue>(template.size)
                val rowAnomalies = ArrayList<Anomaly>()
                var anyValue = false
                for ((ti, col) in template.withIndex()) {
                    val si = plan.mapping[ti]
                    val override = corrections[CellRef(plan.input.fileId, row.lineNumber, ti)]
                    val fixed = plan.fixedValues[ti]?.takeIf { it.isNotBlank() }
                    val raw = when {
                        override != null -> if (override.isBlank()) RawValue.Empty else RawValue.Text(override)
                        si == null && fixed != null -> RawValue.Text(fixed)
                        si == null -> RawValue.Empty
                        else -> t.cell(row, si)
                    }
                    val conv = TypeConverter.convert(raw, col, plan.dateOrders[ti] ?: DateOrder.DAY_FIRST, ti in plan.uncertainDates)
                    values += conv.value
                    // Le N° d'ordre seul ne fait pas une ligne : les canevas sont souvent prénumérotés jusqu'en bas
                    if (conv.value != TypedValue.Empty && col.auto == AutoFill.AUCUN && !isOrderColumn(col) && !(si == null && fixed != null && override == null)) anyValue = true
                    if (conv.kind != null) rowAnomalies += Anomaly(fname, row.lineNumber, col.name, raw.display(), conv.kind, conv.message ?: conv.kind.label, conv.suggestion)
                    else if (col.required && conv.value == TypedValue.Empty && si != null)
                        rowAnomalies += Anomaly(fname, row.lineNumber, col.name, "", AnomalyKind.VALEUR_VIDE, "Valeur obligatoire manquante")
                }
                // Ligne dont seules des colonnes hors modèle sont remplies : on la compte comme vide
                if (!anyValue) { emptyRemoved++; continue }
                fillAuto(template, values, fname, row.lineNumber, rowAnomalies)
                anomalies += rowAnomalies
                rows += CompiledRow(values, plan.input.fileId, fname, row.lineNumber)
            }
        }
        progress(total, total)
        return finish(template, rows, anomalies, duplicateKeys, emptyRemoved)
    }

    /** Renumérotation de la colonne N° et détection des doublons sur l'ensemble des lignes. */
    fun finish(template: List<ColumnDef>, rows: MutableList<CompiledRow>, anomalies: MutableList<Anomaly>, duplicateKeys: List<Int>, emptyRemoved: Int): CompilationOutput {
        harmonize(template, rows)
        template.indices.filter { isOrderColumn(template[it]) }.forEach { ci ->
            rows.forEachIndexed { i, r -> rows[i] = r.copy(values = r.values.toMutableList().also { it[ci] = TypedValue.Number(i + 1.0) }) }
        }
        val dups = findDuplicates(rows, duplicateKeys)
        for (g in dups) {
            val first = rows[g.rowIndices.first()]
            for (idx in g.rowIndices.drop(1)) {
                val r = rows[idx]
                anomalies += Anomaly(
                    r.fileName, r.lineNumber, duplicateKeys.joinToString(" + ") { template[it].name }, g.key.replace('\u0001', ' '),
                    AnomalyKind.DOUBLON_POTENTIEL,
                    "Doublon potentiel de la ligne ${first.lineNumber} (${first.fileName})",
                    "Supprimer cette ligne après vérification",
                )
            }
        }
        return CompilationOutput(template, rows, anomalies, dups, emptyRemoved)
    }

    /** Colonnes harmonisées : texte libre, listes et noms de lieux ou d'établissements (pas les noms de personnes). */
    fun isHarmonized(c: ColumnDef): Boolean = when (c.type) {
        ColumnType.TEXTE, ColumnType.LISTE -> true
        ColumnType.NOMPROPRE -> !TypeConverter.isPersonNameColumn(c.name)
        else -> false
    }

    /**
     * Uniformise les variantes d'une même valeur venues de fichiers différents :
     * « Nigérienne », « Nigerienne », « Nigeriénne » et « NIGERIENNE » deviennent la forme la plus fréquente.
     * Retourne le nombre de cellules modifiées.
     */
    fun harmonize(template: List<ColumnDef>, rows: MutableList<CompiledRow>): Int {
        var changed = 0
        for ((ci, col) in template.withIndex()) {
            if (!isHarmonized(col)) continue
            val counts = HashMap<String, HashMap<String, Int>>()
            for (r in rows) {
                val v = r.values.getOrNull(ci) as? TypedValue.Text ?: continue
                val k = TypeConverter.compactKey(v.value)
                if (k.isEmpty()) continue
                counts.getOrPut(k) { HashMap() }.merge(v.value, 1, Int::plus)
            }
            val best = counts.filterValues { it.size > 1 }.mapValues { (_, forms) ->
                // Forme la plus fréquente ; à égalité, celle qui porte des accents (Nigérienne plutôt que Nigerienne)
                forms.entries.maxWith(compareBy<Map.Entry<String, Int>> { it.value }.thenBy { e -> e.key.count { it.code > 127 } }).key
            }
            if (best.isEmpty()) continue
            rows.forEachIndexed { i, r ->
                val v = r.values.getOrNull(ci) as? TypedValue.Text ?: return@forEachIndexed
                val b = best[TypeConverter.compactKey(v.value)] ?: return@forEachIndexed
                if (b != v.value) {
                    rows[i] = r.copy(values = r.values.toMutableList().also { it[ci] = TypedValue.Text(b) })
                    changed++
                }
            }
        }
        return changed
    }

    /**
     * Critères de doublon : ceux cochés dans le modèle ; à défaut, la colonne du nom de la personne
     * (« Prénom et Nom »), pour qu'un élève inscrit deux fois soit signalé.
     */
    fun duplicateKeysOf(template: List<ColumnDef>): List<Int> {
        val person = template.indices.filter { template[it].type == ColumnType.NOMPROPRE && TypeConverter.isPersonNameColumn(template[it].name) }
        val chosen = template.indices.filter { template[it].duplicateKey }.ifEmpty { person.take(1) }
        // Le nom seul confond les homonymes (fréquents sur plusieurs milliers d'élèves) : on y ajoute la date de naissance
        val birth = template.indices.firstOrNull { template[it].type == ColumnType.DATE && TypeConverter.key(template[it].name).contains("naissance") }
        return if (birth != null && chosen.isNotEmpty() && chosen.all { it in person }) chosen + birth else chosen
    }

    /** Valeurs parasites d'une liste (mentions de bas de page, pointillés, textes trop longs) importées par erreur dans un modèle. */
    fun isJunkListValue(v: String): Boolean {
        val canon = v.substringBefore('=').trim()
        return canon.isEmpty() || canon.length > 60 || isFooterText(canon) || Regex("[.…_]{3,}").containsMatchIn(canon)
    }

    /** Liste du sexe par défaut, avec les écritures courantes. */
    val SEX_LIST = listOf("F = Féminin, Fille, Femme, Fém", "M = Masculin, Garçon, Garcon, Homme, Masc")

    fun isSexColumn(c: ColumnDef): Boolean = TypeConverter.key(c.name).split(' ').any { it == "sexe" || it == "genre" }

    /**
     * Nettoie les listes d'un modèle avant compilation : valeurs parasites retirées et,
     * pour la colonne Sexe, F et M toujours acceptés (avec Féminin, Masculin, Fille, Garçon…).
     */
    fun cleanTemplate(cols: List<ColumnDef>): List<ColumnDef> = cols.map { c ->
        if (c.type != ColumnType.LISTE || c.listValues.isEmpty()) return@map c
        var list = c.listValues.filterNot { isJunkListValue(it) }
        if (isSexColumn(c)) {
            val keys = TypeConverter.listAliases(list).keys
            list = list + SEX_LIST.filter { TypeConverter.compactKey(it.substringBefore('=')) !in keys }
        }
        c.copy(listValues = list)
    }

    /** Remplit les colonnes calculées restées vides. */
    fun fillAuto(template: List<ColumnDef>, values: MutableList<TypedValue>, fileName: String, line: Int, anomalies: MutableList<Anomaly>) {
        for ((ti, col) in template.withIndex()) {
            if (col.auto == AutoFill.AUCUN || values[ti] != TypedValue.Empty) continue
            val from = col.autoFrom?.let { n -> template.indexOfFirst { it.name == n } }?.takeIf { it >= 0 }?.let { values[it].display() }
            val text: String? = when (col.auto) {
                AutoFill.STATUT_AGENT -> from?.let { TypeConverter.agentKind(it)?.label }
                AutoFill.SEXE_TITRE -> from?.let { TypeConverter.sexFromTitle(it) }
                AutoFill.NOM_FICHIER ->
                    if (col.type == ColumnType.LISTE && col.listValues.isNotEmpty()) TypeConverter.findInText(fileName, col.listValues) ?: TypeConverter.fileLabel(fileName)
                    else TypeConverter.fileLabel(fileName)
                // listValues contient « Public = établissement1, abréviation… » (préparé à partir du référentiel)
                AutoFill.STATUT_ETABLISSEMENT -> from?.let { f ->
                    TypeConverter.listAliases(col.listValues)[TypeConverter.compactKey(f)] ?: TypeConverter.findInText(f, col.listValues)
                }
                AutoFill.AUCUN -> null
            }
            if (text.isNullOrBlank()) continue
            val conv = TypeConverter.convert(RawValue.Text(text), col)
            values[ti] = conv.value
            if (conv.kind != null) anomalies += Anomaly(fileName, line, col.name, text, conv.kind, (conv.message ?: conv.kind.label) + " (valeur calculée)", conv.suggestion)
        }
    }

    /**
     * Compilation incrémentale : lignes déjà compilées + nouvelles lignes.
     * Les doublons sont recherchés sur l'ensemble ; seules les anomalies des nouveaux fichiers sont reprises.
     */
    fun mergeWithExisting(template: List<ColumnDef>, existing: List<List<TypedValue>>, added: CompilationOutput, duplicateKeys: List<Int>): CompilationOutput {
        val rows = ArrayList<CompiledRow>(existing.size + added.rows.size)
        existing.forEachIndexed { i, v -> rows += CompiledRow(v, EXISTING_FILE_ID, EXISTING_FILE_NAME, i + 2) }
        rows += added.rows
        val anomalies = added.anomalies.filter { it.kind != AnomalyKind.DOUBLON_POTENTIEL }.toMutableList()
        val out = finish(template, rows, anomalies, duplicateKeys, added.emptyRowsRemoved)
        // Seuls les doublons qui concernent les nouveaux fichiers sont signalés : ceux de la compilation précédente l'ont déjà été
        return out.copy(
            duplicates = out.duplicates.filter { g -> g.rowIndices.any { out.rows[it].fileId != EXISTING_FILE_ID } },
            anomalies = out.anomalies.filterNot { it.kind == AnomalyKind.DOUBLON_POTENTIEL && it.fileName == EXISTING_FILE_NAME },
        )
    }

    /**
     * Ajout d'un fichier dont l'établissement figure déjà dans la compilation (liste corrigée ou renvoyée) :
     * les anciennes lignes de cet établissement sont retirées et remplacées par les nouvelles.
     * Renvoie les lignes conservées et, pour chaque établissement remplacé, le nombre d'anciennes lignes retirées.
     */
    fun dropReplacedEstablishments(
        existing: List<List<TypedValue>>, added: CompilationOutput, estColumn: Int, duplicateKeys: List<Int> = emptyList(),
    ): Pair<List<List<TypedValue>>, Map<String, Int>> {
        val newEst = added.rows.map { it.values.getOrElse(estColumn) { TypedValue.Empty }.display() }.filter { it.isNotBlank() }
            .associateBy { TypeConverter.compactKey(it) }
        if (newEst.isEmpty()) return existing to emptyMap()
        // Anciennes lignes compilées sans établissement mais identiques à une nouvelle ligne (même élève) : remplacées aussi
        val newKeys = HashMap<String, String>()
        if (duplicateKeys.isNotEmpty()) for (r in added.rows) {
            val est = r.values.getOrElse(estColumn) { TypedValue.Empty }.display()
            duplicateKey(r.values, duplicateKeys)?.let { if (est.isNotBlank()) newKeys[it] = est }
        }
        val removed = LinkedHashMap<String, Int>()
        val kept = existing.filter { r ->
            val est = r.getOrElse(estColumn) { TypedValue.Empty }.display()
            val name = if (est.isNotBlank()) newEst[TypeConverter.compactKey(est)]
                else duplicateKey(r, duplicateKeys)?.let { newKeys[it] }
            if (name != null) { removed[name] = (removed[name] ?: 0) + 1; false } else true
        }
        return kept to removed
    }

    const val EXISTING_FILE_ID = -1L
    const val EXISTING_FILE_NAME = "Compilation précédente"

    /** Relit les lignes d'un classeur produit par l'application (1re ligne = en-têtes). */
    fun typedRows(sheet: RawSheet, width: Int): List<List<TypedValue>> = sheet.rows.drop(1).map { r ->
        (0 until width).map { i ->
            when (val v = r.cells.getOrElse(i) { RawValue.Empty }) {
                RawValue.Empty -> TypedValue.Empty
                is RawValue.Number -> TypedValue.Number(v.value)
                is RawValue.DateValue -> TypedValue.DateValue(v.value)
                is RawValue.Text -> if (v.value.isEmpty()) TypedValue.Empty else TypedValue.Text(v.value)
                is RawValue.Bool -> TypedValue.Text(if (v.value) "Oui" else "Non")
            }
        }
    }

    private val FOOTER = Regex("^(fait a|fait le|fait au|l inspecteur|inspecteur|le directeur|la directrice|le principal|la principale|le proviseur|le provieur|proviseur|le fondateur|la fondatrice|le promoteur|la promotrice|le responsable|la responsable|le chef|la cheffe|le secretaire|le president|signature|signe|visa|cachet|certifie|arrete|ampliation|p o|pour le|pour la|le censeur|le surveillant general)\\b")

    fun isFooterText(s: String): Boolean = FOOTER.containsMatchIn(TypeConverter.key(s))

    private val ORDER_NAMES = setOf("n", "no", "n o", "num", "numero", "n ordre", "no ordre", "n d ordre", "numero d ordre", "ordre", "n de ligne")

    fun isOrderColumn(c: ColumnDef): Boolean = c.type == ColumnType.ENTIER && TypeConverter.key(c.name) in ORDER_NAMES

    fun duplicateKey(values: List<TypedValue>, keys: List<Int>): String? {
        val parts = keys.map { values.getOrElse(it) { TypedValue.Empty }.display().let(TypeConverter::key) }
        // Premier critère vide (nom absent) : la date seule ne suffit pas à parler de doublon
        return if (parts.isEmpty() || parts.first().isEmpty()) null else parts.joinToString("\u0001")
    }

    fun findDuplicates(rows: List<CompiledRow>, keys: List<Int>): List<DuplicateGroup> {
        if (keys.isEmpty()) return emptyList()
        val groups = LinkedHashMap<String, MutableList<Int>>()
        rows.forEachIndexed { i, r -> duplicateKey(r.values, keys)?.let { groups.getOrPut(it) { ArrayList() } += i } }
        return groups.filter { it.value.size > 1 }.map { DuplicateGroup(it.key, it.value) }
    }

    /** Retire les lignes validées par l'utilisateur (doublons confirmés) et recalcule les doublons. */
    fun removeRows(out: CompilationOutput, removed: Set<Int>, duplicateKeys: List<Int>): CompilationOutput {
        val removedRefs = removed.map { out.rows[it] }.map { it.fileName to it.lineNumber }.toSet()
        val rows = out.rows.filterIndexed { i, _ -> i !in removed }
        val anomalies = out.anomalies.filterNot {
            it.kind == AnomalyKind.DOUBLON_POTENTIEL || (it.lineNumber != null && (it.fileName to it.lineNumber) in removedRefs)
        }.toMutableList()
        val dups = findDuplicates(rows, duplicateKeys)
        for (g in dups) {
            val first = rows[g.rowIndices.first()]
            for (idx in g.rowIndices.drop(1)) {
                val r = rows[idx]
                anomalies += Anomaly(r.fileName, r.lineNumber, duplicateKeys.joinToString(" + ") { out.columns[it].name }, g.key.replace('\u0001', ' '),
                    AnomalyKind.DOUBLON_POTENTIEL, "Doublon potentiel de la ligne ${first.lineNumber} (${first.fileName})", "Supprimer cette ligne après vérification")
            }
        }
        return out.copy(rows = rows, anomalies = anomalies, duplicates = dups)
    }

    /** Feuille du rapport d'anomalies (fichier distinct du fichier compilé). */
    fun anomalySheet(anomalies: List<Anomaly>): SheetSpec {
        val cols = listOf(
            ColumnDef("Fichier source"), ColumnDef("N° de ligne", ColumnType.ENTIER), ColumnDef("Colonne"),
            ColumnDef("Valeur"), ColumnDef("Nature de l'anomalie"), ColumnDef("Détail"), ColumnDef("Proposition de correction"),
        )
        val rows = anomalies.map { a ->
            listOf(
                TypedValue.Text(a.fileName),
                a.lineNumber?.let { TypedValue.Number(it.toDouble()) } ?: TypedValue.Empty,
                a.column?.let { TypedValue.Text(it) } ?: TypedValue.Empty,
                a.value?.takeIf { it.isNotEmpty() }?.let { TypedValue.Text(it) } ?: TypedValue.Empty,
                TypedValue.Text(a.kind.label),
                TypedValue.Text(a.message),
                a.suggestion?.let { TypedValue.Text(it) } ?: TypedValue.Empty,
            )
        }
        return SheetSpec("Anomalies", cols, rows)
    }

    /** Construit un modèle à partir des en-têtes d'un fichier Excel existant (le fichier n'est pas modifié). */
    fun templateFromTable(t: SourceTable): List<ColumnDef> = t.headers.mapIndexed { i, h ->
        val sample = t.rows.take(200).map { t.cell(it, i) }
        val type = TypeConverter.guessType(h, sample)
        val listValues = if (type == ColumnType.LISTE && TypeConverter.key(h).split(' ').any { it == "sexe" || it == "genre" }) SEX_LIST
        else if (type == ColumnType.LISTE) {
            // Toutes les lignes ; pour chaque valeur, la graphie la plus fréquente (accentuée à égalité)
            t.rows.map { t.cell(it, i) }.filterNot { it.isBlank() }.map { TypeConverter.cleanSpaces(it.display()) }
                .groupBy { TypeConverter.compactKey(it) }.values
                .map { forms -> forms.groupingBy { it }.eachCount().entries.maxWith(compareBy<Map.Entry<String, Int>> { it.value }.thenBy { e -> e.key.count { it.code > 127 } }).key }
                .filterNot { isJunkListValue(it) }
                .take(40)
        } else emptyList()
        val person = type == ColumnType.NOMPROPRE && TypeConverter.isPersonNameColumn(h)
        ColumnDef(h, type, required = person, duplicateKey = person, listValues = listValues)
    }
}
