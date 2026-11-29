package ne.compilexcel.engine

/** Effectifs d'une colonne : valeur → nombre de lignes. */
data class StatBlock(val column: String, val entries: List<Pair<String, Int>>, val total: Int)

/** Tableau croisé : lignes × colonnes. */
data class CrossTab(val rowColumn: String, val colColumn: String, val rowLabels: List<String>, val colLabels: List<String>, val counts: List<List<Int>>)

object Stats {
    private const val EMPTY = "(vide)"

    /** Colonnes qui se prêtent à un comptage (catégories), dans l'ordre du modèle. */
    fun categoricalColumns(cols: List<ColumnDef>, rows: List<List<TypedValue>>): List<Int> = cols.indices.filter { i ->
        val c = cols[i]
        when (c.type) {
            ColumnType.LISTE, ColumnType.BOOLEEN, ColumnType.MATRICULE_AGENT -> true
            ColumnType.NOMPROPRE, ColumnType.TEXTE -> {
                val distinct = rows.asSequence().map { TypeConverter.key(it.getOrElse(i) { TypedValue.Empty }.display()) }.toSet().size
                distinct in 1..60 && distinct < rows.size
            }
            else -> false
        }
    }

    private fun label(c: ColumnDef, v: TypedValue): String {
        val d = v.display()
        if (d.isBlank()) return EMPTY
        return if (c.type == ColumnType.MATRICULE_AGENT) TypeConverter.agentKind(d)?.label ?: "Non reconnu" else d
    }

    fun counts(cols: List<ColumnDef>, rows: List<List<TypedValue>>, index: Int): StatBlock {
        val c = cols[index]
        val map = LinkedHashMap<String, Int>()
        val shown = HashMap<String, String>()
        for (r in rows) {
            val l = label(c, r.getOrElse(index) { TypedValue.Empty })
            val k = TypeConverter.key(l)
            shown.putIfAbsent(k, l)
            map[k] = (map[k] ?: 0) + 1
        }
        val entries = map.entries.map { shown[it.key]!! to it.value }.sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
        val title = if (c.type == ColumnType.MATRICULE_AGENT) "Statut (d'après « ${c.name} »)" else c.name
        return StatBlock(title, entries, rows.size)
    }

    fun crossTab(cols: List<ColumnDef>, rows: List<List<TypedValue>>, rowIndex: Int, colIndex: Int): CrossTab {
        val rl = counts(cols, rows, rowIndex).entries.map { it.first }
        val cl = counts(cols, rows, colIndex).entries.map { it.first }.take(12)
        val ri = rl.withIndex().associate { TypeConverter.key(it.value) to it.index }
        val ci = cl.withIndex().associate { TypeConverter.key(it.value) to it.index }
        val grid = List(rl.size) { IntArray(cl.size) }
        for (r in rows) {
            val a = ri[TypeConverter.key(label(cols[rowIndex], r.getOrElse(rowIndex) { TypedValue.Empty }))] ?: continue
            val b = ci[TypeConverter.key(label(cols[colIndex], r.getOrElse(colIndex) { TypedValue.Empty }))] ?: continue
            grid[a][b]++
        }
        return CrossTab(cols[rowIndex].name, cols[colIndex].name, rl, cl, grid.map { it.toList() })
    }

    /** Feuille « Statistiques » ajoutée au classeur exporté : une ligne par valeur de chaque colonne. */
    fun sheet(cols: List<ColumnDef>, rows: List<List<TypedValue>>): SheetSpec {
        val out = ArrayList<List<TypedValue>>()
        out += listOf(TypedValue.Text("Ensemble"), TypedValue.Text("Total des lignes"), TypedValue.Number(rows.size.toDouble()), TypedValue.Number(100.0))
        for (i in categoricalColumns(cols, rows)) {
            val b = counts(cols, rows, i)
            for ((v, n) in b.entries) out += listOf(
                TypedValue.Text(b.column), TypedValue.Text(v), TypedValue.Number(n.toDouble()),
                TypedValue.Number(Math.round(n * 1000.0 / b.total.coerceAtLeast(1)) / 10.0),
            )
        }
        return SheetSpec(
            "Statistiques",
            listOf(ColumnDef("Colonne"), ColumnDef("Valeur"), ColumnDef("Effectif", ColumnType.ENTIER), ColumnDef("Pourcentage (%)", ColumnType.DECIMAL)),
            out,
        )
    }
}
