package ne.compilexcel.engine

/**
 * Lecteur XML minimal en flux (pull), sans dépendance Android ni StAX.
 * Suffisant pour les parties d'un fichier .xlsx (workbook, sheets, sharedStrings, styles).
 */
class MiniXml(private val s: String) {
    enum class Event { START, END, TEXT, EOF }

    private var pos = 0
    var event: Event = Event.EOF; private set
    /** Nom local de la balise (préfixe d'espace de noms retiré). */
    var name: String = ""; private set
    var text: String = ""; private set
    var attrs: Map<String, String> = emptyMap(); private set
    var selfClosing = false; private set
    private var pendingEnd = false

    fun attr(localName: String): String? = attrs[localName]

    fun next(): Event {
        if (pendingEnd) {
            pendingEnd = false
            event = Event.END
            return event
        }
        while (true) {
            if (pos >= s.length) { event = Event.EOF; return event }
            if (s[pos] != '<') {
                val end = s.indexOf('<', pos).let { if (it < 0) s.length else it }
                text = decode(s.substring(pos, end))
                pos = end
                event = Event.TEXT
                return event
            }
            when {
                s.startsWith("<?", pos) -> { pos = idx("?>", pos) + 2 }
                s.startsWith("<!--", pos) -> { pos = idx("-->", pos) + 3 }
                s.startsWith("<![CDATA[", pos) -> {
                    val end = idx("]]>", pos)
                    text = s.substring(pos + 9, end)
                    pos = end + 3
                    event = Event.TEXT
                    return event
                }
                s.startsWith("<!", pos) -> { pos = idx(">", pos) + 1 }
                s.startsWith("</", pos) -> {
                    val end = idx(">", pos)
                    name = local(s.substring(pos + 2, end).trim())
                    pos = end + 1
                    event = Event.END
                    return event
                }
                else -> { parseStart(); return event }
            }
        }
    }

    private fun idx(token: String, from: Int): Int {
        val i = s.indexOf(token, from)
        if (i < 0) throw ReadException("XML mal formé")
        return i
    }

    private fun parseStart() {
        var i = pos + 1
        val nameStart = i
        while (i < s.length && !s[i].isWhitespace() && s[i] != '>' && s[i] != '/') i++
        name = local(s.substring(nameStart, i))
        val map = HashMap<String, String>(4)
        while (true) {
            while (i < s.length && s[i].isWhitespace()) i++
            if (i >= s.length) throw ReadException("XML mal formé")
            if (s[i] == '>') { selfClosing = false; i++; break }
            if (s[i] == '/' && i + 1 < s.length && s[i + 1] == '>') { selfClosing = true; i += 2; break }
            val aStart = i
            while (i < s.length && s[i] != '=' && !s[i].isWhitespace() && s[i] != '>') i++
            val aName = local(s.substring(aStart, i))
            while (i < s.length && s[i].isWhitespace()) i++
            if (i < s.length && s[i] == '=') {
                i++
                while (i < s.length && s[i].isWhitespace()) i++
                val q = s[i]
                val vEnd = s.indexOf(q, i + 1)
                if (vEnd < 0) throw ReadException("XML mal formé")
                map[aName] = decode(s.substring(i + 1, vEnd))
                i = vEnd + 1
            }
        }
        attrs = map
        pos = i
        event = Event.START
        if (selfClosing) pendingEnd = true
    }

    private fun local(n: String): String = n.substringAfter(':')

    companion object {
        fun decode(raw: String): String {
            if (raw.indexOf('&') < 0) return raw
            val sb = StringBuilder(raw.length)
            var i = 0
            while (i < raw.length) {
                val c = raw[i]
                if (c == '&') {
                    val semi = raw.indexOf(';', i)
                    if (semi > i) {
                        val ent = raw.substring(i + 1, semi)
                        val rep: String? = when {
                            ent == "amp" -> "&"
                            ent == "lt" -> "<"
                            ent == "gt" -> ">"
                            ent == "quot" -> "\""
                            ent == "apos" -> "'"
                            ent.startsWith("#x") -> ent.substring(2).toIntOrNull(16)?.let { String(Character.toChars(it)) }
                            ent.startsWith("#") -> ent.substring(1).toIntOrNull()?.let { String(Character.toChars(it)) }
                            else -> null
                        }
                        if (rep != null) { sb.append(rep); i = semi + 1; continue }
                    }
                }
                sb.append(c)
                i++
            }
            return sb.toString()
        }

        fun escape(v: String): String {
            val sb = StringBuilder(v.length + 8)
            for (c in v) {
                when {
                    c == '&' -> sb.append("&amp;")
                    c == '<' -> sb.append("&lt;")
                    c == '>' -> sb.append("&gt;")
                    c == '"' -> sb.append("&quot;")
                    c == '\t' || c == '\n' || c == '\r' -> sb.append(c)
                    c.code < 0x20 -> {} // caractères de contrôle interdits en XML
                    else -> sb.append(c)
                }
            }
            return sb.toString()
        }
    }
}
