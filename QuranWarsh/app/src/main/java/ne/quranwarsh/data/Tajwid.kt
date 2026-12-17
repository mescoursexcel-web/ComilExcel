package ne.quranwarsh.data

import android.content.Context
import org.json.JSONObject

data class SectionLecon(val titre: String, val texte: String)
data class ExempleTajwid(val sourate: Int, val verset: Int, val mot: String, val note: String)
data class QuestionTajwid(val question: String, val choix: List<String>, val bonne: Int, val explication: String, val ref: Pair<Int, Int>?)
data class Lecon(
    val id: String,
    val niveau: String,
    val titre: String,
    val titreAr: String,
    val resume: String,
    val sections: List<SectionLecon>,
    val exemples: List<ExempleTajwid>,
    val questions: List<QuestionTajwid>,
)
data class NiveauTajwid(val id: String, val titre: String)
data class EcoleTajwid(val avertissement: String, val statut: String, val niveaux: List<NiveauTajwid>, val lecons: List<Lecon>) {
    fun lecon(id: String) = lecons.firstOrNull { it.id == id }
}

/** Leçons de tajwid Warsh (assets/tajwid_warsh.json, contrôlé à chaque compilation par outils/verifier_tajwid.py). */
object Tajwid {
    const val SEUIL_REUSSITE = 70

    fun charger(ctx: Context): EcoleTajwid {
        val o = JSONObject(ctx.assets.open("tajwid_warsh.json").bufferedReader(Charsets.UTF_8).use { it.readText() })
        fun ref(s: String): Pair<Int, Int> = s.split(":").let { it[0].toInt() to it[1].toInt() }
        val niveaux = o.getJSONArray("niveaux").let { a -> (0 until a.length()).map { a.getJSONObject(it) }.map { NiveauTajwid(it.getString("id"), it.getString("titre")) } }
        val lecons = o.getJSONArray("lecons").let { a ->
            (0 until a.length()).map { a.getJSONObject(it) }.map { l ->
                Lecon(
                    id = l.getString("id"), niveau = l.getString("niveau"), titre = l.getString("titre"),
                    titreAr = l.optString("titreAr"), resume = l.optString("resume"),
                    sections = l.getJSONArray("sections").let { s -> (0 until s.length()).map { s.getJSONObject(it) }.map { SectionLecon(it.getString("titre"), it.getString("texte")) } },
                    exemples = l.getJSONArray("exemples").let { s ->
                        (0 until s.length()).map { s.getJSONObject(it) }.map { e ->
                            val (so, v) = ref(e.getString("ref")); ExempleTajwid(so, v, e.getString("mot"), e.optString("note"))
                        }
                    },
                    questions = l.getJSONArray("questions").let { s ->
                        (0 until s.length()).map { s.getJSONObject(it) }.map { q ->
                            QuestionTajwid(
                                q.getString("q"),
                                q.getJSONArray("choix").let { c -> (0 until c.length()).map { c.getString(it) } },
                                q.getInt("bonne"), q.optString("explication"),
                                if (q.has("ref")) ref(q.getString("ref")) else null,
                            )
                        }
                    },
                )
            }
        }
        return EcoleTajwid(o.optString("avertissement"), o.optString("statut"), niveaux, lecons)
    }

    /**
     * Position (premier mot, nombre de mots) de l'expression recherchée dans le texte du verset,
     * comparée sans voyelles ni signes (mêmes règles que le contrôle à la compilation). null si absente.
     */
    fun reperer(texte: String, mot: String): Pair<Int, Int>? {
        val cle = Normalisation.arabe(mot)
        val mots = texte.split(' ')
        val n = cle.split(' ').size
        for (i in 0..mots.size - n) {
            if (Normalisation.arabe(mots.subList(i, i + n).joinToString(" ")) == cle) return i to n
        }
        return null
    }
}
