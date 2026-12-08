package ne.compilexcel.data

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import ne.compilexcel.engine.ColumnDef
import ne.compilexcel.engine.TypedValue
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** En-tête officiel et bloc de signature du PDF. */
data class PdfSettings(
    val letterhead: String,
    val city: String,
    val signerTitle: String,
    val signerName: String,
    val landscape: Boolean,
) {
    companion object {
        val DEFAULT_LETTERHEAD = listOf(
            "RÉPUBLIQUE DU NIGER",
            "MINISTÈRE DE L'ÉDUCATION NATIONALE, DE L'ALPHABÉTISATION ET DE LA PROMOTION DES LANGUES",
            "DIRECTION RÉGIONALE DE L'ÉDUCATION NATIONALE DE NIAMEY",
            "INSPECTION DE L'ENSEIGNEMENT SECONDAIRE GÉNÉRAL DE NIAMEY 1",
        ).joinToString("\n")
    }
}

/** Liste prête à imprimer et signer : en-tête du ministère, tableau paginé, « Fait à … le … », signataire. */
object PdfExporter {
    private const val A4_W = 595
    private const val A4_H = 842
    private const val MARGIN = 28f

    fun write(s: PdfSettings, title: String, cols: List<ColumnDef>, rows: List<List<TypedValue>>, out: OutputStream) {
        val pageW = if (s.landscape) A4_H else A4_W
        val pageH = if (s.landscape) A4_W else A4_H
        val doc = PdfDocument()
        val text = Paint().apply { isAntiAlias = true; color = Color.BLACK; textSize = 8.5f }
        val bold = Paint(text).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val headPaint = Paint(bold).apply { color = Color.WHITE }
        val fill = Paint().apply { color = Color.rgb(11, 93, 75) }
        val zebra = Paint().apply { color = Color.rgb(240, 245, 243) }
        val line = Paint().apply { color = Color.rgb(170, 180, 176); strokeWidth = 0.5f }
        val usable = pageW - 2 * MARGIN

        // Largeur de chaque colonne proportionnelle au texte le plus long (bornée), puis ajustée à la page
        val cells = rows.map { r -> cols.indices.map { r.getOrElse(it) { TypedValue.Empty }.display() } }
        val natural = cols.indices.map { i ->
            val longest = (cells.asSequence().take(500).map { text.measureText(it[i]) } + sequenceOf(bold.measureText(cols[i].name))).maxOrNull() ?: 20f
            longest.coerceIn(22f, 190f) + 8f
        }
        val scale = usable / natural.sum()
        val widths = natural.map { it * scale }
        val rowH = 13f

        var pageNo = 0
        var page: PdfDocument.Page? = null
        var y = 0f
        val total = rows.size

        fun header(canvas: android.graphics.Canvas) {
            var x = MARGIN
            canvas.drawRect(MARGIN, y, MARGIN + usable, y + rowH + 3, fill)
            cols.forEachIndexed { i, c -> canvas.drawText(fit(c.name, headPaint, widths[i] - 6), x + 3, y + rowH - 2, headPaint); x += widths[i] }
            y += rowH + 3
        }

        fun newPage() {
            page?.let { finishPage(doc, it, pageNo, s, text) }
            pageNo++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageW, pageH, pageNo).create())
            val canvas = page!!.canvas
            y = MARGIN
            if (pageNo == 1) {
                val small = Paint(bold).apply { textSize = 8f }
                for (l in s.letterhead.lines().filter { it.isNotBlank() }) {
                    canvas.drawText(fit(l, small, usable / 2), MARGIN, y + 8, small); y += 11
                }
                y += 10
                val titlePaint = Paint(bold).apply { textSize = 13f; textAlign = Paint.Align.CENTER }
                for (l in wrap(title.uppercase(Locale.FRANCE), titlePaint, usable).take(3)) {
                    canvas.drawText(fit(l, titlePaint, usable), pageW / 2f, y + 12, titlePaint); y += 16
                }
                y += 2
                val sub = Paint(text).apply { textAlign = Paint.Align.CENTER; color = Color.DKGRAY }
                canvas.drawText("Effectif : $total", pageW / 2f, y + 9, sub)
                y += 18
            }
            header(canvas)
        }

        newPage()
        cells.forEachIndexed { ri, r ->
            if (y + rowH > pageH - MARGIN - 20) newPage()
            val canvas = page!!.canvas
            if (ri % 2 == 1) canvas.drawRect(MARGIN, y, MARGIN + usable, y + rowH, zebra)
            var x = MARGIN
            r.forEachIndexed { i, v -> canvas.drawText(fit(v, text, widths[i] - 6), x + 3, y + rowH - 3.5f, text); x += widths[i] }
            canvas.drawLine(MARGIN, y + rowH, MARGIN + usable, y + rowH, line)
            y += rowH
        }
        // Bloc « Fait à … le … » et signature, sur une nouvelle page s'il ne tient pas
        if (y + 80 > pageH - MARGIN - 20) newPage()
        val canvas = page!!.canvas
        val date = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date())
        val right = Paint(text).apply { textAlign = Paint.Align.CENTER; textSize = 10f }
        val rightBold = Paint(right).apply { typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val cx = MARGIN + usable * 0.78f
        y += 26
        canvas.drawText("Fait à ${s.city}, le $date", cx, y, right); y += 18
        canvas.drawText(s.signerTitle, cx, y, rightBold); y += 46
        if (s.signerName.isNotBlank()) canvas.drawText(s.signerName, cx, y, rightBold)
        finishPage(doc, page!!, pageNo, s, text)
        doc.writeTo(out)
        doc.close()
    }

    private fun finishPage(doc: PdfDocument, page: PdfDocument.Page, no: Int, s: PdfSettings, text: Paint) {
        val p = Paint(text).apply { textAlign = Paint.Align.RIGHT; color = Color.GRAY; textSize = 7.5f }
        val w = page.info.pageWidth
        val h = page.info.pageHeight
        page.canvas.drawText("Page $no", w - MARGIN, h - 14f, p)
        doc.finishPage(page)
    }

    /** Découpe le texte en lignes, mot par mot, pour qu'il tienne dans la largeur. */
    private fun wrap(t: String, p: Paint, max: Float): List<String> {
        val lines = mutableListOf<String>(); var cur = ""
        for (w in t.split(' ').filter { it.isNotEmpty() }) {
            val next = if (cur.isEmpty()) w else "$cur $w"
            if (cur.isNotEmpty() && p.measureText(next) > max) { lines += cur; cur = w } else cur = next
        }
        if (cur.isNotEmpty()) lines += cur
        return lines.ifEmpty { listOf("") }
    }

    /** Coupe le texte avec « … » s'il dépasse la largeur disponible. */
    private fun fit(t: String, p: Paint, max: Float): String {
        if (p.measureText(t) <= max) return t
        var end = t.length
        while (end > 0 && p.measureText(t.substring(0, end) + "…") > max) end--
        return t.substring(0, end) + "…"
    }
}
