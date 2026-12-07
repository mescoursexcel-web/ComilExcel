package ne.compilexcel.engine

import java.io.File
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipFile

/** Feuille brute : lignes indexées par numéro de ligne Excel (1 = première). */
data class RawSheet(val name: String, val rows: List<SourceRow>)

interface SpreadsheetReader {
    fun read(file: File): List<RawSheet>
}

/** Lecteur .xlsx autonome (ZIP + XML). Ne modifie jamais le fichier. */
object XlsxReader : SpreadsheetReader {

    private val BUILTIN_DATE_FORMATS = setOf(14, 15, 16, 17, 18, 19, 20, 21, 22, 27, 30, 36, 45, 46, 47, 50, 57)

    override fun read(file: File): List<RawSheet> {
        val zip = try { ZipFile(file) } catch (e: Exception) { throw ReadException("Le fichier n'est pas un classeur .xlsx valide", e) }
        zip.use { z ->
            fun text(path: String): String? = z.getEntry(path)?.let { e -> z.getInputStream(e).use { it.readBytes().toString(Charsets.UTF_8) } }

            val workbook = text("xl/workbook.xml") ?: throw ReadException("Classeur incomplet (workbook.xml absent)")
            val rels = text("xl/_rels/workbook.xml.rels") ?: ""
            val relTargets = HashMap<String, String>()
            MiniXml(rels).run {
                while (next() != MiniXml.Event.EOF) if (event == MiniXml.Event.START && name == "Relationship")
                    relTargets[attr("Id") ?: ""] = attr("Target") ?: ""
            }
            val sheets = ArrayList<Pair<String, String>>()
            var date1904 = false
            MiniXml(workbook).run {
                while (next() != MiniXml.Event.EOF) if (event == MiniXml.Event.START) {
                    if (name == "workbookPr") date1904 = attr("date1904").let { it == "1" || it == "true" }
                    if (name == "sheet") {
                        val target = relTargets[attr("id") ?: ""] ?: continue
                        val path = when {
                            target.startsWith("/") -> target.removePrefix("/")
                            else -> "xl/" + target
                        }
                        sheets += (attr("name") ?: "Feuille") to path
                    }
                }
            }
            val shared = text("xl/sharedStrings.xml")?.let { parseSharedStrings(it) } ?: emptyList()
            val dateStyles = text("xl/styles.xml")?.let { parseDateStyles(it) } ?: emptySet()
            return sheets.mapNotNull { (name, path) ->
                text(path)?.let { RawSheet(name, parseSheet(it, shared, dateStyles, date1904)) }
            }
        }
    }

    private fun parseSharedStrings(xml: String): List<String> {
        val out = ArrayList<String>()
        val p = MiniXml(xml)
        var sb: StringBuilder? = null
        var inT = false
        var inPhonetic = false
        while (p.next() != MiniXml.Event.EOF) {
            when (p.event) {
                MiniXml.Event.START -> when (p.name) {
                    "si" -> sb = StringBuilder()
                    "t" -> inT = true
                    "rPh" -> inPhonetic = true
                }
                MiniXml.Event.END -> when (p.name) {
                    "si" -> { out += sb.toString(); sb = null }
                    "t" -> inT = false
                    "rPh" -> inPhonetic = false
                }
                MiniXml.Event.TEXT -> if (inT && !inPhonetic) sb?.append(p.text)
                else -> {}
            }
        }
        return out
    }

    /** Index des styles de cellule (cellXfs) qui affichent une date. */
    private fun parseDateStyles(xml: String): Set<Int> {
        val customDate = HashSet<Int>()
        val p = MiniXml(xml)
        val xfFormats = ArrayList<Int>()
        var inCellXfs = false
        while (p.next() != MiniXml.Event.EOF) {
            if (p.event == MiniXml.Event.START) {
                when (p.name) {
                    "numFmt" -> {
                        val id = p.attr("numFmtId")?.toIntOrNull() ?: continue
                        if (isDateFormat(p.attr("formatCode") ?: "")) customDate += id
                    }
                    "cellXfs" -> inCellXfs = true
                    "xf" -> if (inCellXfs) xfFormats += (p.attr("numFmtId")?.toIntOrNull() ?: 0)
                }
            } else if (p.event == MiniXml.Event.END && p.name == "cellXfs") inCellXfs = false
        }
        return xfFormats.withIndex().filter { it.value in BUILTIN_DATE_FORMATS || it.value in customDate }.map { it.index }.toSet()
    }

