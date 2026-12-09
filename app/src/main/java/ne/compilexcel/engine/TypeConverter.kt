package ne.compilexcel.engine

import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object DateFormats {
    private val FR: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
    val EXCEL_EPOCH: LocalDate = LocalDate.of(1899, 12, 30)
    fun format(d: LocalDate): String = d.format(FR)
    fun fromSerial(serial: Double, date1904: Boolean = false): LocalDate =
        (if (date1904) LocalDate.of(1904, 1, 1) else EXCEL_EPOCH).plusDays(Math.floor(serial).toLong())
    fun toSerial(d: LocalDate): Long = ChronoUnit.DAYS.between(EXCEL_EPOCH, d)
}

/** Ordre jour/mois utilisé pour les dates écrites en texte du type 05/06/2020. */
enum class DateOrder(val label: String) { DAY_FIRST("jj/mm/aaaa"), MONTH_FIRST("mm/jj/aaaa") }

/** Résultat de l'analyse de l'ordre jour/mois d'une colonne de dates. */
data class DateOrderDetection(val order: DateOrder, val certain: Boolean, val conflict: Boolean, val ambiguousCount: Int)

data class Conversion(val value: TypedValue, val kind: AnomalyKind? = null, val message: String? = null, val suggestion: String? = null)

object TypeConverter {

    private val SMALL_WORDS = setOf("de", "du", "des", "la", "le", "les", "et", "à", "au", "aux", "en", "sur", "sous", "pour", "par")
    private val ELISIONS = setOf("d", "l")
    private val ROMAN = Regex("^(?i)(i{1,3}|iv|v|vi{0,3}|ix|x{1,3})$")

    /** Sigles toujours écrits en majuscules, même si le texte d'origine est tout en majuscules ou tout en minuscules. */
    val ACRONYMS = mutableSetOf(
        "CES", "CEG", "CEA", "CEM", "CET", "CSP", "CFPT", "CFM", "CMS", "CSI", "EP", "EPP", "EPF", "EFA",
        "DREN", "DDEN", "DRENA", "DDENA", "DREP", "IEP", "IEPD", "IEA", "IPR", "MEN", "MEP", "MES", "BEPC", "CFEPD",
        "ONG", "CNSS", "CHR", "CHU", "ENS", "ENI", "UAM", "ABM", "ZAM", "BP", "SARL", "SA",
    )

