package ne.quranwarsh.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class Favori(val sourate: Int, val verset: Int, val collection: String, val date: Long)
data class Note(val sourate: Int, val verset: Int, val texte: String, val date: Long)
data class Signet(val id: Long, val nom: String, val sourate: Int, val verset: Int, val page: Int, val date: Long)
data class VersetAppris(val sourate: Int, val verset: Int, val boite: Int, val prochaine: Long, val derniere: Long, val debut: Long, val nb: Int)
data class SeanceHifz(val id: Long, val date: Long, val sourate: Int, val de: Int, val a: Int, val type: String, val note: Int)

/**
 * Révision espacée (méthode des boîtes de Leitner).
 * Note : 2 = bien récité, 1 = hésitant, 0 = à revoir.
 * Boîte 0 → révision le lendemain ; plus la boîte est haute, plus la révision suivante est lointaine.
 */
object Revision {
    val JOURS = intArrayOf(1, 1, 3, 7, 14, 30, 60)
    const val BOITE_SOLIDE = 4
    fun nouvelleBoite(ancienne: Int?, note: Int): Int = when (note) {
        2 -> ((ancienne ?: 0) + 1).coerceAtMost(JOURS.size - 1)
        1 -> (ancienne ?: 0).coerceAtLeast(0).let { if (ancienne == null) 0 else (it - 1).coerceAtLeast(0) }
        else -> 0
    }
    fun intervalle(boite: Int, note: Int): Long = if (note < 2) 1L else JOURS[boite].toLong()
}

data class Passage(val id: Long, val sourate: Int, val verset: Int, val page: Int, val mode: String, val date: Long)

