package ne.compilexcel.engine

/** Où le nom de l'établissement a été trouvé dans un fichier source. */
enum class EstablishmentSource(val label: String) {
    TITRE("titre du tableau"),
    FEUILLE("nom de la feuille"),
    NOM_FICHIER("nom du fichier"),
    BAS_DE_PAGE("bas de page"),
}

/**
 * Établissement trouvé dans un fichier dont la colonne Établissement est absente.
 * [inList] : la valeur figure dans la liste des établissements du modèle (ou dans ses abréviations).
 */
data class EstablishmentGuess(val value: String, val source: EstablishmentSource, val inList: Boolean)

/**
 * Recherche du nom de l'établissement quand le fichier n'a pas de colonne Établissement :
 * lignes de titre au-dessus des en-têtes, nom de la feuille, nom du fichier, puis mentions de bas de page.
 */
object EstablishmentDetector {

    private val COLUMN_WORDS = setOf("etablissement", "etablissements", "ecole", "college", "lycee", "structure")

    /** Colonne du modèle qui reçoit le nom de l'établissement (null si le modèle n'en a pas). */
    fun column(template: List<ColumnDef>): Int? = template.indices.firstOrNull { i ->
        val c = template[i]
        c.auto != AutoFill.STATUT_ETABLISSEMENT && c.auto != AutoFill.STATUT_AGENT && c.auto != AutoFill.SEXE_TITRE &&
            (c.listRef == "ETABLISSEMENTS" || TypeConverter.key(c.name).split(' ').any { it in COLUMN_WORDS } &&
                TypeConverter.key(c.name).split(' ').none { it in setOf("statut", "type", "code", "adresse", "telephone", "tel", "region", "commune") })
    }

    /** Sigles et mots qui commencent un nom d'établissement. */
    private val PREFIX = Regex(
        "(?i)(?<![\\p{L}\\d])(CEG|CES|CSP|CEM|CET|CEA|CFPT|CS|GS|EPP|EP|Lyc[ée]e|Coll[èe]ge|Complexe(?:\\s+scolaire)?|Groupe\\s+scolaire|[ÉE]cole|Institut|Cours|M[ée]dersa|Franco[- ]arabe)(?![\\p{L}])",
    )

    /** Fin du nom : mots qui suivent souvent le nom dans un titre ou un nom de fichier. */
    private val STOP = Regex(
        "(?i)\\s*(?:[|;]|\\s[-–—]\\s|\\(|\\b(?:liste|listes|bepc|cfepd|bac|ann[ée]e|session|candidats?|[ée]l[èe]ves|effectifs?|classe|inspection|iesg|iefa|dren|t[ée]l)\\b|\\b20\\d\\d\\b).*$",
    )

    /** « Établissement : CEG Tondibiah », « Nom de l'école | CES Diori Hamani ». */
    private val LABEL = Regex("(?i)(?:nom\\s+de\\s+l.)?(?:[ée]tablissement|[ée]cole|coll[èe]ge|lyc[ée]e)\\s*(?:d.origine)?\\s*[:|]+\\s*(.+)")

    fun detect(table: SourceTable, fileName: String, col: ColumnDef): EstablishmentGuess? {
        val footers = table.rows.takeLast(15).map { r -> r.cells.filterNot { it.isBlank() }.joinToString(" | ") { it.display() } }
            .filter { it.isNotBlank() && Compiler.isFooterText(it) }
        val sources = buildList {
            table.preamble.forEach { add(EstablishmentSource.TITRE to it) }
            add(EstablishmentSource.FEUILLE to table.sheetName)
            add(EstablishmentSource.NOM_FICHIER to TypeConverter.fileLabel(fileName))
            footers.forEach { add(EstablishmentSource.BAS_DE_PAGE to it) }
        }
        // 1. Un établissement de la liste (nom ou abréviation) cité quelque part : réponse sûre
        if (col.listValues.isNotEmpty()) for ((src, text) in sources) {
            TypeConverter.findInText(text, col.listValues)?.let { return EstablishmentGuess(it, src, true) }
        }
        // 2. Sinon, un nom qui ressemble à un établissement (« CEG … », « Établissement : … »)
        for ((src, text) in sources) {
            if (src == EstablishmentSource.FEUILLE && text.matches(Regex("(?i)(feuil|sheet|feuille)\\s*\\d*"))) continue
            val name = extractName(text) ?: continue
            return EstablishmentGuess(name, src, false)
        }
        return null
    }

    /** Nom d'établissement contenu dans un texte, ou null. */
    fun extractName(text: String): String? {
        val t = TypeConverter.cleanSpaces(text)
        val labelled = LABEL.find(t)?.groupValues?.get(1)?.let(::cut)
        if (!labelled.isNullOrBlank() && labelled.any { it.isLetter() }) return TypeConverter.properName(labelled)
        val m = PREFIX.find(t) ?: return null
        val name = cut(t.substring(m.range.first))
        // Le sigle seul (« CEG ») ne suffit pas
        if (name.split(' ').size < 2) return null
        return TypeConverter.properName(name)
    }

    private fun cut(s: String): String = STOP.replace(s, "").trim().trimEnd('.', ',', ':', '-', '_').trim()
}
