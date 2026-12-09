package ne.compilexcel.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import ne.compilexcel.engine.*
import org.apache.poi.hssf.usermodel.HSSFWorkbook
import org.apache.poi.ss.usermodel.Cell
import org.apache.poi.ss.usermodel.CellType
import org.apache.poi.ss.usermodel.DateUtil
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.UUID

/** Lecture des anciens classeurs .xls avec Apache POI (HSSF). */
object XlsReader : SpreadsheetReader {
    override fun read(file: File): List<RawSheet> = try {
        FileInputStream(file).use { input ->
            HSSFWorkbook(input).use { wb ->
                (0 until wb.numberOfSheets).map { si ->
                    val sheet = wb.getSheetAt(si)
                    val rows = ArrayList<SourceRow>()
                    for (row in sheet) {
                        val last = row.lastCellNum.toInt()
                        if (last <= 0) continue
                        val cells = (0 until last).map { convert(row.getCell(it)) }
                        if (cells.any { !it.isBlank() }) rows += SourceRow(row.rowNum + 1, cells)
                    }
                    RawSheet(sheet.sheetName, rows)
                }
            }
        }
    } catch (e: ReadException) {
        throw e
    } catch (e: Throwable) {
        // Throwable : une classe absente d'Android lèverait une LinkageError plutôt qu'une Exception
        throw ReadException("Fichier .xls illisible : ${e.message ?: e.javaClass.simpleName}. Enregistrez-le en .xlsx puis réimportez-le.", e)
    }

    private fun convert(cell: Cell?): RawValue {
        if (cell == null) return RawValue.Empty
        val type = if (cell.cellType == CellType.FORMULA) cell.cachedFormulaResultType else cell.cellType
        return when (type) {
            CellType.STRING -> cell.stringCellValue.let { if (it.isBlank()) RawValue.Empty else RawValue.Text(it) }
            CellType.NUMERIC ->
                if (DateUtil.isCellDateFormatted(cell)) RawValue.DateValue(cell.localDateTimeCellValue.toLocalDate())
                else RawValue.Number(cell.numericCellValue)
            CellType.BOOLEAN -> RawValue.Bool(cell.booleanCellValue)
            else -> RawValue.Empty
        }
    }
}

data class ImportReport(val imported: List<String>, val alreadyImported: List<String>, val errors: List<String>) {
    fun summary(): String = buildString {
        append("${imported.size} fichier(s) importé(s)")
        if (alreadyImported.isNotEmpty()) append(", ${alreadyImported.size} déjà importé(s)")
        if (errors.isNotEmpty()) append(", ${errors.size} refusé(s)")
    }
}

/** Tableau prêt à afficher (fichier importé ou résultat). */
data class ViewTable(val headers: List<String>, val rows: List<List<String>>)

class Repository(private val context: Context, val db: AppDatabase) {
    private val dao = db.dao()
    val importDir = File(context.filesDir, "imports").apply { mkdirs() }
    val compilationDir = File(context.filesDir, "compilations").apply { mkdirs() }

    /** Les chemins sont résolus par nom de fichier : une sauvegarde restaurée sur un autre téléphone reste valable. */
    private fun importFile(path: String) = File(importDir, File(path).name)
    private fun compFile(path: String) = File(compilationDir, File(path).name)

    val history = dao.history()
    val establishments = dao.establishments()
    val folders = dao.folders()

    suspend fun log(action: String, detail: String) = runCatching { dao.log(HistoryEntity(at = System.currentTimeMillis(), action = action, detail = detail)) }
    suspend fun clearHistory() = dao.clearHistory()

    val files: Flow<List<ImportedFile>> = dao.files()
    val templates: Flow<List<TemplateEntity>> = dao.templates()
    val compilations: Flow<List<CompilationEntity>> = dao.compilations()
    val stats: Flow<DashboardStats> = dao.stats()
    fun mappings(templateId: Long) = dao.mappings(templateId)