/** Données personnelles (favoris, notes, signets, historique, pages lues), stockées sur le téléphone. */
class Carnet(context: Context) : SQLiteOpenHelper(context, "carnet.db", null, 3) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE favoris(sourate INTEGER NOT NULL, verset INTEGER NOT NULL, collection TEXT NOT NULL, date INTEGER NOT NULL, PRIMARY KEY(sourate, verset, collection))")
        db.execSQL("CREATE TABLE notes(sourate INTEGER NOT NULL, verset INTEGER NOT NULL, texte TEXT NOT NULL, date INTEGER NOT NULL, PRIMARY KEY(sourate, verset))")
        db.execSQL("CREATE TABLE signets(id INTEGER PRIMARY KEY AUTOINCREMENT, nom TEXT NOT NULL, sourate INTEGER NOT NULL, verset INTEGER NOT NULL, page INTEGER NOT NULL, date INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE historique(id INTEGER PRIMARY KEY AUTOINCREMENT, sourate INTEGER NOT NULL, verset INTEGER NOT NULL, page INTEGER NOT NULL, mode TEXT NOT NULL, date INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE pages_lues(page INTEGER PRIMARY KEY, date INTEGER NOT NULL)")
        creerTablesHifz(db)
        creerTableTajwid(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) creerTablesHifz(db)
        if (oldVersion < 3) creerTableTajwid(db)
    }

    private fun creerTableTajwid(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS tajwid(lecon TEXT PRIMARY KEY, meilleur INTEGER NOT NULL, essais INTEGER NOT NULL, date INTEGER NOT NULL)")
    }

    // ---------- Tajwid ----------
    /** Meilleur score (en %) de chaque leçon. */
    fun scoresTajwid(): Map<String, Int> = readableDatabase.rawQuery("SELECT lecon, meilleur FROM tajwid", null)
        .use { c -> buildMap { while (c.moveToNext()) put(c.getString(0), c.getInt(1)) } }

    fun enregistrerScore(lecon: String, score: Int) {
        val db = writableDatabase
        val ancien = db.rawQuery("SELECT meilleur, essais FROM tajwid WHERE lecon=?", arrayOf(lecon))
            .use { c -> if (c.moveToFirst()) c.getInt(0) to c.getInt(1) else null }
        db.insertWithOnConflict("tajwid", null, ContentValues().apply {
            put("lecon", lecon); put("meilleur", maxOf(score, ancien?.first ?: 0)); put("essais", (ancien?.second ?: 0) + 1)
            put("date", System.currentTimeMillis())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun creerTablesHifz(db: SQLiteDatabase) {
        // Un verset appris : sa « boîte » de révision (0 à 6) et la date (jour) de la prochaine révision.
        db.execSQL("CREATE TABLE IF NOT EXISTS hifz(sourate INTEGER NOT NULL, verset INTEGER NOT NULL, boite INTEGER NOT NULL, prochaine INTEGER NOT NULL, derniere INTEGER NOT NULL, debut INTEGER NOT NULL, nb INTEGER NOT NULL, PRIMARY KEY(sourate, verset))")
        db.execSQL("CREATE TABLE IF NOT EXISTS hifz_sessions(id INTEGER PRIMARY KEY AUTOINCREMENT, date INTEGER NOT NULL, sourate INTEGER NOT NULL, de INTEGER NOT NULL, a INTEGER NOT NULL, type TEXT NOT NULL, note INTEGER NOT NULL)")
    }

    // ---------- Mémorisation (hifz) ----------
    fun hifz(): List<VersetAppris> = readableDatabase.rawQuery(
        "SELECT sourate, verset, boite, prochaine, derniere, debut, nb FROM hifz", null
    ).use { c -> buildList { while (c.moveToNext()) add(VersetAppris(c.getInt(0), c.getInt(1), c.getInt(2), c.getLong(3), c.getLong(4), c.getLong(5), c.getInt(6))) } }

    fun sessionsHifz(limite: Int = 300): List<SeanceHifz> = readableDatabase.rawQuery(
        "SELECT id, date, sourate, de, a, type, note FROM hifz_sessions ORDER BY date DESC LIMIT $limite", null
    ).use { c -> buildList { while (c.moveToNext()) add(SeanceHifz(c.getLong(0), c.getLong(1), c.getInt(2), c.getInt(3), c.getInt(4), c.getString(5), c.getInt(6))) } }

    /** Enregistre une séance (apprentissage ou révision) et met à jour la planification de chaque verset. */
    fun enregistrerSeance(sourate: Int, de: Int, a: Int, type: String, note: Int, aujourdhui: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (v in de..a) {
                val ancien = db.rawQuery("SELECT boite, debut, nb FROM hifz WHERE sourate=? AND verset=?", arrayOf("$sourate", "$v"))
                    .use { c -> if (c.moveToFirst()) Triple(c.getInt(0), c.getLong(1), c.getInt(2)) else null }
                val boite = Revision.nouvelleBoite(ancien?.first, note)
                db.insertWithOnConflict("hifz", null, ContentValues().apply {
                    put("sourate", sourate); put("verset", v); put("boite", boite)
                    put("prochaine", aujourdhui + Revision.intervalle(boite, note)); put("derniere", aujourdhui)
                    put("debut", ancien?.second ?: aujourdhui); put("nb", (ancien?.third ?: 0) + 1)
                }, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.insert("hifz_sessions", null, ContentValues().apply {
                put("date", System.currentTimeMillis()); put("sourate", sourate); put("de", de); put("a", a)
                put("type", type); put("note", note)
            })
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    /** Retire des versets du suivi (pour recommencer leur apprentissage). */
    fun oublier(sourate: Int, de: Int, a: Int) {
        writableDatabase.delete("hifz", "sourate=? AND verset BETWEEN ? AND ?", arrayOf("$sourate", "$de", "$a"))
    }

    // ---------- Favoris ----------
    fun favoris(): List<Favori> = readableDatabase.rawQuery(
        "SELECT sourate, verset, collection, date FROM favoris ORDER BY date DESC", null
    ).use { c -> buildList { while (c.moveToNext()) add(Favori(c.getInt(0), c.getInt(1), c.getString(2), c.getLong(3))) } }

    fun ajouterFavori(sourate: Int, verset: Int, collection: String) {
        writableDatabase.insertWithOnConflict("favoris", null, ContentValues().apply {
            put("sourate", sourate); put("verset", verset); put("collection", collection.ifBlank { COLLECTION_DEFAUT })
            put("date", System.currentTimeMillis())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun retirerFavori(sourate: Int, verset: Int, collection: String? = null) {
        if (collection == null) writableDatabase.delete("favoris", "sourate=? AND verset=?", arrayOf("$sourate", "$verset"))
        else writableDatabase.delete("favoris", "sourate=? AND verset=? AND collection=?", arrayOf("$sourate", "$verset", collection))
    }

    // ---------- Notes ----------
    fun notes(): List<Note> = readableDatabase.rawQuery(
        "SELECT sourate, verset, texte, date FROM notes ORDER BY date DESC", null
    ).use { c -> buildList { while (c.moveToNext()) add(Note(c.getInt(0), c.getInt(1), c.getString(2), c.getLong(3))) } }

    fun enregistrerNote(sourate: Int, verset: Int, texte: String) {
        if (texte.isBlank()) {
            writableDatabase.delete("notes", "sourate=? AND verset=?", arrayOf("$sourate", "$verset")); return
        }
        writableDatabase.insertWithOnConflict("notes", null, ContentValues().apply {
            put("sourate", sourate); put("verset", verset); put("texte", texte.trim()); put("date", System.currentTimeMillis())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // ---------- Signets ----------
    fun signets(): List<Signet> = readableDatabase.rawQuery(
        "SELECT id, nom, sourate, verset, page, date FROM signets ORDER BY date DESC", null
    ).use { c -> buildList { while (c.moveToNext()) add(Signet(c.getLong(0), c.getString(1), c.getInt(2), c.getInt(3), c.getInt(4), c.getLong(5))) } }

    fun ajouterSignet(nom: String, sourate: Int, verset: Int, page: Int) {
        writableDatabase.insert("signets", null, ContentValues().apply {
            put("nom", nom); put("sourate", sourate); put("verset", verset); put("page", page); put("date", System.currentTimeMillis())
        })
    }

    fun supprimerSignet(id: Long) { writableDatabase.delete("signets", "id=?", arrayOf("$id")) }

    // ---------- Historique ----------
    fun historique(limite: Int = 200): List<Passage> = readableDatabase.rawQuery(
        "SELECT id, sourate, verset, page, mode, date FROM historique ORDER BY date DESC LIMIT $limite", null
    ).use { c -> buildList { while (c.moveToNext()) add(Passage(c.getLong(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getString(4), c.getLong(5))) } }

    /** Ajoute un passage ; une nouvelle visite de la même sourate (lecture) ou de la même page (Mushaf) remplace l'ancienne. */
    fun noterPassage(sourate: Int, verset: Int, page: Int, mode: String) {
        val db = writableDatabase
        if (mode == "mushaf") db.delete("historique", "mode='mushaf' AND page=?", arrayOf("$page"))
        else db.delete("historique", "mode='lecture' AND sourate=?", arrayOf("$sourate"))
        db.insert("historique", null, ContentValues().apply {
            put("sourate", sourate); put("verset", verset); put("page", page); put("mode", mode); put("date", System.currentTimeMillis())
        })
        db.execSQL("DELETE FROM historique WHERE id NOT IN (SELECT id FROM historique ORDER BY date DESC LIMIT 300)")
    }

    fun effacerHistorique() { writableDatabase.delete("historique", null, null) }

    // ---------- Pages lues ----------
    fun marquerPageLue(page: Int) {
        writableDatabase.insertWithOnConflict("pages_lues", null, ContentValues().apply {
            put("page", page); put("date", System.currentTimeMillis())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun nbPagesLues(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM pages_lues", null).use { it.moveToFirst(); it.getInt(0) }

    fun nbPagesLuesAujourdhui(): Int {
        val debut = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return readableDatabase.rawQuery("SELECT COUNT(*) FROM pages_lues WHERE date >= $debut", null)
            .use { it.moveToFirst(); it.getInt(0) }
    }

    /** Nombre de pages lues pour chacun des 7 derniers jours (du plus ancien à aujourd'hui). */
    fun pagesParJour(jours: Int = 7): List<Int> {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val debuts = (jours - 1 downTo 0).map { d -> (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -d) }.timeInMillis }
        return debuts.map { debut ->
            val fin = debut + 24L * 3600 * 1000
            readableDatabase.rawQuery("SELECT COUNT(*) FROM pages_lues WHERE date >= $debut AND date < $fin", null)
                .use { it.moveToFirst(); it.getInt(0) }
        }
    }

    // ---------- Sauvegarde ----------
    fun exporter(): JSONObject {
        val o = JSONObject()
        o.put("application", "AL-QURAN WARSH"); o.put("format", 1); o.put("date", System.currentTimeMillis())
        o.put("favoris", JSONArray().apply { favoris().forEach { put(JSONObject().put("sourate", it.sourate).put("verset", it.verset).put("collection", it.collection).put("date", it.date)) } })
        o.put("notes", JSONArray().apply { notes().forEach { put(JSONObject().put("sourate", it.sourate).put("verset", it.verset).put("texte", it.texte).put("date", it.date)) } })
        o.put("signets", JSONArray().apply { signets().forEach { put(JSONObject().put("nom", it.nom).put("sourate", it.sourate).put("verset", it.verset).put("page", it.page).put("date", it.date)) } })
        o.put("historique", JSONArray().apply { historique(300).forEach { put(JSONObject().put("sourate", it.sourate).put("verset", it.verset).put("page", it.page).put("mode", it.mode).put("date", it.date)) } })
        o.put("hifz", JSONArray().apply {
            hifz().forEach { put(JSONObject().put("sourate", it.sourate).put("verset", it.verset).put("boite", it.boite).put("prochaine", it.prochaine).put("derniere", it.derniere).put("debut", it.debut).put("nb", it.nb)) }
        })
        o.put("hifz_sessions", JSONArray().apply {
            sessionsHifz(5000).forEach { put(JSONObject().put("date", it.date).put("sourate", it.sourate).put("de", it.de).put("a", it.a).put("type", it.type).put("note", it.note)) }
        })
        o.put("tajwid", JSONArray().apply {
            readableDatabase.rawQuery("SELECT lecon, meilleur, essais, date FROM tajwid", null).use { c ->
                while (c.moveToNext()) put(JSONObject().put("lecon", c.getString(0)).put("meilleur", c.getInt(1)).put("essais", c.getInt(2)).put("date", c.getLong(3)))
            }
        })
        o.put("pages_lues", JSONArray().apply {
            readableDatabase.rawQuery("SELECT page, date FROM pages_lues", null).use { c ->
                while (c.moveToNext()) put(JSONObject().put("page", c.getInt(0)).put("date", c.getLong(1)))
            }
        })
        return o
    }

    /** Remplace les données personnelles par celles de la sauvegarde. Renvoie le nombre d'éléments restaurés. */
    fun importer(o: JSONObject): Int {
        require(o.optString("application") == "AL-QURAN WARSH") { "Ce fichier n'est pas une sauvegarde AL-QURAN WARSH." }
        val db = writableDatabase
        var n = 0
        db.beginTransaction()
        try {
            listOf("favoris", "notes", "signets", "historique", "pages_lues", "hifz", "hifz_sessions", "tajwid").forEach { db.delete(it, null, null) }
            fun tab(nom: String, f: (JSONObject) -> ContentValues) {
                val a = o.optJSONArray(nom) ?: return
                for (i in 0 until a.length()) { db.insertWithOnConflict(nom, null, f(a.getJSONObject(i)), SQLiteDatabase.CONFLICT_REPLACE); n++ }
            }
            tab("favoris") { ContentValues().apply { put("sourate", it.getInt("sourate")); put("verset", it.getInt("verset")); put("collection", it.optString("collection", COLLECTION_DEFAUT)); put("date", it.optLong("date")) } }
            tab("notes") { ContentValues().apply { put("sourate", it.getInt("sourate")); put("verset", it.getInt("verset")); put("texte", it.getString("texte")); put("date", it.optLong("date")) } }
            tab("signets") { ContentValues().apply { put("nom", it.optString("nom")); put("sourate", it.getInt("sourate")); put("verset", it.getInt("verset")); put("page", it.getInt("page")); put("date", it.optLong("date")) } }
            tab("historique") { ContentValues().apply { put("sourate", it.getInt("sourate")); put("verset", it.getInt("verset")); put("page", it.getInt("page")); put("mode", it.optString("mode", "lecture")); put("date", it.optLong("date")) } }
            tab("pages_lues") { ContentValues().apply { put("page", it.getInt("page")); put("date", it.optLong("date")) } }
            tab("hifz") { ContentValues().apply { put("sourate", it.getInt("sourate")); put("verset", it.getInt("verset")); put("boite", it.optInt("boite")); put("prochaine", it.optLong("prochaine")); put("derniere", it.optLong("derniere")); put("debut", it.optLong("debut")); put("nb", it.optInt("nb")) } }
            tab("tajwid") { ContentValues().apply { put("lecon", it.getString("lecon")); put("meilleur", it.optInt("meilleur")); put("essais", it.optInt("essais")); put("date", it.optLong("date")) } }
            tab("hifz_sessions") { ContentValues().apply { put("date", it.optLong("date")); put("sourate", it.getInt("sourate")); put("de", it.getInt("de")); put("a", it.getInt("a")); put("type", it.optString("type", "revision")); put("note", it.optInt("note")) } }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return n
    }

    companion object {
        const val COLLECTION_DEFAUT = "Favoris"
    }
}
