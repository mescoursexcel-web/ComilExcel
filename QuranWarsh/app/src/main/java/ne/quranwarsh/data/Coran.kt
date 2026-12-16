package ne.quranwarsh.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import java.io.File
import java.security.MessageDigest

data class Sourate(
    val numero: Int,
    val nomAr: String,
    val nomLat: String,
    val nbVersets: Int,
    val pageDebut: Int,
    val juzDebut: Int,
)

data class Verset(
    val id: Int,
    val sourate: Int,
    val numero: Int,
    val juz: Int,
    val page: Int,
    val pageFin: Int,
    val repere: Boolean,
    /** Texte officiel KFGQPC, affiché tel quel (se termine par le numéro du verset). */
    val texte: String,
    val recherche: String,
    val rechercheSansAlif: String,
) {
    val reference get() = "$sourate:$numero"
}

/** Le texte intégral, chargé une fois depuis la base embarquée et vérifié par empreinte SHA-256. */
class Coran(
    val sourates: List<Sourate>,
    val versets: List<Verset>,
    val basmala: String,
    val source: String,
    val empreinteCalculee: String,
) {
    val integre: Boolean = empreinteCalculee == IntegriteCoran.EMPREINTE_SHA256 &&
        versets.size == IntegriteCoran.NB_VERSETS && sourates.size == IntegriteCoran.NB_SOURATES

    private val parSourate: List<List<Verset>> = (1..114).map { s -> versets.filter { it.sourate == s } }
    private val parPage: List<List<Verset>> = run {
        val tab = List(IntegriteCoran.NB_PAGES + 1) { mutableListOf<Verset>() }
        versets.forEach { tab[it.page].add(it) }
        tab
    }

    /** Premier verset de chaque juz (1 à 30). */
    val debutsJuz: List<Verset> = (1..30).map { j -> versets.first { it.juz == j } }

    /** Versets portant le signe ۞ (divisions du Mushaf). */
    val reperes: List<Verset> = versets.filter { it.repere }

    fun sourate(n: Int): Sourate = sourates[(n - 1).coerceIn(0, 113)]
    fun versetsDe(sourate: Int): List<Verset> = parSourate[(sourate - 1).coerceIn(0, 113)]
    fun verset(sourate: Int, numero: Int): Verset? = versetsDe(sourate).getOrNull(numero - 1)
    fun versetsPage(page: Int): List<Verset> = parPage[page.coerceIn(1, IntegriteCoran.NB_PAGES)]
    fun parId(id: Int): Verset? = versets.getOrNull(id - 1)

    companion object {
        private const val ASSET = "quran_warsh.db"

        fun charger(context: Context): Coran {
            val fichier = File(context.noBackupFilesDir, "quran_warsh_v${IntegriteCoran.VERSION_BASE}.db")
            if (!fichier.exists() || fichier.length() == 0L) copier(context, fichier)
            return try {
                lire(fichier).also { if (!it.integre) throw IllegalStateException("empreinte") }
            } catch (e: Exception) {
                // Copie abîmée : on repart de la base embarquée dans l'application.
                copier(context, fichier)
                lire(fichier)
            }
        }

        private fun copier(context: Context, dest: File) {
            dest.parentFile?.mkdirs()
            val tmp = File(dest.path + ".tmp")
            context.assets.open(ASSET).use { input -> tmp.outputStream().use { input.copyTo(it) } }
            if (dest.exists()) dest.delete()
            tmp.renameTo(dest)
        }

        private fun lire(fichier: File): Coran {
            val db = SQLiteDatabase.openDatabase(fichier.path, null, SQLiteDatabase.OPEN_READONLY)
            try {
                val meta = HashMap<String, String>()
                db.rawQuery("SELECT cle, valeur FROM meta", null).use { c ->
                    while (c.moveToNext()) meta[c.getString(0)] = c.getString(1)
                }
                val sourates = ArrayList<Sourate>(114)
                db.rawQuery(
                    "SELECT numero, nom_ar, nom_lat, nb_versets, page_debut, juz_debut FROM sourates ORDER BY numero",
                    null
                ).use { c ->
                    while (c.moveToNext()) sourates += Sourate(
                        c.getInt(0), c.getString(1), c.getString(2), c.getInt(3), c.getInt(4), c.getInt(5)
                    )
                }
                val versets = ArrayList<Verset>(6214)
                val sha = MessageDigest.getInstance("SHA-256")
                db.rawQuery(
                    "SELECT id, sourate, verset, juz, page, page_fin, repere, texte, texte_recherche FROM versets ORDER BY id",
                    null
                ).use { c ->
                    var premier = true
                    while (c.moveToNext()) {
                        val texte = c.getString(7)
                        if (!premier) sha.update('\n'.code.toByte())
                        sha.update(texte.toByteArray(Charsets.UTF_8))
                        premier = false
                        val rech = c.getString(8)
                        versets += Verset(
                            c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getInt(4), c.getInt(5),
                            c.getInt(6) == 1, texte, rech, Normalisation.sansAlif(rech)
                        )
                    }
                }
                val empreinte = sha.digest().joinToString("") { "%02x".format(it) }
                return Coran(sourates, versets, meta["basmala"] ?: "", meta["source"] ?: "", empreinte)
            } finally {
                db.close()
            }
        }
    }
}

/** Mêmes règles que outils/construire_base.py (colonne texte_recherche). */
object Normalisation {
    private val signes = Regex("[\\u0610-\\u061A\\u064B-\\u065F\\u0670\\u06D6-\\u06ED\\u0660-\\u0669\\u06F0-\\u06F9\\u00A0\\u200F\\u200E\\u0640]")
    private val remplacements = listOf(
        "أ" to "ا", "إ" to "ا", "آ" to "ا", "ٱ" to "ا", "ى" to "ي", "ے" to "ي",
        "ی" to "ي", "ئ" to "ي", "ؤ" to "و", "ة" to "ه", "ک" to "ك",
    )
    private val espaces = Regex("\\s+")

    fun arabe(t: String): String {
        var s = signes.replace(t, "")
        for ((a, b) in remplacements) s = s.replace(a, b)
        s = s.replace("ء", "")
        return espaces.replace(s, " ").trim()
    }

    /** Variante sans alif : « العالمين » retrouve « العلمين » (alif suscrit du rasm). */
    fun sansAlif(t: String): String = t.replace("ا", "")

    fun latin(t: String): String =
        java.text.Normalizer.normalize(t, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "")
            .replace("‘", "").replace("’", "").replace("'", "").replace("-", " ")
            .lowercase().trim()

    fun contientArabe(t: String) = t.any { it in '؀'..'ۿ' }
}

/** Début lisible d'un verset (sans le signe ۞ ni le numéro), pour les listes. */
fun Verset.debut(mots: Int = 6): String {
    val propre = texte.replace("۞", "").replace(' ', ' ').trim()
    val liste = propre.split(' ').filter { it.isNotBlank() }
    val sansNumero = if (liste.lastOrNull()?.all { it in '٠'..'٩' } == true) liste.dropLast(1) else liste
    return sansNumero.take(mots).joinToString(" ") + if (sansNumero.size > mots) " …" else ""
}
