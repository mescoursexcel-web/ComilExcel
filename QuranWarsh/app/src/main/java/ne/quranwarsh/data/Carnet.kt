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
data class Passage(val id: Long, val sourate: Int, val verset: Int, val page: Int, val mode: String, val date: Long)

/** Données personnelles (favoris, notes, signets, historique, pages lues), stockées sur le téléphone. */
class Carnet(context: Context) : SQLiteOpenHelper(context, "carnet.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE favoris(sourate INTEGER NOT NULL, verset INTEGER NOT NULL, collection TEXT NOT NULL, date INTEGER NOT NULL, PRIMARY KEY(sourate, verset, collection))")
        db.execSQL("CREATE TABLE notes(sourate INTEGER NOT NULL, verset INTEGER NOT NULL, texte TEXT NOT NULL, date INTEGER NOT NULL, PRIMARY KEY(sourate, verset))")
        db.execSQL("CREATE TABLE signets(id INTEGER PRIMARY KEY AUTOINCREMENT, nom TEXT NOT NULL, sourate INTEGER NOT NULL, verset INTEGER NOT NULL, page INTEGER NOT NULL, date INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE historique(id INTEGER PRIMARY KEY AUTOINCREMENT, sourate INTEGER NOT NULL, verset INTEGER NOT NULL, page INTEGER NOT NULL, mode TEXT NOT NULL, date INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE pages_lues(page INTEGER PRIMARY KEY, date INTEGER NOT NULL)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {}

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
            listOf("favoris", "notes", "signets", "historique", "pages_lues").forEach { db.delete(it, null, null) }
            fun tab(nom: String, f: (JSONObject) -> ContentValues) {
                val a = o.optJSONArray(nom) ?: return
                for (i in 0 until a.length()) { db.insertWithOnConflict(nom, null, f(a.getJSONObject(i)), SQLiteDatabase.CONFLICT_REPLACE); n++ }
            }
            tab("favoris") { ContentValues().apply { put("sourate", it.getInt("sourate")); put("verset", it.getInt("verset")); put("collection", it.optString("collection", COLLECTION_DEFAUT)); put("date", it.optLong("date")) } }
            tab("notes") { ContentValues().apply { put("sourate", it.getInt("sourate")); put("verset", it.getInt("verset")); put("texte", it.getString("texte")); put("date", it.optLong("date")) } }
            tab("signets") { ContentValues().apply { put("nom", it.optString("nom")); put("sourate", it.getInt("sourate")); put("verset", it.getInt("verset")); put("page", it.getInt("page")); put("date", it.optLong("date")) } }
            tab("historique") { ContentValues().apply { put("sourate", it.getInt("sourate")); put("verset", it.getInt("verset")); put("page", it.getInt("page")); put("mode", it.optString("mode", "lecture")); put("date", it.optLong("date")) } }
            tab("pages_lues") { ContentValues().apply { put("page", it.getInt("page")); put("date", it.optLong("date")) } }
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
