package ne.compilexcel.engine

import java.io.OutputStream
import java.io.OutputStreamWriter
import java.io.Writer
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Une feuille à écrire : colonnes typées + lignes. */
data class SheetSpec(val name: String, val columns: List<ColumnDef>, val rows: List<List<TypedValue>>)

/**
 * Écrit un classeur .xlsx propre : en-têtes en gras, largeur des colonnes ajustée,
 * filtres activés, première ligne figée, dates au format jj/mm/aaaa, identifiants en texte.
 */
object XlsxWriter {

    // Index des styles (cellXfs) définis dans styles.xml
    private const val ST_DEFAULT = 0
    private const val ST_HEADER = 1
    private const val ST_DATE = 2
    private const val ST_INTEGER = 3
    private const val ST_DECIMAL = 4
    private const val ST_AMOUNT = 5
    private const val ST_TEXT = 6

    fun write(sheets: List<SheetSpec>, out: OutputStream) {
        val zip = ZipOutputStream(out)
        val w = OutputStreamWriter(zip, Charsets.UTF_8)
        fun entry(name: String, body: (Writer) -> Unit) {
            zip.putNextEntry(ZipEntry(name)); body(w); w.flush(); zip.closeEntry()
        }
        val names = uniqueSheetNames(sheets.map { it.name })
        entry("[Content_Types].xml") { it.write(contentTypes(sheets.size)) }
        entry("_rels/.rels") {
            it.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/><Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/><Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/></Relationships>""")
        }
        entry("docProps/core.xml") {
            it.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/" xmlns:dcterms="http://purl.org/dc/terms/" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"><dc:creator>CompilExcel</dc:creator></cp:coreProperties>""")
        }
        entry("docProps/app.xml") {
            it.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties"><Application>CompilExcel</Application></Properties>""")
        }
        entry("xl/_rels/workbook.xml.rels") { wr ->
            wr.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            for (i in sheets.indices) wr.write("""<Relationship Id="rId${i + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${i + 1}.xml"/>""")
            wr.write("""<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/></Relationships>""")
        }
        entry("xl/workbook.xml") { wr ->
            wr.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><bookViews><workbookView/></bookViews><sheets>""")
            names.forEachIndexed { i, n -> wr.write("""<sheet name="${MiniXml.escape(n)}" sheetId="${i + 1}" r:id="rId${i + 1}"/>""") }
            wr.write("</sheets><definedNames>")
            sheets.forEachIndexed { i, s ->
                if (s.columns.isNotEmpty()) wr.write("""<definedName name="_xlnm._FilterDatabase" localSheetId="$i" hidden="1">'${MiniXml.escape(names[i].replace("'", "''"))}'!${'$'}A${'$'}1:${'$'}${colName(s.columns.size - 1)}${'$'}${s.rows.size + 1}</definedName>""")
            }
            wr.write("</definedNames></workbook>")
        }
        entry("xl/styles.xml") { it.write(STYLES) }
        sheets.forEachIndexed { i, s -> entry("xl/worksheets/sheet${i + 1}.xml") { wr -> writeSheet(s, wr) } }
        zip.finish()
        w.flush()
    }

    private fun uniqueSheetNames(names: List<String>): List<String> {
        val used = HashSet<String>()
        return names.map { raw ->
            var base = raw.replace(Regex("[\\\\/?*\\[\\]:]"), " ").trim().ifEmpty { "Feuille" }.take(31)
            var n = base; var k = 2
            while (!used.add(n.lowercase())) { n = base.take(28) + " ($k)"; k++ }
            n
        }
    }

    fun colName(index: Int): String {
        var i = index + 1
        val sb = StringBuilder()
        while (i > 0) { val r = (i - 1) % 26; sb.insert(0, ('A' + r)); i = (i - 1) / 26 }
        return sb.toString()
    }

    private fun styleFor(type: ColumnType, v: TypedValue): Int = when {
        v is TypedValue.DateValue -> ST_DATE
        v is TypedValue.Number -> when (type) {
            ColumnType.ENTIER -> ST_INTEGER
            ColumnType.MONTANT -> ST_AMOUNT
            ColumnType.DECIMAL -> ST_DECIMAL
            else -> ST_DEFAULT
        }
        type == ColumnType.MATRICULE || type == ColumnType.MATRICULE_AGENT || type == ColumnType.TELEPHONE -> ST_TEXT
        else -> ST_DEFAULT
    }

    private fun writeSheet(s: SheetSpec, w: Writer) {
        val nCols = s.columns.size
        val widths = IntArray(nCols) { i -> displayWidth(s.columns[i].name) + 2 }
        for (row in s.rows) for (i in 0 until minOf(nCols, row.size)) {
            val len = when (val v = row[i]) { is TypedValue.DateValue -> 10; is TypedValue.Number -> v.display().length + 2; else -> displayWidth(v.display()) }
            if (len + 2 > widths[i]) widths[i] = len + 2
        }
        w.write("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
        if (nCols > 0) w.write("""<dimension ref="A1:${colName(nCols - 1)}${s.rows.size + 1}"/>""")
        w.write("""<sheetViews><sheetView workbookViewId="0"><pane ySplit="1" topLeftCell="A2" activePane="bottomLeft" state="frozen"/><selection pane="bottomLeft" activeCell="A2" sqref="A2"/></sheetView></sheetViews><sheetFormatPr defaultRowHeight="15"/>""")
        if (nCols > 0) {
            w.write("<cols>")
            for (i in 0 until nCols) w.write("""<col min="${i + 1}" max="${i + 1}" width="${minOf(widths[i], 60)}" customWidth="1"/>""")
            w.write("</cols>")
        }
        w.write("<sheetData>")
        w.write("""<row r="1">""")
        s.columns.forEachIndexed { i, c -> textCell(w, "${colName(i)}1", c.name, ST_HEADER) }
        w.write("</row>")
        s.rows.forEachIndexed { ri, row ->
            val r = ri + 2
            w.write("""<row r="$r">""")
            for (i in 0 until nCols) {
                val v = row.getOrElse(i) { TypedValue.Empty }
                val ref = "${colName(i)}$r"
                val st = styleFor(s.columns[i].type, v)
                when (v) {
                    TypedValue.Empty -> if (st == ST_TEXT) w.write("""<c r="$ref" s="$st"/>""")
                    is TypedValue.Text -> textCell(w, ref, v.value, st)
                    is TypedValue.Number -> w.write("""<c r="$ref" s="$st"><v>${numberText(v.value)}</v></c>""")
                    is TypedValue.DateValue -> w.write("""<c r="$ref" s="$st"><v>${DateFormats.toSerial(v.value)}</v></c>""")
                }
            }
            w.write("</row>")
        }
        w.write("</sheetData>")
        if (nCols > 0) w.write("""<autoFilter ref="A1:${colName(nCols - 1)}${s.rows.size + 1}"/>""")
        w.write("""<pageMargins left="0.7" right="0.7" top="0.75" bottom="0.75" header="0.3" footer="0.3"/></worksheet>""")
    }

    private fun displayWidth(s: String): Int = s.lineSequence().maxOfOrNull { it.length } ?: 0

    private fun numberText(d: Double): String =
        if (d == Math.floor(d) && Math.abs(d) < 1e15) d.toLong().toString() else d.toBigDecimal().stripTrailingZeros().toPlainString()

    private fun textCell(w: Writer, ref: String, text: String, style: Int) {
        w.write("""<c r="$ref" t="inlineStr" s="$style"><is><t xml:space="preserve">""")
        w.write(MiniXml.escape(text.take(32767)))
        w.write("</t></is></c>")
    }

    private fun contentTypes(n: Int): String = buildString {
        append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/><Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/><Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>""")
        for (i in 1..n) append("""<Override PartName="/xl/worksheets/sheet$i.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
        append("</Types>")
    }

    private const val STYLES = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><numFmts count="1"><numFmt numFmtId="164" formatCode="dd/mm/yyyy"/></numFmts><fonts count="2"><font><sz val="11"/><name val="Calibri"/><family val="2"/></font><font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Calibri"/><family val="2"/></font></fonts><fills count="3"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill><fill><patternFill patternType="solid"><fgColor rgb="FF0B5D4B"/><bgColor indexed="64"/></patternFill></fill></fills><borders count="2"><border><left/><right/><top/><bottom/><diagonal/></border><border><left style="thin"><color rgb="FFBFBFBF"/></left><right style="thin"><color rgb="FFBFBFBF"/></right><top style="thin"><color rgb="FFBFBFBF"/></top><bottom style="thin"><color rgb="FFBFBFBF"/></bottom><diagonal/></border></borders><cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs><cellXfs count="7"><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf><xf numFmtId="164" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="1" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/><xf numFmtId="3" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/><xf numFmtId="49" fontId="0" fillId="0" borderId="0" xfId="0" applyNumberFormat="1"/></cellXfs><cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles></styleSheet>"""
}

/** Écrit un CSV compatible Excel français : séparateur « ; », UTF-8 avec BOM, dates jj/mm/aaaa. */
object CsvWriter {
    fun write(sheet: SheetSpec, out: OutputStream, delimiter: Char = ';') {
        val w = OutputStreamWriter(out, Charsets.UTF_8)
        w.write("﻿")
        fun cell(s: String): String =
            if (s.any { it == delimiter || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s
        w.write(sheet.columns.joinToString(delimiter.toString()) { cell(it.name) }); w.write("\r\n")
        for (row in sheet.rows) {
            w.write(sheet.columns.indices.joinToString(delimiter.toString()) { i ->
                val v = row.getOrElse(i) { TypedValue.Empty }
                cell(if (v is TypedValue.Number) v.display().replace('.', ',') else v.display())
            })
            w.write("\r\n")
        }
        w.flush()
    }
}
