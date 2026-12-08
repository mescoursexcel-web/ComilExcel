package ne.compilexcel.engine

/**
 * Année de l'examen réglée dans les Paramètres (ex. 2027).
 * Elle remplace l'année écrite dans le nom d'une compilation ou d'un modèle
 * (« Candidats BEPC 2026 » → « Candidats BEPC 2027 ») dans les messages et les exports.
 */
object ExamYear {
    private val YEAR = Regex("(?<!\\d)(19|20)\\d{2}(?!\\d)")

    /** Année valide (2000–2100) ou null si le texte est vide ou incorrect. */
    fun parse(text: String): Int? = text.trim().toIntOrNull()?.takeIf { it in 2000..2100 }

    /**
     * Titre avec l'année de l'examen : l'année présente dans le titre est remplacée,
     * sinon l'année est ajoutée à la fin. Sans année réglée, le titre reste tel quel.
     * Si le titre contient plusieurs années (ex. « 2026-2027 »), il n'est pas modifié.
     */
    fun apply(title: String, year: Int?): String {
        if (year == null) return title
        val found = YEAR.findAll(title).toList()
        return when (found.size) {
            0 -> "${title.trimEnd()} $year".trim()
            1 -> title.replaceRange(found[0].range, year.toString())
            else -> title
        }
    }
}
