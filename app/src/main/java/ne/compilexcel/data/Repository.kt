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

class Repository(private val context: Context, private val db: AppDatabase) {
    private val dao = db.dao()
    private val importDir = File(context.filesDir, "imports").apply { mkdirs() }
    private val compilationDir = File(context.filesDir, "compilations").apply { mkdirs() }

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
                val (rows, error) = try {
                    Compiler.readTable(stored, name, XlsReader).rows.size to null
                } catch (e: Exception) { 0 to (e.message ?: "Erreur de lecture") }
                dao.insertFile(
                    ImportedFile(
                        displayName = name, source = source.name, importedAt = System.currentTimeMillis(),
                        sizeBytes = if (size >= 0) size else copied, rowCount = rows, sha256 = hash,
                        storedPath = stored.absolutePath,
                        status = if (error == null) FileStatus.EN_ATTENTE.name else FileStatus.ERREUR.name, error = error,
                    )
                )
                if (error == null) ok += name else err += "$name : $error"
            } catch (e: Exception) {
                tmp.delete()
                err += "$name : ${e.message ?: "erreur"}"
            }
        }
        ImportReport(ok, dup, err)
    }

    suspend fun readSource(f: ImportedFile): SourceTable = withContext(Dispatchers.IO) {
        Compiler.readTable(File(f.storedPath), f.displayName, XlsReader)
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
        dao.updateFile(f.copy(displayName = if (ext.isNotEmpty() && !clean.lowercase().endsWith(".${ext.lowercase()}")) "$clean.$ext" else clean))
    }

    /** Supprime la copie interne et la fiche. Les compilations déjà faites ne sont pas touchées. */
    suspend fun deleteFiles(list: List<ImportedFile>) = withContext(Dispatchers.IO) {
        list.forEach { File(it.storedPath).delete() }
        dao.deleteFiles(list.map { it.id })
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
        }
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
    }

    suspend fun memoryFor(templateId: Long): Map<String, String> =
        dao.mappingsNow(templateId).associate { it.sourceKey to it.targetColumn }

    suspend fun memorize(templateId: Long, header: String, target: String) {
        val key = ColumnMatcher.normalize(header)
        if (key.isEmpty()) return
        val existing = dao.mappingsNow(templateId).firstOrNull { it.sourceKey == key }
        dao.upsertMapping(MappingEntity(id = existing?.id ?: 0, templateId = templateId, sourceKey = key, sourceHeader = header, targetColumn = target, updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteMapping(id: Long) = dao.deleteMapping(id)

    // ------------------------------------------------------------------ Compilations
    suspend fun saveCompilation(name: String, template: TemplateEntity, output: CompilationOutput, fileIds: List<Long>): Long = withContext(Dispatchers.IO) {
        val base = UUID.randomUUID().toString()
        val data = File(compilationDir, "${base}_donnees.xlsx")
        val anomalies = File(compilationDir, "${base}_anomalies.xlsx")
        data.outputStream().use { XlsxWriter.write(listOf(output.toSheet(template.name)), it) }
        anomalies.outputStream().use { XlsxWriter.write(listOf(Compiler.anomalySheet(output.anomalies)), it) }
        val id = dao.insertCompilation(
            CompilationEntity(
                name = name.trim().ifEmpty { "Compilation ${template.name}" }, templateId = template.id, templateName = template.name,
                columnsJson = Json.columnsTo(output.columns), createdAt = System.currentTimeMillis(), version = 1,
                fileCount = fileIds.size, fileIdsJson = Json.longsTo(fileIds), rowCount = output.rows.size,
                duplicateCount = output.duplicateCount, anomalyCount = output.anomalies.size,
                dataPath = data.absolutePath, anomaliesPath = anomalies.absolutePath,
            )
        )
        for (fid in fileIds) dao.file(fid)?.let { dao.updateFile(it.copy(status = FileStatus.COMPILE.name, templateId = template.id)) }
        id
    }

    suspend fun compilation(id: Long) = dao.compilation(id)

    suspend fun deleteCompilation(c: CompilationEntity) = withContext(Dispatchers.IO) {
        File(c.dataPath).delete(); File(c.anomaliesPath).delete()
        dao.deleteCompilation(c.id)
    }

    private fun readFirstSheet(path: String): ViewTable {
        val sheet = XlsxReader.read(File(path)).firstOrNull() ?: return ViewTable(emptyList(), emptyList())
        val header = sheet.rows.firstOrNull() ?: return ViewTable(emptyList(), emptyList())
        val width = header.cells.size
        val rows = sheet.rows.drop(1).map { r -> (0 until width).map { r.cells.getOrElse(it) { RawValue.Empty }.display() } }
        return ViewTable(header.cells.map { it.display() }, rows)
    }

    suspend fun compiledTable(c: CompilationEntity): ViewTable = withContext(Dispatchers.IO) { readFirstSheet(c.dataPath) }
    suspend fun anomalyTable(c: CompilationEntity): ViewTable = withContext(Dispatchers.IO) { readFirstSheet(c.anomaliesPath) }

    suspend fun sourceView(f: ImportedFile): ViewTable = withContext(Dispatchers.IO) {
        val t = readSource(f)
        ViewTable(t.headers, t.rows.map { r -> t.headers.indices.map { t.cell(r, it).display() } })
    }

    enum class ExportKind { XLSX, CSV, ANOMALIES }

    /** Écrit le résultat à l'emplacement choisi par l'utilisateur (nom et dossier via le sélecteur Android). */
    suspend fun export(c: CompilationEntity, kind: ExportKind, target: Uri) = withContext(Dispatchers.IO) {
        val out = context.contentResolver.openOutputStream(target, "wt") ?: throw ReadException("Impossible d'écrire le fichier")
        out.use { os ->
            when (kind) {
                ExportKind.XLSX -> File(c.dataPath).inputStream().use { it.copyTo(os) }
                ExportKind.ANOMALIES -> File(c.anomaliesPath).inputStream().use { it.copyTo(os) }
                ExportKind.CSV -> {
                    val cols = Json.columnsFrom(c.columnsJson)
                    val sheet = XlsxReader.read(File(c.dataPath)).first()
                    val rows = sheet.rows.drop(1).map { r ->
                        cols.indices.map { i ->
                            when (val v = r.cells.getOrElse(i) { RawValue.Empty }) {
                                RawValue.Empty -> TypedValue.Empty
                                is RawValue.Number -> TypedValue.Number(v.value)
                                is RawValue.DateValue -> TypedValue.DateValue(v.value)
                                else -> TypedValue.Text(v.display())
                            }
                        }
                    }
                    CsvWriter.write(SheetSpec(c.templateName, cols, rows), os)
                }
            }
        }
    }
}
