package ne.quranwarsh.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Un passage à apprendre ou à réviser : versets [de..a] d'une sourate. */
data class PassageHifz(val sourate: Int, val de: Int, val a: Int) {
    val nb get() = a - de + 1
}

data class TableauHifz(
    val versetsAppris: Int = 0,
    val versetsSolides: Int = 0,
    val souratesCompletes: List<Int> = emptyList(),
    val parSourate: Map<Int, Int> = emptyMap(),      // sourate → nombre de versets appris
    val dus: List<PassageHifz> = emptyList(),
    val nbDus: Int = 0,
    val nouveauxAujourdhui: Int = 0,
    val revisesAujourdhui: Int = 0,
    val nouveauxSemaine: List<Int> = List(7) { 0 }, // du plus ancien à aujourd'hui
    val revisesSemaine: List<Int> = List(7) { 0 },
    val prochain: PassageHifz? = null,
    val programmeTermine: Boolean = false,
)

object Hifz {
    fun aujourdhui(): Long = LocalDate.now().toEpochDay()

    private fun jour(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

    fun ordre(programme: String, choix: String): List<Int> = when (programme) {
        "debut" -> (1..114).toList()
        "fin" -> (114 downTo 1).toList()
        "choix" -> choix.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it in 1..114 }.distinct()
        else -> listOf(1) + (114 downTo 2).toList()   // Al-Fâtiha, puis Juz ‘Amma à rebours (An-Nâs → An-Naba'), puis le reste
    }

    /** Suite du programme : les premiers versets non encore appris, dans l'ordre choisi. */
    fun prochain(coran: Coran, appris: Set<Int>, programme: List<Int>, nbParJour: Int): PassageHifz? {
        for (s in programme) {
            val versets = coran.sourate(s).nbVersets
            val debut = (1..versets).firstOrNull { s * 1000 + it !in appris } ?: continue
            var fin = debut
            while (fin < versets && fin - debut + 1 < nbParJour && s * 1000 + fin + 1 !in appris) fin++
            return PassageHifz(s, debut, fin)
        }
        return null
    }

    fun tableau(coran: Coran, appris: List<VersetAppris>, seances: List<SeanceHifz>, programme: List<Int>, nbParJour: Int): TableauHifz {
        val auj = aujourdhui()
        val cles = appris.map { it.sourate * 1000 + it.verset }.toSet()
        val parSourate = appris.groupingBy { it.sourate }.eachCount()
        val completes = parSourate.filter { (s, n) -> n >= coran.sourate(s).nbVersets }.keys.sorted()

        // Révisions dues : versets consécutifs d'une même sourate regroupés (15 versets au plus par passage).
        val dus = appris.filter { it.prochaine <= auj }.sortedWith(compareBy({ it.sourate }, { it.verset }))
        val passages = mutableListOf<PassageHifz>()
        for (v in dus) {
            val dernier = passages.lastOrNull()
            if (dernier != null && dernier.sourate == v.sourate && dernier.a == v.verset - 1 && dernier.nb < 15)
                passages[passages.size - 1] = dernier.copy(a = v.verset)
            else passages += PassageHifz(v.sourate, v.verset, v.verset)
        }

        val nouveaux = LongArray(7); val revises = LongArray(7)
        seances.forEach { sc ->
            val d = (auj - jour(sc.date)).toInt()
            if (d in 0..6) {
                val n = (sc.a - sc.de + 1).toLong()
                if (sc.type == "nouveau") nouveaux[6 - d] += n else revises[6 - d] += n
            }
        }
        val prochain = prochain(coran, cles, programme, nbParJour)
        return TableauHifz(
            versetsAppris = appris.size,
            versetsSolides = appris.count { it.boite >= Revision.BOITE_SOLIDE },
            souratesCompletes = completes,
            parSourate = parSourate,
            dus = passages,
            nbDus = dus.size,
            nouveauxAujourdhui = nouveaux[6].toInt(),
            revisesAujourdhui = revises[6].toInt(),
            nouveauxSemaine = nouveaux.map { it.toInt() },
            revisesSemaine = revises.map { it.toInt() },
            prochain = prochain,
            programmeTermine = prochain == null && programme.isNotEmpty(),
        )
    }
}
