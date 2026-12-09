package ne.compilexcel.engine

object Similarity {
    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(cur[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
            }
            val t = prev; prev = cur; cur = t
        }
        return prev[b.length]
    }

    /** 1.0 = identique, 0.0 = rien en commun. */
    fun ratio(a: String, b: String): Double {
        val max = maxOf(a.length, b.length)
        return if (max == 0) 1.0 else 1.0 - levenshtein(a, b).toDouble() / max
    }
}

/** Niveau de confiance d'une correspondance. Seules EXACTE et MEMORISEE sont validées d'office. */
enum class MatchConfidence(val label: String, val certain: Boolean) {
    MEMORISEE("Mémorisée", true),
    EXACTE("Identique", true),
    PROBABLE("Probable – à confirmer", false),
    MANUELLE("Choisie par l'utilisateur", true),
    AUCUNE("Non trouvée", false),
}

data class ColumnMatch(val templateIndex: Int, val sourceIndex: Int?, val confidence: MatchConfidence, val score: Double)

data class MatchResult(
    val matches: List<ColumnMatch>,          // une entrée par colonne du modèle
    val extraSourceColumns: List<Int>,       // colonnes du fichier non utilisées
) {
    val needsConfirmation: Boolean get() = matches.any { it.sourceIndex != null && !it.confidence.certain }
}

object ColumnMatcher {

    /** Mots sans valeur discriminante dans un en-tête. */
    private val STOP = setOf("de", "du", "des", "d", "la", "le", "les", "l", "et", "en", "a", "au", "aux", "n", "no", "nº")

    /** Synonymes usuels : chaque groupe désigne la même information. */
    private val SYNONYMS: List<Set<String>> = listOf(
        setOf("effectif", "nombre eleves", "nb eleves", "nbre eleves", "total eleves", "effectif total", "nombre d eleves"),
        setOf("telephone", "tel", "contact", "numero telephone", "num tel", "portable", "cellulaire", "phone", "n tel"),
        setOf("date naissance", "date de naissance", "ne le", "nee le", "ne e le", "ddn", "naissance"),
        setOf("lieu naissance", "lieu de naissance", "a", "ne a"),
        setOf("matricule", "mle", "numero matricule", "n matricule", "id", "identifiant"),
        setOf("nom", "nom de famille", "noms"),
        setOf("prenom", "prenoms"),
        setOf("nom prenom", "nom et prenom", "nom et prenoms", "noms et prenoms", "nom prenoms", "nom complet"),
        setOf("etablissement", "nom etablissement", "ecole", "nom ecole", "college", "lycee", "structure"),
        setOf("sexe", "genre", "s"),
        setOf("n", "no", "numero", "num", "ordre", "n ordre", "numero ordre", "n d ordre", "numero d ordre", "rang"),
        setOf("classe", "niveau"),
        setOf("observation", "observations", "obs", "remarque", "remarques"),
        setOf("region", "dren"),
        setOf("commune", "localite"),
    )

    /** Titre fabriqué par l'application pour une colonne sans en-tête (« Colonne 7 »). */
    fun isPlaceholder(header: String): Boolean = Regex("^colonne \\d+$").matches(TypeConverter.key(header))

    fun normalize(header: String): String {
        val k = TypeConverter.key(header)
        // « N° » ne contient que des mots vides : on garde alors la clé complète
        return k.split(' ').filter { it.isNotEmpty() && it !in STOP }.joinToString(" ").ifEmpty { k }
    }

    /** Forme comparable sans tenir compte de l'ordre ni du pluriel : « Noms et prénoms » = « Prénom et Nom ». */
    private fun bag(n: String): String =
        n.split(' ').filter { it.isNotEmpty() }.map { if (it.length > 3 && it.endsWith("s")) it.dropLast(1) else it }.sorted().joinToString(" ")

    private fun synonymGroup(n: String): Int =
        SYNONYMS.indexOfFirst { g -> g.any { bag(normalize(it)) == bag(n) } }

    /** Score de ressemblance entre un nom de colonne du modèle et un en-tête de fichier. */
    fun score(templateName: String, header: String): Double {
        val a = normalize(templateName)
        val b = normalize(header)
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        if (bag(a) == bag(b)) return 0.95
        val ga = synonymGroup(a)
        if (ga >= 0 && ga == synonymGroup(b)) return 0.9
        val ta = a.split(' ').toSet()
        val tb = b.split(' ').toSet()
        val inter = ta.intersect(tb).size.toDouble()
        val jaccard = inter / ta.union(tb).size
        var s = maxOf(jaccard, Similarity.ratio(a, b))
        // « Établissement » ⊂ « Nom établissement »
        if (inter > 0 && (ta.containsAll(tb) || tb.containsAll(ta))) s = maxOf(s, 0.8)
        return s
    }

    /**
     * Associe chaque colonne du modèle à au plus une colonne du fichier.
     * @param memory correspondances mémorisées pour ce modèle : en-tête normalisé → nom de colonne du modèle
     */
    fun match(template: List<ColumnDef>, headers: List<String>, memory: Map<String, String>): MatchResult {
        val result = arrayOfNulls<ColumnMatch>(template.size)
        val usedSource = HashSet<Int>()
        val normHeaders = headers.map { normalize(it) }

        // 1. Correspondances mémorisées
        for ((si, nh) in normHeaders.withIndex()) {
            // « Colonne 7 » est un titre fabriqué pour une colonne sans en-tête : il ne désigne rien de précis
            if (nh.isEmpty() || isPlaceholder(headers[si])) continue
            val target = memory[nh] ?: continue
            val ti = template.indexOfFirst { it.name == target }
            if (ti >= 0 && result[ti] == null) {
                result[ti] = ColumnMatch(ti, si, MatchConfidence.MEMORISEE, 1.0)
                usedSource += si
            }
        }
        // 2. Égalité exacte
        for ((ti, col) in template.withIndex()) {
            if (result[ti] != null) continue
            val n = normalize(col.name)
            val si = normHeaders.indices.firstOrNull { it !in usedSource && normHeaders[it] == n && n.isNotEmpty() }
            if (si != null) { result[ti] = ColumnMatch(ti, si, MatchConfidence.EXACTE, 1.0); usedSource += si }
        }
        // 3. Ressemblance : affectation gloutonne par score décroissant
        val candidates = ArrayList<ColumnMatch>()
        for ((ti, col) in template.withIndex()) {
            if (result[ti] != null) continue
            for (si in headers.indices) {
                if (si in usedSource) continue
                val sc = score(col.name, headers[si])
                if (sc >= 0.6) candidates += ColumnMatch(ti, si, MatchConfidence.PROBABLE, sc)
            }
        }
        for (c in candidates.sortedByDescending { it.score }) {
            if (result[c.templateIndex] != null || c.sourceIndex in usedSource) continue
            result[c.templateIndex] = c
            usedSource += c.sourceIndex!!
        }
        val matches = template.indices.map { result[it] ?: ColumnMatch(it, null, MatchConfidence.AUCUNE, 0.0) }
        val extras = headers.indices.filter { it !in usedSource && headers[it].isNotBlank() }
        return MatchResult(matches, extras)
    }
}