    fun stripAccents(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")

    /** Clé de comparaison : minuscules, sans accents, espaces uniformes. */
    fun key(s: String): String =
        stripAccents(s).lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()

    fun cleanSpaces(s: String): String = s.replace(' ', ' ').replace(Regex("\\s+"), " ").trim()

    // ---------------------------------------------------------------- Nompropre
    fun properName(input: String): String {
        // « Niamey. » → « Niamey » : ponctuation parasite en fin de cellule retirée
        val s = cleanSpaces(input).trimEnd('.', ',', ';', ':').trim()
        if (s.isEmpty()) return s
        val allCaps = s == s.uppercase()
        val words = s.split(' ')
        return words.mapIndexed { i, w -> properWord(w, first = i == 0, allCaps = allCaps) }.joinToString(" ")
    }

    private fun properWord(w: String, first: Boolean, allCaps: Boolean): String {
        if (w.isEmpty()) return w
        val letters = w.filter { it.isLetter() }
        // Sigles (CEG, CES, DREN) et chiffres romains conservés si le reste du texte n'est pas en majuscules
        if (letters.isNotEmpty() && letters.uppercase() in ACRONYMS) return w.uppercase()
        if (!allCaps && letters.length in 2..5 && letters == letters.uppercase() && letters.any { it.isLetter() }) return w
        if (ROMAN.matches(w) && !first && w == w.uppercase()) return w
        val lower = w.lowercase()
        if (!first && lower in SMALL_WORDS) return lower
        // Segments séparés par trait d'union ou apostrophe
        val sb = StringBuilder()
        var start = true
        var segment = StringBuilder()
        fun flushSegment(sep: Char?) {
            val seg = segment.toString()
            if (seg.isNotEmpty()) {
                val elision = sep != null && (sep == '\'' || sep == '’') && seg.lowercase() in ELISIONS && !(first && sb.isEmpty())
                sb.append(if (elision) seg.lowercase() else seg.lowercase().replaceFirstChar { it.titlecase() })
            }
            if (sep != null) sb.append(sep)
            segment = StringBuilder()
            start = true
        }
        for (c in w) {
            // « Bangou/tondibiah » → « Bangou/Tondibiah », « Ahepe (togo) » → « Ahepe (Togo) »
            if (c == '-' || c == '\'' || c == '’' || c == '/' || c == '(' || c == ')') flushSegment(c) else { segment.append(c); start = false }
        }
        flushSegment(null)
        return sb.toString()
    }

    // ---------------------------------------------------------------- Dates
    private val MONTHS = mapOf(
        "janvier" to 1, "janv" to 1, "jan" to 1, "fevrier" to 2, "fevr" to 2, "fev" to 2, "mars" to 3, "mar" to 3,
        "avril" to 4, "avr" to 4, "mai" to 5, "juin" to 6, "juillet" to 7, "juil" to 7, "aout" to 8,
        "septembre" to 9, "sept" to 9, "sep" to 9, "octobre" to 10, "oct" to 10, "novembre" to 11, "nov" to 11,
        "decembre" to 12, "dec" to 12,
        "january" to 1, "february" to 2, "march" to 3, "april" to 4, "may" to 5, "june" to 6, "july" to 7,
        "august" to 8, "aug" to 8, "september" to 9, "october" to 10, "november" to 11, "december" to 12,
    )
    private val ISO = Regex("^(\\d{4})[-/.](\\d{1,2})[-/.](\\d{1,2})$")
    private val DMY = Regex("^(\\d{1,2})[-/.](\\d{1,2})[-/.](\\d{2}|\\d{4})$")
    private val TEXT_MONTH = Regex("^(\\d{1,2})(?:er)?\\s+([a-z]+)\\.?\\s+(\\d{4})$")
    private val COMPACT = Regex("^\\d{8}$")

    private fun cleanDateText(t: String): String =
        cleanSpaces(t).replace(Regex("[T ]\\d{1,2}:\\d{2}(:\\d{2})?(\\.\\d+)?$"), "").trim()

    /** Deux nombres « a/b/aaaa » où les deux sont ≤ 12 : impossible de savoir sans contexte. */
    fun dmyParts(t: String): Triple<Int, Int, Int>? {
        val m = DMY.matchEntire(cleanDateText(t)) ?: return null
        return Triple(m.groupValues[1].toInt(), m.groupValues[2].toInt(), expandYear(m.groupValues[3]))
    }

    private fun expandYear(y: String): Int {
        if (y.length == 4) return y.toInt()
        val yy = y.toInt()
        val pivot = (LocalDate.now().year % 100) + 5
        return if (yy > pivot) 1900 + yy else 2000 + yy
    }

    /** Analyse une colonne de valeurs pour déterminer l'ordre jour/mois. */
    fun detectDateOrder(values: List<RawValue>): DateOrderDetection {
        var dayFirstEvidence = 0
        var monthFirstEvidence = 0
        var ambiguous = 0
        for (v in values) {
            if (v !is RawValue.Text) continue
            val p = dmyParts(v.value) ?: continue
            when {
                p.first > 12 && p.second <= 12 -> dayFirstEvidence++
                p.second > 12 && p.first <= 12 -> monthFirstEvidence++
                p.first <= 12 && p.second <= 12 && p.first != p.second -> ambiguous++
            }
        }
        return when {
            dayFirstEvidence > 0 && monthFirstEvidence > 0 -> DateOrderDetection(DateOrder.DAY_FIRST, false, true, ambiguous)
            monthFirstEvidence > 0 -> DateOrderDetection(DateOrder.MONTH_FIRST, true, false, ambiguous)
            dayFirstEvidence > 0 -> DateOrderDetection(DateOrder.DAY_FIRST, true, false, ambiguous)
            else -> DateOrderDetection(DateOrder.DAY_FIRST, ambiguous == 0, false, ambiguous)
        }
    }

    /** « 00/00/0000 », « 0/0/0 », « --/--/---- » : date non renseignée. */
    private val PLACEHOLDER = Regex("^[0\\s/.\\-_xX]*$")

    /**
     * Fautes de frappe courantes : lettre O ou o à la place du zéro (23/O1/2011), l ou I à la place du 1,
     * séparateur doublé (08//08/2008) ou entouré d'espaces (12 / 05 / 2010).
     */
    fun repairDateText(t: String): String {
        if (!t.any { it.isDigit() }) return t
        val chars = t.toCharArray()
        for (i in chars.indices) {
            val prevDigitish = i > 0 && (chars[i - 1].isDigit() || chars[i - 1] in "/.-Oo")
            val nextDigitish = i < chars.size - 1 && (chars[i + 1].isDigit() || chars[i + 1] in "/.-Oo")
            if (!(prevDigitish || nextDigitish)) continue
            when (chars[i]) { 'O', 'o' -> chars[i] = '0'; 'l', 'I' -> chars[i] = '1' }
        }
        return String(chars).replace(Regex("\\s*([/.\\-])\\s*"), "$1").replace(Regex("([/.\\-])\\1+"), "$1")
    }

    /** Date « jj/mm/aa…a » dont l'année n'a pas 4 chiffres (19/04/208, 28/11/20210). */
    private val BAD_YEAR = Regex("^(\\d{1,2})[-/.](\\d{1,2})[-/.](\\d{3}|\\d{5,6})$")

    /** Années à 4 chiffres plausibles obtenues en ajoutant un zéro oublié ou en retirant un chiffre en trop. */
    fun yearCandidates(y: String, maxYear: Int = LocalDate.now().year): List<Int> {
        val out = LinkedHashSet<Int>()
        // Le chiffre oublié est presque toujours un zéro : 208 → 2008, 209 → 2009
        if (y.length == 3) for (pos in 0..3) out += (y.substring(0, pos) + '0' + y.substring(pos)).toInt()
        if (y.length == 5) for (pos in y.indices) out += y.removeRange(pos, pos + 1).toInt()
        return out.filter { it in 1900..maxYear }.sorted()
    }

    /** Date de naissance : colonne dont le nom contient « naissance » ou « né(e) le ». */
    fun isBirthColumn(name: String): Boolean = key(name).let { it.contains("naissance") || it.startsWith("ne le") || it.startsWith("nee le") }

    private fun safeDate(y: Int, m: Int, d: Int): LocalDate? =
        if (y !in 1900..2100) null else runCatching { LocalDate.of(y, m, d) }.getOrNull()

    fun parseDate(raw: RawValue, order: DateOrder = DateOrder.DAY_FIRST, conflict: Boolean = false): Conversion {
        when (raw) {
            RawValue.Empty -> return Conversion(TypedValue.Empty)
            is RawValue.DateValue -> return Conversion(TypedValue.DateValue(raw.value))
            is RawValue.Number -> {
                val n = raw.value
                if (n >= 1 && n < 73051) return Conversion(TypedValue.DateValue(DateFormats.fromSerial(n)))
                return invalidDate(raw.display())
            }
            is RawValue.Bool -> return invalidDate(raw.display())
            is RawValue.Text -> {}
        }
        val original = raw.value
        val cleaned = cleanDateText(original)
        if (cleaned.isEmpty()) return Conversion(TypedValue.Empty)
        if (PLACEHOLDER.matches(cleaned)) return Conversion(
            TypedValue.Empty, AnomalyKind.VALEUR_VIDE, "Date non renseignée (« ${cleaned} ») : cellule laissée vide",
        )
        val t = repairDateText(cleaned)
        if (t != cleaned) {
            val c = parseDate(RawValue.Text(t), order, conflict)
            if (c.value is TypedValue.DateValue && c.kind == null) return Conversion(
                c.value, AnomalyKind.DATE_CORRIGEE, "Faute de frappe corrigée (lettre O, séparateur doublé…)", c.value.display(),
            )
            if (c.kind != AnomalyKind.DATE_INVALIDE) return c
            return Conversion(TypedValue.Text(cleaned), c.kind, c.message, c.suggestion)
        }
        BAD_YEAR.matchEntire(t)?.let { m ->
            val (a, b) = m.groupValues[1].toInt() to m.groupValues[2].toInt()
            val (day, month) = if (order == DateOrder.MONTH_FIRST) b to a else a to b
            val dates = yearCandidates(m.groupValues[3]).mapNotNull { safeDate(it, month, day) }
            val suggestion = when (dates.size) {
                0 -> null
                1 -> DateFormats.format(dates[0])
                else -> dates.joinToString(" ou ") { DateFormats.format(it) } + " ?"
            }
            return Conversion(TypedValue.Text(original.trim()), AnomalyKind.DATE_INVALIDE,
                "L'année « ${m.groupValues[3]} » n'a pas 4 chiffres", suggestion)
        }
        ISO.matchEntire(t)?.let { m ->
            val d = safeDate(m.groupValues[1].toInt(), m.groupValues[2].toInt(), m.groupValues[3].toInt())
            return if (d != null) Conversion(TypedValue.DateValue(d)) else invalidDate(original)
        }
        dmyParts(t)?.let { (a, b, y) ->
            val ambiguous = a <= 12 && b <= 12 && a != b
            val (day, month) = if (order == DateOrder.MONTH_FIRST) b to a else a to b
            val d = safeDate(y, month, day)
                ?: return invalidDate(original, safeDate(y, day, month)?.let { "Inverser jour et mois : ${DateFormats.format(it)}" })
            if (ambiguous && conflict) {
                val alt = safeDate(y, day, month)
                return Conversion(
                    TypedValue.DateValue(d), AnomalyKind.DATE_AMBIGUE,
                    "Ordre jour/mois incertain dans ce fichier",
                    alt?.let { "${DateFormats.format(d)} ou ${DateFormats.format(it)} ?" },
                )
            }
            return Conversion(TypedValue.DateValue(d))
        }
        TEXT_MONTH.matchEntire(stripAccents(t).lowercase())?.let { m ->
            val month = MONTHS[m.groupValues[2]] ?: return invalidDate(original)
            val d = safeDate(m.groupValues[3].toInt(), month, m.groupValues[1].toInt())
            return if (d != null) Conversion(TypedValue.DateValue(d)) else invalidDate(original)
        }
        if (COMPACT.matches(t)) {
            val dmy = safeDate(t.substring(4).toInt(), t.substring(2, 4).toInt(), t.substring(0, 2).toInt())
            val ymd = safeDate(t.substring(0, 4).toInt(), t.substring(4, 6).toInt(), t.substring(6).toInt())
            if (dmy != null && ymd == null) return Conversion(TypedValue.DateValue(dmy))
            if (ymd != null && dmy == null) return Conversion(TypedValue.DateValue(ymd))
            if (dmy != null && ymd != null) return Conversion(
                TypedValue.DateValue(dmy), AnomalyKind.DATE_AMBIGUE, "Date compacte ambiguë",
                "${DateFormats.format(dmy)} ou ${DateFormats.format(ymd)} ?",
            )
        }
        // Séparateur oublié (« 20/042007 ») : 8 chiffres lus jj mm aaaa, proposés sans être appliqués
        val digits = t.filter { it.isDigit() }
        if (digits.length == 8) safeDate(digits.substring(4).toInt(), digits.substring(2, 4).toInt(), digits.substring(0, 2).toInt())?.let {
            return invalidDate(original, DateFormats.format(it))
        }
        return invalidDate(original)
    }

    /**
     * Dates lues correctement mais invraisemblables : année hors 1900–2100 (3010 au lieu de 2010),
     * date de naissance dans le futur ou de plus de 100 ans.
     */
    fun checkPlausible(c: Conversion, raw: RawValue, birth: Boolean, today: LocalDate = LocalDate.now()): Conversion {
        val d = (c.value as? TypedValue.DateValue)?.value ?: return c
        if (c.kind != null && c.kind != AnomalyKind.DATE_CORRIGEE) return c
        val shown = raw.display().trim().ifEmpty { DateFormats.format(d) }
        val fixed = fixCentury(d, today, birth)
        if (d.year !in 1900..2100) return Conversion(c.value, AnomalyKind.DATE_INVALIDE, "Année impossible (${d.year})", fixed?.let(DateFormats::format))
        if (birth && d.isAfter(today)) return Conversion(c.value, AnomalyKind.DATE_INVALIDE, "Date de naissance dans le futur ($shown)", fixed?.let(DateFormats::format))
        if (birth && d.isBefore(today.minusYears(100))) return Conversion(c.value, AnomalyKind.DATE_INVALIDE, "Date de naissance de plus de 100 ans ($shown)", fixed?.let(DateFormats::format))
        return c
    }

    /** 3010 → 2010, 1012 → 2012 : premier chiffre de l'année mal tapé, seulement si une seule correction est plausible. */
    private fun fixCentury(d: LocalDate, today: LocalDate, birth: Boolean): LocalDate? {
        val rest = d.year % 1000
        val ok = listOf(1000 + rest, 2000 + rest).mapNotNull { y -> runCatching { d.withYear(y) }.getOrNull() }
            .filter { it.year != d.year && it.year >= 1900 && (!birth || (!it.isAfter(today) && !it.isBefore(today.minusYears(100)))) && it.year <= 2100 }
        return ok.singleOrNull()
    }

    private fun invalidDate(v: String, suggestion: String? = null) =
        Conversion(TypedValue.Text(v), AnomalyKind.DATE_INVALIDE, "Date non reconnue ou impossible", suggestion)

    // ---------------------------------------------------------------- Nombres
    private val CURRENCY = Regex("(?i)(fcfa|f\\s?cfa|cfa|xof|francs?|f|€|eur|\\$|usd)\\.?")

    fun parseNumber(text: String): Double? {
        var t = text.replace(' ', ' ').replace(' ', ' ').trim()
        if (t.isEmpty()) return null
        t = t.replace(" ", "")
        val lastComma = t.lastIndexOf(',')
        val lastDot = t.lastIndexOf('.')
        t = when {
            lastComma >= 0 && lastDot >= 0 ->
                if (lastComma > lastDot) t.replace(".", "").replace(',', '.') else t.replace(",", "")
            lastComma >= 0 -> if (Regex("^-?\\d{1,3}(,\\d{3}){2,}$").matches(t)) t.replace(",", "") else t.replace(',', '.')
            lastDot >= 0 && Regex("^-?\\d{1,3}(\\.\\d{3}){2,}$").matches(t) -> t.replace(".", "")
            else -> t
        }
        if (!Regex("^[-+]?\\d+(\\.\\d+)?$").matches(t)) return null
        return t.toDoubleOrNull()
    }

    private fun numberOf(raw: RawValue, stripCurrency: Boolean): Double? = when (raw) {
        is RawValue.Number -> raw.value
        is RawValue.Text -> parseNumber(if (stripCurrency) raw.value.replace(CURRENCY, "") else raw.value)
        is RawValue.Bool -> if (raw.value) 1.0 else 0.0
        else -> null
    }

    // ---------------------------------------------------------------- Conversion générale
    fun convert(raw: RawValue, col: ColumnDef, order: DateOrder = DateOrder.DAY_FIRST, conflict: Boolean = false): Conversion {
        if (raw.isBlank()) return Conversion(TypedValue.Empty)
        return when (col.type) {
            ColumnType.TEXTE -> Conversion(TypedValue.Text(cleanSpaces(raw.display())))
            ColumnType.NOMPROPRE -> Conversion(TypedValue.Text(properName(raw.display())))
            ColumnType.DATE -> checkPlausible(parseDate(raw, order, conflict), raw, isBirthColumn(col.name))
            ColumnType.ENTIER -> {
                val n = numberOf(raw, false)
                when {
                    n == null -> bad(raw, "Nombre entier attendu")
                    n != Math.floor(n) -> Conversion(TypedValue.Number(n), AnomalyKind.FORMAT_INCORRECT, "Nombre décimal dans une colonne d'entiers", Math.round(n).toString())
                    else -> Conversion(TypedValue.Number(n))
                }
            }
            ColumnType.DECIMAL -> numberOf(raw, false)?.let { Conversion(TypedValue.Number(it)) } ?: bad(raw, "Nombre attendu")
            ColumnType.MONTANT -> numberOf(raw, true)?.let { Conversion(TypedValue.Number(it)) } ?: bad(raw, "Montant attendu")
            ColumnType.TELEPHONE -> phone(raw)
            ColumnType.MATRICULE -> Conversion(TypedValue.Text(cleanSpaces(raw.display()).uppercase()))
            ColumnType.MATRICULE_AGENT -> agentId(raw)
            ColumnType.LISTE -> listValue(raw, col)
            ColumnType.BOOLEEN -> bool(raw)
        }
    }

    private fun bad(raw: RawValue, msg: String) =
        Conversion(TypedValue.Text(raw.display()), AnomalyKind.FORMAT_INCORRECT, msg)

    private fun phone(raw: RawValue): Conversion {
        val s = raw.display().trim()
        // Plusieurs numéros dans la même cellule : « 96 96 71 44/ 90 09 89 55 »
        val parts = s.split(Regex("\\s*[/;,|]\\s*|\\s+(?:et|ou)\\s+")).map { it.trim() }.filter { it.isNotEmpty() }
        val out = ArrayList<String>()
        for (p in parts) {
            val digits = p.filter { it.isDigit() }
            val other = p.filterNot { it.isDigit() || it in " +-.()\u00A0" }
            if (other.isNotEmpty() || digits.length !in 6..15)
                return Conversion(TypedValue.Text(s), AnomalyKind.FORMAT_INCORRECT, "Numéro de téléphone invalide")
            out += when {
                p.startsWith("+") -> "+$digits"
                p.startsWith("00") && digits.length > 10 -> "+" + digits.removePrefix("00")
                else -> digits
            }
        }
        if (out.isEmpty()) return Conversion(TypedValue.Empty)
        return Conversion(TypedValue.Text(out.joinToString(" / ")))
    }

    /** Clé compacte : « H-G », « HG » et « h g » donnent la même clé. */
    private val ROMAN_DIGITS = mapOf("i" to "1", "ii" to "2", "iii" to "3", "iv" to "4", "v" to "5", "vi" to "6", "vii" to "7", "viii" to "8", "ix" to "9", "x" to "10")

    /**
     * Clé compacte : « H-G », « HG » et « h g » donnent la même clé ; « Nord1 », « Nord 1 » et « Nord I » aussi
     * (chiffres romains placés après un mot convertis en chiffres).
     */
    fun compactKey(s: String): String {
        val words = key(s).split(' ').filter { it.isNotEmpty() }
        return words.mapIndexed { i, w -> if (i > 0) ROMAN_DIGITS[w] ?: w else w }.joinToString("")
    }

    /** Table des équivalences d'une liste : clé compacte → forme retenue. */
    fun listAliases(values: List<String>): Map<String, String> {
        val map = LinkedHashMap<String, String>()
        for (entry in values) {
            val canon = entry.substringBefore('=').trim()
            if (canon.isEmpty()) continue
            map[compactKey(canon)] = canon
            if ('=' in entry) entry.substringAfter('=').split(',', ';', '/').map { it.trim() }.filter { it.isNotEmpty() }
                .forEach { map.putIfAbsent(compactKey(it), canon) }
        }
        return map
    }

    private fun listValue(raw: RawValue, col: ColumnDef): Conversion {
        val v = cleanSpaces(raw.display())
        if (col.listValues.isEmpty()) return Conversion(TypedValue.Text(v))
        listAliases(col.listValues)[compactKey(v)]?.let { return Conversion(TypedValue.Text(it)) }
        val best = col.listCanonical.maxByOrNull { Similarity.ratio(key(it), key(v)) }
        return Conversion(TypedValue.Text(v), AnomalyKind.FORMAT_INCORRECT, "Valeur absente de la liste (ajoutez-la comme équivalence si elle est correcte)", best)
    }

    /** Cherche dans un texte (ex. nom de fichier) la valeur de liste dont le nom ou une équivalence y figure. */
    fun findInText(text: String, values: List<String>): String? {
        val t = compactKey(text)
        return listAliases(values).filter { (k, _) -> k.length >= 3 && t.contains(k) }.maxByOrNull { it.key.length }?.value
    }

    /** Nom de fichier lisible : sans extension, sans « _ », sans préfixe d'export. */
    fun fileLabel(fileName: String): String =
        cleanSpaces(fileName.substringBeforeLast('.').removePrefix("Compilation_").replace('_', ' '))

    private val PLACE_WORDS = setOf("etablissement", "ecole", "college", "lycee", "lieu", "localite", "village", "commune", "region",
        "departement", "ville", "quartier", "structure", "inspection", "centre", "service", "pere", "mere", "tuteur", "parent", "fichier")

    /** Colonne contenant le nom d'une personne (« Prénom et Nom », « Nom et prénoms »), pas d'un lieu ou d'un établissement. */
    fun isPersonNameColumn(name: String): Boolean {
        val words = key(name).split(' ').toSet()
        return words.any { it in setOf("nom", "noms", "prenom", "prenoms") } && words.none { it in PLACE_WORDS }
    }

    private val FEMALE_TITLES = setOf("mme", "madame", "mlle", "mademoiselle", "hadjia", "hadja", "hajia")
    private val MALE_TITLES = setOf("m", "mr", "monsieur", "elhadj", "elh", "el", "alhadji")

    /** « F », « M » ou null d'après le titre placé devant le nom. Pas de titre : rien n'est deviné. */
    fun sexFromTitle(name: String): String? {
        val first = key(name).split(' ').firstOrNull() ?: return null
        return when (first) { in FEMALE_TITLES -> "F"; in MALE_TITLES -> "M"; else -> null }
    }

    // ---------------------------------------------------------------- Agents de l'État (Niger)
    /** Permanent : 5 ou 6 chiffres puis une lettre (159822/S, 157548X). */
    private val PERMANENT = Regex("^(\\d{5,6})\\s*[/-]?\\s*([A-Z])$")
    /** Contractuel : S suivi de 6 chiffres (S810281). */
    private val CONTRACTUEL = Regex("^S\\s*-?\\s*(\\d{6})$")

    enum class AgentKind(val label: String) { PERMANENT("Permanent"), CONTRACTUEL("Contractuel") }

    fun agentKind(id: String): AgentKind? {
        val v = cleanSpaces(id).uppercase()
        return when {
            CONTRACTUEL.matches(v) -> AgentKind.CONTRACTUEL
            PERMANENT.matches(v) -> AgentKind.PERMANENT
            else -> null
        }
    }

    private fun agentId(raw: RawValue): Conversion {
        val v = cleanSpaces(raw.display()).uppercase()
        CONTRACTUEL.matchEntire(v)?.let { return Conversion(TypedValue.Text("S" + it.groupValues[1])) }
        if (PERMANENT.matches(v)) return Conversion(TypedValue.Text(v.replace(" ", "")))
        val digits = v.filter { it.isDigit() }
        val suggestion = when {
            // « 6131389 » : le S d'un code contractuel saisi comme un 6 ?
            v.length == 7 && v.all { it.isDigit() } && (v[0] == '6' || v[0] == '5') -> "S" + v.substring(1) + " ?"
            v.startsWith("S") && digits.length != 6 -> "Un code de contractuel a 6 chiffres après le S"
            digits.length !in 5..6 && v.last().isLetter() -> "Un matricule de permanent a 5 ou 6 chiffres puis une lettre"
            else -> null
        }
        return Conversion(
            TypedValue.Text(v), AnomalyKind.FORMAT_INCORRECT,
            "Ni un matricule de permanent (ex. 159822/S) ni un code de contractuel (ex. S810281)", suggestion,
        )
    }

    private val TRUE_WORDS = setOf("oui", "o", "yes", "y", "vrai", "true", "1", "x", "ok")
    private val FALSE_WORDS = setOf("non", "n", "no", "faux", "false", "0")

    private fun bool(raw: RawValue): Conversion {
        if (raw is RawValue.Bool) return Conversion(TypedValue.Text(if (raw.value) "Oui" else "Non"))
        val k = key(raw.display())
        return when (k) {
            in TRUE_WORDS -> Conversion(TypedValue.Text("Oui"))
            in FALSE_WORDS -> Conversion(TypedValue.Text("Non"))
            else -> Conversion(TypedValue.Text(raw.display()), AnomalyKind.FORMAT_INCORRECT, "Oui ou Non attendu")
        }
    }

    // ---------------------------------------------------------------- Proposition de type
    /** Propose un type à partir du nom de colonne et d'un échantillon de valeurs. */
    fun guessType(header: String, sample: List<RawValue>): ColumnType {
        val h = key(header)
        val words = h.split(' ').flatMap { listOf(it, it.removeSuffix("s")) }.toSet()
        when {
            h.contains("date") || h.startsWith("ne le") || h.contains("naissance") && !h.contains("lieu") -> return ColumnType.DATE
            words.any { it in setOf("tel", "telephone", "phone", "portable", "cellulaire", "contact", "whatsapp") } -> return ColumnType.TELEPHONE
            (words.contains("mle") || (words.contains("matricule") && words.contains("code"))) && sample.filterNot { it.isBlank() }.take(50).let { s -> s.isNotEmpty() && s.count { agentKind(it.display()) != null } >= s.size * 0.6 } -> return ColumnType.MATRICULE_AGENT
            words.any { it in setOf("matricule", "mle", "id", "identifiant", "code", "ref", "reference", "nin", "num", "numero") } -> return ColumnType.MATRICULE
            words.any { it in setOf("montant", "prix", "cout", "salaire", "somme", "frais", "budget", "total") } && !words.contains("nombre") -> return ColumnType.MONTANT
            words.any { it in setOf("effectif", "nombre", "nb", "nbre", "age", "quantite", "qte", "rang") } -> return ColumnType.ENTIER
            words.any { it in setOf("moyenne", "note", "taux", "pourcentage", "coef", "coefficient") } -> return ColumnType.DECIMAL
            words.any { it in setOf("nom", "noms", "prenom", "prenoms", "etablissement", "ecole", "localite", "village", "commune", "region", "departement", "responsable", "directeur", "lieu", "ville", "quartier") } -> return ColumnType.NOMPROPRE
            words.any { it in setOf("sexe", "genre", "statut", "classe", "niveau", "categorie", "type", "matiere", "discipline", "specialite", "grade", "corps", "nationalite", "serie", "option", "regime") } -> return ColumnType.LISTE
        }
        val values = sample.filterNot { it.isBlank() }.take(50)
        if (values.isEmpty()) return ColumnType.TEXTE
        if (values.all { it is RawValue.DateValue }) return ColumnType.DATE
        if (values.all { it is RawValue.Bool || key(it.display()) in TRUE_WORDS + FALSE_WORDS && it !is RawValue.Number }) return ColumnType.BOOLEEN
        val texts = values.map { it.display() }
        if (texts.all { it.startsWith("0") && it.length > 1 && it.all(Char::isDigit) }) return ColumnType.MATRICULE
        if (values.all { it is RawValue.Text && parseDate(it).kind == null }) return ColumnType.DATE
        if (values.all { (it is RawValue.Number && it.value == Math.floor(it.value)) || (it is RawValue.Text && parseNumber(it.value)?.let { n -> n == Math.floor(n) } == true) }) return ColumnType.ENTIER
        if (values.all { it is RawValue.Number || (it is RawValue.Text && parseNumber(it.value) != null) }) return ColumnType.DECIMAL
        return ColumnType.TEXTE
    }
}
