package ne.cleanmasterpro.data

import android.content.Context
import ne.cleanmasterpro.core.Categorie

enum class Theme(val titre: String) { SYSTEME("Automatique"), CLAIR("Clair"), SOMBRE("Sombre") }

data class Preferences(
    val theme: Theme = Theme.SYSTEME,
    val seuilMo: Int = 100,
    val categories: Set<Categorie> = Categorie.entries.toSet(),
    val rappel: Boolean = false
)

class Reglages(contexte: Context) {
    private val p = contexte.getSharedPreferences("reglages", Context.MODE_PRIVATE)

    fun lire(): Preferences {
        val defaut = Preferences()
        return Preferences(
            Theme.entries.firstOrNull { it.name == p.getString("theme", null) } ?: defaut.theme,
            p.getInt("seuil", defaut.seuilMo),
            p.getStringSet("categories", null)
                ?.mapNotNull { n -> Categorie.entries.firstOrNull { it.name == n } }?.toSet()
                ?: defaut.categories,
            p.getBoolean("rappel", false)
        )
    }

    fun ecrire(v: Preferences) {
        p.edit()
            .putString("theme", v.theme.name)
            .putInt("seuil", v.seuilMo)
            .putStringSet("categories", v.categories.map { it.name }.toSet())
            .putBoolean("rappel", v.rappel)
            .apply()
    }
}