    fun isDateFormat(code: String): Boolean {
        // Retire les parties entre guillemets, crochets (couleurs, devises) et les caractères échappés
        val cleaned = code.replace(Regex("\"[^\"]*\""), "").replace(Regex("\\[[^]]*]"), "").replace(Regex("\\\\."), "")
            .substringBefore(';').lowercase()
        return cleaned.any { it == 'd' || it == 'y' } || (cleaned.contains('m') && !cleaned.contains('0') && !cleaned.contains('#') && (cleaned.contains('d') || cleaned.contains('y')))
    }

    private fun columnIndex(ref: String): Int {
        var n = 0
        for (c in ref) {
            if (c in 'A'..'Z') n = n * 26 + (c - 'A' + 1) else if (c in 'a'..'z') n = n * 26 + (c - 'a' + 1) else break
        }
        return n - 1
    }

    private fun parseSheet(xml: String, shared: List<String>, dateStyles: Set<Int>, date1904: Boolean): List<SourceRow> {
        val rows = ArrayList<SourceRow>()
        val p = MiniXml(xml)
        var rowNum = 0
        var cells = ArrayList<RawValue>()
        var col = -1
        var type = "n"
        var style = 0
        var value: StringBuilder? = null
        var inline: StringBuilder? = null
        var inV = false
        var inT = false
        var inRow = false

        fun put(index: Int, v: RawValue) {
            while (cells.size < index) cells += RawValue.Empty
            if (cells.size == index) cells += v else cells[index] = v
        }

        while (p.next() != MiniXml.Event.EOF) {
            when (p.event) {
                MiniXml.Event.START -> when (p.name) {
                    "row" -> {
                        inRow = true
                        rowNum = p.attr("r")?.toIntOrNull() ?: (rowNum + 1)
                        cells = ArrayList()
                        col = -1
                    }
                    "c" -> {
                        col = p.attr("r")?.let { columnIndex(it) } ?: (col + 1)
                        type = p.attr("t") ?: "n"
                        style = p.attr("s")?.toIntOrNull() ?: 0
                        value = null; inline = null
                    }
                    "v" -> { inV = true; value = StringBuilder() }
                    "is" -> inline = StringBuilder()
                    "t" -> inT = true
                }
                MiniXml.Event.TEXT -> {
                    if (inV) value?.append(p.text)
                    else if (inT) inline?.append(p.text)
                }
                MiniXml.Event.END -> when (p.name) {
                    "v" -> inV = false
                    "t" -> inT = false
                    "c" -> {
                        val v = value?.toString()
                        val raw: RawValue = when (type) {
                            "s" -> v?.toIntOrNull()?.let { shared.getOrNull(it) }?.let { RawValue.Text(it) } ?: RawValue.Empty
                            "inlineStr" -> inline?.toString()?.let { RawValue.Text(it) } ?: RawValue.Empty
                            "str" -> v?.let { RawValue.Text(it) } ?: RawValue.Empty
                            "b" -> RawValue.Bool(v == "1")
                            "e" -> RawValue.Text(v ?: "#ERREUR")
                            "d" -> v?.let { runCatching { RawValue.DateValue(java.time.LocalDate.parse(it.take(10))) }.getOrNull() } ?: RawValue.Empty
                            else -> {
                                val d = v?.trim()?.toDoubleOrNull()
                                when {
                                    d == null -> if (v.isNullOrBlank()) RawValue.Empty else RawValue.Text(v)
                                    style in dateStyles -> RawValue.DateValue(DateFormats.fromSerial(d, date1904))
                                    else -> RawValue.Number(d)
                                }
                            }
                        }
                        if (col >= 0 && col < 16384) put(col, raw)
                    }
                    "row" -> {
                        inRow = false
                        if (cells.any { !it.isBlank() }) rows += SourceRow(rowNum, cells)
                    }
                }
                else -> {}
            }
        }
        return rows
    }
}

/** Lecteur CSV : séparateur ; , ou tabulation détecté, guillemets, UTF-8 ou Windows-1252. */
object CsvReader : SpreadsheetReader {

    override fun read(file: File): List<RawSheet> = listOf(RawSheet(file.nameWithoutExtension, parse(decode(file.readBytes()))))

