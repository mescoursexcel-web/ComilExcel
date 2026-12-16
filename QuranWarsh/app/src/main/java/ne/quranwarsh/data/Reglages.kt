package ne.quranwarsh.data

import android.content.Context
import org.json.JSONObject

data class Reglages(
    val theme: String = "systeme",          // systeme | clair | sombre
    val tailleLecture: Float = 28f,
    val tailleMushaf: Float = 21f,
    val modeDefaut: String = "lecture",     // lecture | mushaf
    val objectifPages: Int = 4,
    val ecranAllume: Boolean = true,
    // Audio
    val recitateur: Int = 120,
    val vitesse: Float = 1f,
    val lectureContinue: Boolean = true,
    val suivreAudio: Boolean = true,
    // Mémorisation
    val hifzVersetsParJour: Int = 5,
    val hifzRevisionsParJour: Int = 20,
    val hifzProgramme: String = "amma",      // amma (114 → 78), debut (1 → 114), fin (114 → 1), choix
    val hifzChoix: String = "",              // numéros de sourates séparés par des virgules (programme « choix »)
    val hifzRepetitions: Int = 3,
    // Rappel quotidien
    val rappelActif: Boolean = false,
    val rappelMinutes: Int = 20 * 60,
    // Dernière lecture
    val dernierMode: String = "",
    val derniereSourate: Int = 1,
    val dernierVerset: Int = 1,
    val dernierePage: Int = 1,
)

class StockReglages(context: Context) {
    private val sp = context.getSharedPreferences("reglages", Context.MODE_PRIVATE)

    fun lire() = Reglages(
        theme = sp.getString("theme", "systeme") ?: "systeme",
        tailleLecture = sp.getFloat("tailleLecture", 28f),
        tailleMushaf = sp.getFloat("tailleMushaf", 21f),
        modeDefaut = sp.getString("modeDefaut", "lecture") ?: "lecture",
        objectifPages = sp.getInt("objectifPages", 4),
        ecranAllume = sp.getBoolean("ecranAllume", true),
        recitateur = sp.getInt("recitateur", 120),
        vitesse = sp.getFloat("vitesse", 1f),
        lectureContinue = sp.getBoolean("lectureContinue", true),
        suivreAudio = sp.getBoolean("suivreAudio", true),
        hifzVersetsParJour = sp.getInt("hifzVersetsParJour", 5),
        hifzRevisionsParJour = sp.getInt("hifzRevisionsParJour", 20),
        hifzProgramme = sp.getString("hifzProgramme", "amma") ?: "amma",
        hifzChoix = sp.getString("hifzChoix", "") ?: "",
        hifzRepetitions = sp.getInt("hifzRepetitions", 3),
        rappelActif = sp.getBoolean("rappelActif", false),
        rappelMinutes = sp.getInt("rappelMinutes", 20 * 60),
        dernierMode = sp.getString("dernierMode", "") ?: "",
        derniereSourate = sp.getInt("derniereSourate", 1),
        dernierVerset = sp.getInt("dernierVerset", 1),
        dernierePage = sp.getInt("dernierePage", 1),
    )

    fun ecrire(r: Reglages) {
        sp.edit()
            .putString("theme", r.theme)
            .putFloat("tailleLecture", r.tailleLecture)
            .putFloat("tailleMushaf", r.tailleMushaf)
            .putString("modeDefaut", r.modeDefaut)
            .putInt("objectifPages", r.objectifPages)
            .putBoolean("ecranAllume", r.ecranAllume)
            .putInt("recitateur", r.recitateur)
            .putFloat("vitesse", r.vitesse)
            .putBoolean("lectureContinue", r.lectureContinue)
            .putBoolean("suivreAudio", r.suivreAudio)
            .putInt("hifzVersetsParJour", r.hifzVersetsParJour)
            .putInt("hifzRevisionsParJour", r.hifzRevisionsParJour)
            .putString("hifzProgramme", r.hifzProgramme)
            .putString("hifzChoix", r.hifzChoix)
            .putInt("hifzRepetitions", r.hifzRepetitions)
            .putBoolean("rappelActif", r.rappelActif)
            .putInt("rappelMinutes", r.rappelMinutes)
            .putString("dernierMode", r.dernierMode)
            .putInt("derniereSourate", r.derniereSourate)
            .putInt("dernierVerset", r.dernierVerset)
            .putInt("dernierePage", r.dernierePage)
            .apply()
    }

    fun versJson(r: Reglages): JSONObject = JSONObject()
        .put("theme", r.theme).put("tailleLecture", r.tailleLecture.toDouble()).put("tailleMushaf", r.tailleMushaf.toDouble())
        .put("modeDefaut", r.modeDefaut).put("objectifPages", r.objectifPages).put("ecranAllume", r.ecranAllume)
        .put("recitateur", r.recitateur).put("vitesse", r.vitesse.toDouble())
        .put("lectureContinue", r.lectureContinue).put("suivreAudio", r.suivreAudio)
        .put("hifzVersetsParJour", r.hifzVersetsParJour).put("hifzRevisionsParJour", r.hifzRevisionsParJour)
        .put("hifzProgramme", r.hifzProgramme).put("hifzChoix", r.hifzChoix).put("hifzRepetitions", r.hifzRepetitions)
        .put("rappelActif", r.rappelActif).put("rappelMinutes", r.rappelMinutes)
        .put("dernierMode", r.dernierMode).put("derniereSourate", r.derniereSourate)
        .put("dernierVerset", r.dernierVerset).put("dernierePage", r.dernierePage)

    fun depuisJson(o: JSONObject, actuel: Reglages) = actuel.copy(
        theme = o.optString("theme", actuel.theme),
        tailleLecture = o.optDouble("tailleLecture", actuel.tailleLecture.toDouble()).toFloat(),
        tailleMushaf = o.optDouble("tailleMushaf", actuel.tailleMushaf.toDouble()).toFloat(),
        modeDefaut = o.optString("modeDefaut", actuel.modeDefaut),
        objectifPages = o.optInt("objectifPages", actuel.objectifPages),
        ecranAllume = o.optBoolean("ecranAllume", actuel.ecranAllume),
        recitateur = o.optInt("recitateur", actuel.recitateur),
        vitesse = o.optDouble("vitesse", actuel.vitesse.toDouble()).toFloat(),
        lectureContinue = o.optBoolean("lectureContinue", actuel.lectureContinue),
        suivreAudio = o.optBoolean("suivreAudio", actuel.suivreAudio),
        hifzVersetsParJour = o.optInt("hifzVersetsParJour", actuel.hifzVersetsParJour),
        hifzRevisionsParJour = o.optInt("hifzRevisionsParJour", actuel.hifzRevisionsParJour),
        hifzProgramme = o.optString("hifzProgramme", actuel.hifzProgramme),
        hifzChoix = o.optString("hifzChoix", actuel.hifzChoix),
        hifzRepetitions = o.optInt("hifzRepetitions", actuel.hifzRepetitions),
        rappelActif = o.optBoolean("rappelActif", actuel.rappelActif),
        rappelMinutes = o.optInt("rappelMinutes", actuel.rappelMinutes),
        dernierMode = o.optString("dernierMode", actuel.dernierMode),
        derniereSourate = o.optInt("derniereSourate", actuel.derniereSourate).coerceIn(1, 114),
        dernierVerset = o.optInt("dernierVerset", actuel.dernierVerset).coerceAtLeast(1),
        dernierePage = o.optInt("dernierePage", actuel.dernierePage).coerceIn(1, 604),
    )
}