    // ------------------------------------------------------------------ Fichiers
    private fun queryName(uri: Uri): Pair<String, Long> {
        var name: String? = null
        var size = -1L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val si = c.getColumnIndex(OpenableColumns.SIZE)
                    if (ni >= 0) name = c.getString(ni)
                    if (si >= 0 && !c.isNull(si)) size = c.getLong(si)
                }
            }
        }
        val n = name ?: uri.lastPathSegment?.substringAfterLast('/') ?: "fichier"
        return n to size
    }

    private fun extensionFor(name: String, uri: Uri): String? {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext in setOf("xlsx", "xls", "csv", "xlsm")) return ext
        return when (context.contentResolver.getType(uri)) {
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
            "application/vnd.ms-excel" -> "xls"
            "text/csv", "text/comma-separated-values" -> "csv"
            else -> null
        }
    }

    suspend fun importUris(uris: List<Uri>, source: FileSource): ImportReport = withContext(Dispatchers.IO) {
        val ok = ArrayList<String>(); val dup = ArrayList<String>(); val err = ArrayList<String>()
        for (uri in uris.distinct()) {
            val (rawName, size) = queryName(uri)
            val ext = extensionFor(rawName, uri)
            if (ext == null) { err += "$rawName : format non accepté (xlsx, xls, csv)"; continue }
            val name = if (rawName.lowercase().endsWith(".$ext")) rawName else "$rawName.$ext"
            val tmp = File(importDir, "tmp_" + UUID.randomUUID())
            try {
                val md = MessageDigest.getInstance("SHA-256")
                var copied = 0L
                context.contentResolver.openInputStream(uri)?.use { input ->
                    tmp.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        while (true) {
                            val n = input.read(buf); if (n < 0) break
                            md.update(buf, 0, n); out.write(buf, 0, n); copied += n
                        }
                    }
                } ?: throw ReadException("Impossible d'ouvrir le fichier")
                val hash = md.digest().joinToString("") { "%02x".format(it) }
                if (dao.fileByHash(hash) != null) { tmp.delete(); dup += name; continue }
                val stored = File(importDir, "${UUID.randomUUID()}.$ext")
                if (!tmp.renameTo(stored)) { tmp.copyTo(stored, overwrite = true); tmp.delete() }
                var matched: Long? = null
                val (rows, error) = try {
                    val table = Compiler.readTable(stored, name, XlsReader)
                    // Modèle associé d'office : celui dont les colonnes correspondent le mieux aux en-têtes du fichier
                    matched = bestTemplate(table)?.first?.id
                    table.rows.size to null
                } catch (e: Exception) { 0 to (e.message ?: "Erreur de lecture") }
                dao.insertFile(
                    ImportedFile(
                        displayName = name, source = source.name, importedAt = System.currentTimeMillis(),
                        sizeBytes = if (size >= 0) size else copied, rowCount = rows, sha256 = hash,
                        storedPath = stored.absolutePath,
                        status = if (error == null) FileStatus.EN_ATTENTE.name else FileStatus.ERREUR.name, error = error,
                        templateId = matched,
                    )
                )
                if (error == null) ok += name else err += "$name : $error"
            } catch (e: Exception) {
                tmp.delete()
                err += "$name : ${e.message ?: "erreur"}"
            }
        }
        if (ok.isNotEmpty()) log("Importation", "${ok.size} fichier(s) (${source.label}) : " + ok.joinToString(", "))
        ImportReport(ok, dup, err)
    }

    suspend fun readSource(f: ImportedFile): SourceTable = withContext(Dispatchers.IO) {
        Compiler.readTable(importFile(f.storedPath), f.displayName, XlsReader)
    }

    /** Lit un fichier choisi par l'utilisateur sans l'importer (ex. modèle Excel). Le fichier n'est pas modifié. */
    suspend fun readExternal(uri: Uri): Pair<String, SourceTable> = withContext(Dispatchers.IO) {
        val (name, _) = queryName(uri)
        val ext = extensionFor(name, uri) ?: throw ReadException("Format non accepté (xlsx, xls, csv)")
        val tmp = File(context.cacheDir, "modele_${UUID.randomUUID()}.$ext")
        try {
            context.contentResolver.openInputStream(uri)?.use { i -> tmp.outputStream().use { i.copyTo(it) } }
                ?: throw ReadException("Impossible d'ouvrir le fichier")
            name to Compiler.readTable(tmp, "x.$ext", XlsReader)
        } finally { tmp.delete() }
    }

    suspend fun file(id: Long) = dao.file(id)

    suspend fun renameFile(f: ImportedFile, newName: String) {
        val ext = f.displayName.substringAfterLast('.', "")
        val clean = newName.trim().ifEmpty { return }
        val newName2 = if (ext.isNotEmpty() && !clean.lowercase().endsWith(".${ext.lowercase()}")) "$clean.$ext" else clean
        dao.updateFile(f.copy(displayName = newName2))
        log("Renommage", "${f.displayName} → $newName2")
    }

    /** Supprime la copie interne et la fiche. Les compilations déjà faites ne sont pas touchées. */
    suspend fun deleteFiles(list: List<ImportedFile>) = withContext(Dispatchers.IO) {
        list.forEach { importFile(it.storedPath).delete() }
        dao.deleteFiles(list.map { it.id })
        log("Suppression de fichiers", list.joinToString(", ") { it.displayName })
    }

    // ------------------------------------------------------------------ Modèles
    suspend fun template(id: Long) = dao.template(id)

    /** Enregistre un modèle. [renames] : ancien nom → nouveau nom, pour garder les correspondances. */
    suspend fun saveTemplate(id: Long, name: String, columns: List<ColumnDef>, renames: Map<String, String> = emptyMap()): Long {
        val now = System.currentTimeMillis()
        val json = Json.columnsTo(columns)
        return if (id == 0L) dao.insertTemplate(TemplateEntity(name = name.trim(), columnsJson = json, createdAt = now, updatedAt = now))
        else {
            val old = dao.template(id) ?: return dao.insertTemplate(TemplateEntity(name = name.trim(), columnsJson = json, createdAt = now, updatedAt = now))
            dao.updateTemplate(old.copy(name = name.trim(), columnsJson = json, updatedAt = now))
            renames.forEach { (o, n) -> if (o != n) dao.renameMappingTarget(id, o, n) }
            id
        }.also { log("Modèle enregistré", "${name.trim()} (${columns.size} colonnes)") }
    }

    suspend fun duplicateTemplate(t: TemplateEntity): Long {
        val now = System.currentTimeMillis()
        val newId = dao.insertTemplate(t.copy(id = 0, name = t.name + " (copie)", createdAt = now, updatedAt = now))
        dao.mappingsNow(t.id).forEach { dao.upsertMapping(it.copy(id = 0, templateId = newId)) }
        return newId
    }

    /** Supprime le modèle et ses correspondances ; fichiers et compilations sont conservés. */
    suspend fun deleteTemplate(t: TemplateEntity) {
        dao.deleteMappingsOf(t.id)
        dao.deleteTemplate(t.id)
        log("Modèle supprimé", t.name)
    }

    suspend fun memoryFor(templateId: Long): Map<String, String> =
        dao.mappingsNow(templateId).associate { it.sourceKey to it.targetColumn }

    suspend fun memorize(templateId: Long, header: String, target: String) {
        val key = ColumnMatcher.normalize(header)
        if (key.isEmpty() || ColumnMatcher.isPlaceholder(header)) return
        val existing = dao.mappingsNow(templateId).firstOrNull { it.sourceKey == key }
        dao.upsertMapping(MappingEntity(id = existing?.id ?: 0, templateId = templateId, sourceKey = key, sourceHeader = header, targetColumn = target, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteMapping(id: Long) = dao.deleteMapping(id)


    // ------------------------------------------------------------------ Compilations et versions
    private fun newPaths(): Pair<File, File> {
        val base = UUID.randomUUID().toString()
        return File(compilationDir, "${base}_donnees.xlsx") to File(compilationDir, "${base}_anomalies.xlsx")
    }

    private suspend fun nextVersion(groupId: Long): Int = (dao.versionsNow(groupId).maxOfOrNull { it.version } ?: 0) + 1

    /**
     * Enregistre une compilation. Avec [base], c'est une nouvelle version de la même compilation
     * (les versions précédentes sont conservées et restent restaurables).
     */
    suspend fun saveCompilation(
        name: String, template: TemplateEntity, output: CompilationOutput, fileIds: List<Long>,
        base: CompilationEntity? = null, label: String = "Compilation initiale",
    ): Long = withContext(Dispatchers.IO) {
        val (data, anomalies) = newPaths()
        data.outputStream().use { XlsxWriter.write(listOf(output.toSheet(template.name)), it) }
        anomalies.outputStream().use { XlsxWriter.write(listOf(Compiler.anomalySheet(output.anomalies)), it) }
        val entity = CompilationEntity(
            name = name.trim().ifEmpty { "Compilation ${template.name}" }, templateId = template.id, templateName = template.name,
            columnsJson = Json.columnsTo(output.columns), createdAt = System.currentTimeMillis(),
            version = if (base == null) 1 else nextVersion(base.groupId),
            fileCount = fileIds.size, fileIdsJson = Json.longsTo(fileIds), rowCount = output.rows.size,
            duplicateCount = output.duplicateCount, anomalyCount = output.anomalies.size,
            dataPath = data.name, anomaliesPath = anomalies.name, groupId = base?.groupId ?: 0, label = label,
        )
        val id = dao.insertCompilation(entity)
        if (base == null) dao.updateCompilation(entity.copy(id = id, groupId = id))
        for (fid in fileIds) dao.file(fid)?.let { dao.updateFile(it.copy(status = FileStatus.COMPILE.name, templateId = template.id)) }
        log(if (base == null) "Compilation" else "Nouvelle version", "${entity.name} v${entity.version} : ${output.rows.size} ligne(s), ${output.anomalies.size} anomalie(s) — $label")
        id
    }

    suspend fun compilation(id: Long) = dao.compilation(id)
    fun versions(groupId: Long) = dao.versions(groupId)
    suspend fun latestCompilations() = dao.latestCompilationsNow()

    /** Supprime une compilation et toutes ses versions. */
    suspend fun deleteCompilation(c: CompilationEntity) = withContext(Dispatchers.IO) {
        dao.versionsNow(c.groupId).forEach { compFile(it.dataPath).delete(); compFile(it.anomaliesPath).delete() }
        dao.deleteGroup(c.groupId)
        log("Compilation supprimée", "${c.name} (toutes les versions)")
    }

    /** Supprime une ancienne version (jamais la dernière). */
    suspend fun deleteVersion(v: CompilationEntity) = withContext(Dispatchers.IO) {
        val all = dao.versionsNow(v.groupId)
        if (all.size <= 1 || all.first().id == v.id) throw ReadException("La dernière version ne peut pas être supprimée seule")
        compFile(v.dataPath).delete(); compFile(v.anomaliesPath).delete()
        dao.deleteCompilation(v.id)
        log("Version supprimée", "${v.name} v${v.version}")
    }

    /** Restaure une ancienne version : elle devient la nouvelle version courante. */
    suspend fun restoreVersion(v: CompilationEntity): Long = withContext(Dispatchers.IO) {
        val (data, anomalies) = newPaths()
        compFile(v.dataPath).copyTo(data); compFile(v.anomaliesPath).copyTo(anomalies)
        val version = nextVersion(v.groupId)
        val id = dao.insertCompilation(v.copy(id = 0, version = version, createdAt = System.currentTimeMillis(), dataPath = data.name, anomaliesPath = anomalies.name, label = "Restauration de la version ${v.version}"))
        log("Version restaurée", "${v.name} : v${v.version} → v$version")
        id
    }

    fun columnsOf(c: CompilationEntity): List<ColumnDef> = Json.columnsFrom(c.columnsJson)

    /** Lignes typées d'une compilation enregistrée. */
    suspend fun compiledRows(c: CompilationEntity): List<List<TypedValue>> = withContext(Dispatchers.IO) {
        val sheet = XlsxReader.read(compFile(c.dataPath)).firstOrNull() ?: return@withContext emptyList()
        Compiler.typedRows(sheet, columnsOf(c).size)
    }

    /** Enregistre les modifications faites à la main comme une nouvelle version. */
    suspend fun saveEdited(c: CompilationEntity, rows: List<List<TypedValue>>, label: String): Long = withContext(Dispatchers.IO) {
        val cols = columnsOf(c)
        val (data, anomalies) = newPaths()
        data.outputStream().use { XlsxWriter.write(listOf(SheetSpec(c.templateName, cols, rows)), it) }
        compFile(c.anomaliesPath).copyTo(anomalies)
        val keys = Compiler.duplicateKeysOf(cols)
        val dups = Compiler.findDuplicates(rows.map { CompiledRow(it, 0, "", 0) }, keys).sumOf { it.rowIndices.size - 1 }
        val id = dao.insertCompilation(c.copy(id = 0, version = nextVersion(c.groupId), createdAt = System.currentTimeMillis(), rowCount = rows.size,
            duplicateCount = dups, dataPath = data.name, anomaliesPath = anomalies.name, label = label))
        log("Modification des données", "${c.name} : $label")
        id
    }

    private fun readFirstSheet(file: File): ViewTable {
        val sheet = XlsxReader.read(file).firstOrNull() ?: return ViewTable(emptyList(), emptyList())
        val header = sheet.rows.firstOrNull() ?: return ViewTable(emptyList(), emptyList())
        val width = header.cells.size
        val rows = sheet.rows.drop(1).map { r -> (0 until width).map { r.cells.getOrElse(it) { RawValue.Empty }.display() } }
        return ViewTable(header.cells.map { it.display() }, rows)
    }

    suspend fun anomalyTable(c: CompilationEntity): ViewTable = withContext(Dispatchers.IO) { readFirstSheet(compFile(c.anomaliesPath)) }

    suspend fun sourceView(f: ImportedFile): ViewTable = withContext(Dispatchers.IO) {
        val t = readSource(f)
        ViewTable(t.headers, t.rows.map { r -> t.headers.indices.map { t.cell(r, it).display() } })
    }

    // ------------------------------------------------------------------ Exports et partage
    enum class ExportKind(val label: String, val ext: String, val mime: String) {
        XLSX("Excel (.xlsx)", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
        XLSX_STATS("Excel + statistiques", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
        CSV("CSV (.csv)", "csv", "text/csv"),
        PDF("PDF officiel", "pdf", "application/pdf"),
        ANOMALIES("Rapport d'anomalies", "xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"),
    }

    fun exportFileName(c: CompilationEntity, kind: ExportKind): String {
        val base = examTitle(c.name).replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifEmpty { "compilation" }
        return when (kind) {
            ExportKind.ANOMALIES -> "$base - anomalies.xlsx"
            ExportKind.XLSX_STATS -> "$base - avec statistiques.xlsx"
            else -> "$base.${kind.ext}"
        }
    }

    private suspend fun writeExport(c: CompilationEntity, kind: ExportKind, os: java.io.OutputStream) {
        when (kind) {
            ExportKind.XLSX -> compFile(c.dataPath).inputStream().use { it.copyTo(os) }
            ExportKind.ANOMALIES -> compFile(c.anomaliesPath).inputStream().use { it.copyTo(os) }
            ExportKind.XLSX_STATS -> {
                val cols = columnsOf(c); val rows = compiledRows(c)
                XlsxWriter.write(listOf(SheetSpec(c.templateName, cols, rows), Stats.sheet(cols, rows)), os)
            }
            ExportKind.CSV -> CsvWriter.write(SheetSpec(c.templateName, columnsOf(c), compiledRows(c)), os)
            ExportKind.PDF -> PdfExporter.write(pdfSettings(), examTitle(c.name), columnsOf(c), compiledRows(c), os)
        }
    }

    /** Écrit le résultat à l'emplacement choisi par l'utilisateur (nom et dossier via le sélecteur Android). */
    suspend fun export(c: CompilationEntity, kind: ExportKind, target: Uri) = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(target, "wt") ?: throw ReadException("Impossible d'écrire le fichier")
        out.use { writeExport(c, kind, it) }
        log("Exportation", "${c.name} v${c.version} — ${kind.label}")
    }

    /** Prépare un fichier à partager (WhatsApp, Gmail…) et renvoie son adresse partageable. */
    suspend fun shareUri(c: CompilationEntity, kind: ExportKind): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "partage").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val f = File(dir, exportFileName(c, kind))
        f.outputStream().use { writeExport(c, kind, it) }
        log("Partage", "${c.name} — ${kind.label}")
        androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fichiers", f)
    }

    /** Renomme une compilation (toutes ses versions). */
    suspend fun renameCompilation(c: CompilationEntity, newName: String) = withContext(Dispatchers.IO) {
        val n = newName.trim()
        if (n.isEmpty() || n == c.name) return@withContext
        if (c.groupId > 0) dao.renameGroup(c.groupId, n) else dao.renameCompilation(c.id, n)
        log("Renommage", "${c.name} → $n")
    }

    /**
     * PDF des établissements n'ayant pas encore envoyé leur liste, à signer par le
     * signataire de la liste des manquants. Renvoie l'adresse partageable du fichier.
     */
    suspend fun missingPdfUri(title: String, missing: List<String>, statuses: Map<String, String>): Uri = withContext(Dispatchers.IO) {
        val withStatus = statuses.isNotEmpty() && missing.any { statuses[it] != null }
        val cols = buildList {
            add(ne.compilexcel.engine.ColumnDef("N°", ne.compilexcel.engine.ColumnType.TEXTE))
            add(ne.compilexcel.engine.ColumnDef("Établissement", ne.compilexcel.engine.ColumnType.TEXTE))
            if (withStatus) add(ne.compilexcel.engine.ColumnDef("Statut", ne.compilexcel.engine.ColumnType.TEXTE))
        }
        val rows = missing.mapIndexed { i, n ->
            buildList<TypedValue> {
                add(TypedValue.Text("${i + 1}")); add(TypedValue.Text(n))
                if (withStatus) add(TypedValue.Text(statuses[n] ?: ""))
            }
        }
        val s = pdfSettings().let { it.copy(signerTitle = missingSignerTitle(), signerName = missingSignerName(), landscape = false) }
        val fullTitle = "${examTitle(title)} — établissements n'ayant pas encore envoyé leur liste"
        val dir = File(context.cacheDir, "partage").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val f = File(dir, "${examTitle(title).replace(Regex("[\\\\/:*?\"<>|]"), " ").trim().ifEmpty { "compilation" }} - manquants.pdf")
        f.outputStream().use { PdfExporter.write(s, fullTitle, cols, rows, it) }
        log("Liste des manquants (PDF)", "${examTitle(title)} — ${missing.size} établissement(s)")
        androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".fichiers", f)
    }

    // ------------------------------------------------------------------ Paramètres du PDF
    private val prefs = context.getSharedPreferences("reglages", Context.MODE_PRIVATE)

    fun pdfSettings() = PdfSettings(
        letterhead = prefs.getString("pdf_entete", null) ?: PdfSettings.DEFAULT_LETTERHEAD,
        city = prefs.getString("pdf_ville", null) ?: "Niamey",
        signerTitle = prefs.getString("pdf_titre", null) ?: "L'Inspecteur",
        signerName = prefs.getString("pdf_nom", null) ?: "",
        landscape = prefs.getBoolean("pdf_paysage", true),
    )

    fun savePdfSettings(s: PdfSettings) {
        prefs.edit().putString("pdf_entete", s.letterhead).putString("pdf_ville", s.city).putString("pdf_titre", s.signerTitle)
            .putString("pdf_nom", s.signerName).putBoolean("pdf_paysage", s.landscape).apply()
    }

    // ------------------------------------------------------------------ Signataire de la liste des manquants
    fun missingSignerTitle(): String = prefs.getString("manquants_titre", null) ?: "Le Chef Service Examens et Concours"
    fun missingSignerName(): String = prefs.getString("manquants_nom", null) ?: ""
    fun saveMissingSigner(title: String, name: String) {
        prefs.edit().putString("manquants_titre", title.trim()).putString("manquants_nom", name.trim()).apply()
    }

    // ------------------------------------------------------------------ Année de l'examen
    /** Année de l'examen réglée dans les Paramètres (null = non réglée). */
    fun examYear(): Int? = prefs.getInt("annee_examen", 0).takeIf { it > 0 }

    fun saveExamYear(year: Int?) {
        prefs.edit().apply { if (year == null) remove("annee_examen") else putInt("annee_examen", year) }.apply()
    }

    /** Nom d'une compilation avec l'année de l'examen réglée (pour les exports et les messages). */
    fun examTitle(name: String): String = ne.compilexcel.engine.ExamYear.apply(name, examYear())

    // ------------------------------------------------------------------ Établissements
    suspend fun establishmentEntries(): List<String> = dao.establishmentsNow().map { it.asListEntry() }

    /** Statut de chaque établissement (nom complet → Public / Privé). */
    suspend fun establishmentStatuses(): Map<String, String> =
        dao.establishmentsNow().filter { it.status.isNotBlank() }.associate { it.name to it.status }

    /**
     * Remplace les listes liées au référentiel par son contenu actuel, et prépare les colonnes
     * « Statut de l'établissement » : « Public = établissement1, abréviation1, … ».
     */
    suspend fun resolveColumns(cols0: List<ColumnDef>): List<ColumnDef> {
        val cols = Compiler.cleanTemplate(cols0)
        if (cols.none { it.listRef == REF_ETABLISSEMENTS || it.auto == AutoFill.STATUT_ETABLISSEMENT }) return cols
        val all = dao.establishmentsNow()
        val entries = all.map { it.asListEntry() }
        val byStatus = all.filter { it.status.isNotBlank() }.groupBy { it.status }.map { (st, list) ->
            st + " = " + list.flatMap { e -> listOf(e.name) + e.aliases.split(',').map { a -> a.trim() } }.filter { it.isNotEmpty() && !it.contains(',') }.joinToString(", ")
        }
        return cols.map {
            when {
                it.auto == AutoFill.STATUT_ETABLISSEMENT -> it.copy(type = ColumnType.LISTE, listValues = byStatus.ifEmpty { listOf("Public", "Privé") })
                it.listRef == REF_ETABLISSEMENTS && entries.isNotEmpty() -> it.copy(type = ColumnType.LISTE, listValues = entries)
                else -> it
            }
        }
    }

    /** « Public », « Privé » ou vide, à partir de ce qui est écrit dans un fichier. */
    fun normalizeStatus(v: String): String {
        val k = TypeConverter.key(v)
        return when {
            k.startsWith("priv") || k == "pr" || k.contains("prive") || k.contains("confessionnel") || k.contains("communautaire") -> "Privé"
            k.startsWith("pub") || k == "pu" || k.contains("public") || k.contains("etat") -> "Public"
            else -> ""
        }
    }

    suspend fun saveEstablishment(e: EstablishmentEntity) {
        val clean = e.copy(name = TypeConverter.cleanSpaces(e.name), aliases = e.aliases.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(", "))
        if (clean.id == 0L) dao.insertEstablishment(clean) else dao.updateEstablishment(clean)
    }

    /** Ajoute une autre écriture à un établissement (depuis le suivi des envois). */
    suspend fun addAlias(establishmentName: String, alias: String) {
        val e = dao.establishmentsNow().firstOrNull { it.name == establishmentName } ?: return
        val list = (e.aliases.split(',') + alias).map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { TypeConverter.compactKey(it) }
        saveEstablishment(e.copy(aliases = list.joinToString(", ")))
        log("Abréviation ajoutée", "« $alias » → $establishmentName")
    }

    /**
     * Ajoute un établissement non reconnu à la liste. [foundAs] (l'écriture lue dans le fichier) est gardée comme
     * abréviation si elle diffère du nom officiel. Si le nom existe déjà, seule l'abréviation est ajoutée.
     * Retourne le nom officiel retenu.
     */
    suspend fun addEstablishmentFrom(name: String, status: String, foundAs: String?): String {
        val clean = TypeConverter.cleanSpaces(name)
        val alias = foundAs?.let(TypeConverter::cleanSpaces)?.takeIf { it.isNotEmpty() && TypeConverter.compactKey(it) != TypeConverter.compactKey(clean) }
        val existing = dao.establishmentsNow().firstOrNull { TypeConverter.compactKey(it.name) == TypeConverter.compactKey(clean) }
        if (existing != null) {
            if (alias != null) addAlias(existing.name, alias)
            if (status.isNotBlank() && existing.status.isBlank()) saveEstablishment(existing.copy(status = status))
            return existing.name
        }
        saveEstablishment(EstablishmentEntity(name = clean, aliases = alias.orEmpty(), status = status))
        log("Établissement ajouté", clean + (alias?.let { " (lu « $it »)" } ?: ""))
        return clean
    }

    suspend fun deleteEstablishments(ids: List<Long>) {
        dao.deleteEstablishments(ids)
        log("Établissements supprimés", "${ids.size} établissement(s)")
    }

    data class EstablishmentImport(val name: String, val aliases: String, val exists: Boolean, val status: String = "")

    /** Lit une liste d'établissements dans un fichier Excel/CSV (colonne du nom, et colonne d'abréviations si elle existe). */
    suspend fun readEstablishmentFile(uri: Uri): List<EstablishmentImport> {
        val (_, t) = readExternal(uri)
        val keys = t.headers.map { TypeConverter.key(it) }
        val nameCol = keys.indexOfFirst { k -> listOf("etablissement", "ecole", "structure", "college", "lycee", "denomination", "nom").any { k.contains(it) } }
            .takeIf { it >= 0 } ?: t.headers.indices.firstOrNull { i -> t.rows.take(20).count { t.cell(it, i) is RawValue.Text } >= 10.coerceAtMost(t.rows.size) } ?: 0
        val aliasCol = keys.indexOfFirst { k -> listOf("abrev", "sigle", "alias", "autre", "court", "abbr").any { k.contains(it) } }.takeIf { it >= 0 && it != nameCol }
        val statusCol = keys.indexOfFirst { k -> listOf("statut", "secteur", "public", "prive", "ordre", "type").any { k.contains(it) } }.takeIf { it >= 0 && it != nameCol && it != aliasCol }
        val existing = dao.establishmentsNow().map { TypeConverter.compactKey(it.name) }.toSet()
        val seen = HashSet<String>()
        return t.rows.mapNotNull { r ->
            val name = TypeConverter.cleanSpaces(t.cell(r, nameCol).display())
            if (name.isEmpty() || !seen.add(TypeConverter.compactKey(name))) return@mapNotNull null
            val alias = aliasCol?.let { TypeConverter.cleanSpaces(t.cell(r, it).display()) } ?: ""
            EstablishmentImport(name, alias, TypeConverter.compactKey(name) in existing, statusCol?.let { normalizeStatus(t.cell(r, it).display()) } ?: "")
        }
    }

    /** Ajoute les établissements importés ; ceux qui existent déjà reçoivent seulement les nouvelles abréviations. */
    suspend fun addEstablishments(list: List<EstablishmentImport>): Int {
        val current = dao.establishmentsNow().associateBy { TypeConverter.compactKey(it.name) }
        var added = 0
        for (e in list) {
            val cur = current[TypeConverter.compactKey(e.name)]
            if (cur == null) { saveEstablishment(EstablishmentEntity(name = e.name, aliases = e.aliases, status = e.status)); added++ }
            else if (e.aliases.isNotBlank() || e.status.isNotBlank()) {
                val merged = (cur.aliases.split(',') + e.aliases.split(',')).map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { TypeConverter.compactKey(it) }
                saveEstablishment(cur.copy(aliases = merged.joinToString(", "), status = e.status.ifBlank { cur.status }))
            }
        }
        log("Établissements importés", "$added nouveau(x), ${list.size - added} déjà connu(s)")
        return added
    }

    // ------------------------------------------------------------------ Dossiers surveillés
    data class FolderDoc(
        val folder: WatchedFolder, val uri: Uri, val name: String, val size: Long, val key: String,
        /** Modèle reconnu d'après les en-têtes du fichier (null : aucun modèle ne correspond). */
        val template: TemplateEntity? = null,
        /** Part des colonnes du modèle retrouvées dans le fichier (0 à 1). */
        val score: Double = 0.0,
        val modifiedMillis: Long = 0,
    )

    /**
     * Cherche le modèle qui correspond le mieux à un tableau : part des colonnes du modèle retrouvées
     * dans les en-têtes (correspondances mémorisées comprises). Seuil : 60 % et au moins 2 colonnes.
     */
    suspend fun bestTemplate(table: SourceTable, onlyTemplate: Long? = null): Pair<TemplateEntity, Double>? {
        var best: Pair<TemplateEntity, Double>? = null
        for (t in dao.templatesNow().filter { onlyTemplate == null || it.id == onlyTemplate }) {
            val cols = t.columns
            // Les colonnes calculées et la colonne N° ne comptent pas : elles n'ont pas à figurer dans le fichier
            val considered = cols.indices.filter { cols[it].auto == AutoFill.AUCUN && !Compiler.isOrderColumn(cols[it]) }
            if (considered.isEmpty()) continue
            val m = ColumnMatcher.match(cols, table.headers, memoryFor(t.id))
            val found = considered.count { m.matches[it].sourceIndex != null }
            val score = found.toDouble() / considered.size
            if (found >= minOf(2, considered.size) && score >= 0.6 && (best == null || score > best.second)) best = t to score
        }
        return best
    }

    /** Résultats de reconnaissance déjà calculés pendant cette session (pour ne pas relire les fichiers à chaque vérification). */
    private val classified = HashMap<String, Pair<Long?, Double>>()

    private suspend fun classify(doc: FolderDoc): FolderDoc {
        val cacheKey = doc.key + "|" + (doc.folder.templateId ?: 0)
        val cached = classified[cacheKey]
        if (cached != null) return doc.copy(template = cached.first?.let { dao.template(it) }, score = cached.second)
        val ext = doc.name.substringAfterLast('.', "").lowercase()
        val tmp = File(context.cacheDir, "analyse_${UUID.randomUUID()}.$ext")
        val result = try {
            context.contentResolver.openInputStream(doc.uri)?.use { i -> tmp.outputStream().use { i.copyTo(it) } }
            // Dossier lié à un modèle : seul ce modèle est essayé
            bestTemplate(Compiler.readTable(tmp, doc.name, XlsReader), doc.folder.templateId)
        } catch (e: Throwable) { null } finally { tmp.delete() }
        classified[cacheKey] = result?.first?.id to (result?.second ?: 0.0)
        return doc.copy(template = result?.first, score = result?.second ?: 0.0)
    }

    suspend fun addFolder(tree: Uri, label: String, source: FileSource, templateId: Long? = null, sinceMillis: Long = 0) {
        context.contentResolver.takePersistableUriPermission(tree, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        dao.insertFolder(WatchedFolder(uri = tree.toString(), label = label, source = source.name, templateId = templateId, sinceMillis = sinceMillis))
        log("Dossier surveillé ajouté", "$label (${source.label})")
    }

    suspend fun updateFolder(f: WatchedFolder) = dao.updateFolder(f)

    suspend fun removeFolder(f: WatchedFolder) {
        runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(f.uri), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        dao.deleteFolder(f.id)
        log("Dossier surveillé retiré", f.label)
    }

    /** Nouveaux fichiers Excel dans les dossiers surveillés (sous-dossiers compris, deux niveaux). */
    suspend fun scanFolders(): List<FolderDoc> = withContext(Dispatchers.IO) {
        val found = ArrayList<FolderDoc>()
        for (folder in dao.foldersNow()) {
            val tree = Uri.parse(folder.uri)
            val rootId = runCatching { android.provider.DocumentsContract.getTreeDocumentId(tree) }.getOrNull() ?: continue
            fun walk(docId: String, depth: Int) {
                val dirs = ArrayList<String>()
                val children = android.provider.DocumentsContract.buildChildDocumentsUriUsingTree(tree, docId)
                val cols = arrayOf(
                    android.provider.DocumentsContract.Document.COLUMN_DOCUMENT_ID, android.provider.DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    android.provider.DocumentsContract.Document.COLUMN_MIME_TYPE, android.provider.DocumentsContract.Document.COLUMN_SIZE,
                    android.provider.DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                )
                runCatching {
                    context.contentResolver.query(children, cols, null, null, null)?.use { c ->
                        while (c.moveToNext()) {
                            val id = c.getString(0)
                            val name = c.getString(1) ?: ""
                            val mime = c.getString(2) ?: ""
                            val ext = name.substringAfterLast('.', "").lowercase()
                            if (id == null) {
                                // document sans identifiant : ignoré
                            } else if (mime == android.provider.DocumentsContract.Document.MIME_TYPE_DIR) {
                                if (depth < 2) dirs += id
                            } else if (ext in setOf("xlsx", "xls", "csv", "xlsm")) {
                                val size = if (c.isNull(3)) 0L else c.getLong(3)
                                val modified = if (c.isNull(4)) 0L else c.getLong(4)
                                // Date de départ du dossier : les fichiers plus anciens ne sont pas proposés
                                if (folder.sinceMillis <= 0 || modified >= folder.sinceMillis)
                                    found += FolderDoc(folder, android.provider.DocumentsContract.buildDocumentUriUsingTree(tree, id), name, size, "${folder.id}|$id|$modified|$size", modifiedMillis = modified)
                            }
                        }
                    }
                }
                dirs.forEach { walk(it, depth + 1) }
            }
            walk(rootId, 0)
        }
        // Chaque nouveau fichier est lu pour savoir à quel modèle il correspond
        found.filter { dao.seen(it.key) == 0 }.map { classify(it) }.sortedByDescending { it.score }
    }

    suspend fun markSeen(docs: List<FolderDoc>) = docs.forEach { dao.markSeen(SeenDocument(it.key, System.currentTimeMillis())) }

    /** Importe les nouveaux fichiers, chacun avec la provenance de son dossier. */
    suspend fun importFolderDocs(docs: List<FolderDoc>): ImportReport {
        val ok = ArrayList<String>(); val dup = ArrayList<String>(); val err = ArrayList<String>()
        docs.groupBy { it.folder.source }.forEach { (src, list) ->
            val r = importUris(list.map { it.uri }, FileSource.of(src))
            ok += r.imported; dup += r.alreadyImported; err += r.errors
        }
        markSeen(docs)
        return ImportReport(ok, dup, err)
    }

    companion object {
        const val REF_ETABLISSEMENTS = "ETABLISSEMENTS"
    }
}