    fun read(input: InputStream, name: String): RawSheet = RawSheet(name, parse(decode(input.readBytes())))

    fun decode(bytes: ByteArray): String {
        var b = bytes
        if (b.size >= 3 && b[0] == 0xEF.toByte() && b[1] == 0xBB.toByte() && b[2] == 0xBF.toByte()) b = b.copyOfRange(3, b.size)
        val decoder = Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
        return try {
            decoder.decode(ByteBuffer.wrap(b)).toString()
        } catch (e: CharacterCodingException) {
            String(b, Charset.forName("windows-1252"))
        }
    }

    fun detectDelimiter(text: String): Char {
        val sample = text.lineSequence().take(10).toList()
        return listOf(';', ',', '\t', '|').maxByOrNull { d -> sample.sumOf { line -> countOutsideQuotes(line, d) } } ?: ';'
    }

    private fun countOutsideQuotes(line: String, d: Char): Int {
        var q = false; var n = 0
        for (c in line) { if (c == '"') q = !q else if (c == d && !q) n++ }
        return n
    }

    fun parse(text: String): List<SourceRow> {
        val d = detectDelimiter(text)
        val rows = ArrayList<SourceRow>()
        var line = 1
        var startLine = 1
        val cells = ArrayList<RawValue>()
        val cur = StringBuilder()
        var quoted = false
        var i = 0
        fun endCell() { val v = cur.toString(); cells += if (v.isBlank()) RawValue.Empty else RawValue.Text(v); cur.setLength(0) }
        fun endRow() {
            endCell()
            if (cells.any { !it.isBlank() }) rows += SourceRow(startLine, ArrayList(cells))
            cells.clear()
            startLine = line
        }
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < text.length && text[i + 1] == '"') { cur.append('"'); i++ } else quoted = false
                } else { if (c == '\n') line++; cur.append(c) }
            } else when (c) {
                '"' -> if (cur.isBlank()) { cur.setLength(0); quoted = true } else cur.append(c)
                d -> endCell()
                '\r' -> {}
                '\n' -> { line++; endRow() }
                else -> cur.append(c)
            }
            i++
        }
        if (cur.isNotEmpty() || cells.isNotEmpty()) endRow()
        return rows
    }
}

/** Repère la ligne d'en-têtes dans une feuille et construit le tableau source. */
object TableExtractor {

    fun extract(sheet: RawSheet): SourceTable? {
        if (sheet.rows.isEmpty()) return null
        val firstRows = sheet.rows.take(30)
        val maxFilled = firstRows.maxOf { r -> r.cells.count { !it.isBlank() } }
        // Première ligne suffisamment remplie et composée surtout de texte : ce sont les en-têtes
        val header = firstRows.firstOrNull { r ->
            val filled = r.cells.filter { !it.isBlank() }
            filled.size >= maxOf(1.0, maxFilled * 0.6).toInt() &&
                filled.count { it is RawValue.Text } >= filled.size * 0.7
        } ?: firstRows.first()
        val width = maxOf(header.cells.size, sheet.rows.maxOf { it.cells.size })
        val headers = (0 until width).map { i -> TypeConverter.cleanSpaces(header.cells.getOrElse(i) { RawValue.Empty }.display()) }
        // Retire les colonnes vides à droite
        val lastUsed = (0 until width).lastOrNull { i -> headers[i].isNotEmpty() || sheet.rows.any { r -> r.lineNumber > header.lineNumber && !r.cells.getOrElse(i) { RawValue.Empty }.isBlank() } } ?: -1
        val finalHeaders = headers.take(lastUsed + 1).mapIndexed { i, h -> h.ifEmpty { "Colonne ${i + 1}" } }
        val data = sheet.rows.filter { it.lineNumber > header.lineNumber }
        val preamble = sheet.rows.filter { it.lineNumber < header.lineNumber }
            .map { r -> r.cells.filterNot { it.isBlank() }.joinToString(" | ") { TypeConverter.cleanSpaces(it.display()) } }
            .filter { it.isNotBlank() }
        return SourceTable(sheet.name, header.lineNumber, finalHeaders, data, preamble)
    }

    /** Première feuille contenant des données. */
    fun firstTable(sheets: List<RawSheet>): SourceTable? = sheets.asSequence().mapNotNull { extract(it) }.firstOrNull { it.headers.isNotEmpty() }
}
