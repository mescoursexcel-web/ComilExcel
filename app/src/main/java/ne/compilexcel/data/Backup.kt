package ne.compilexcel.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ne.compilexcel.engine.ReadException
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Sauvegarde complète dans un seul fichier .zip : base de données (modèles, correspondances,
 * compilations, versions, historique, établissements), fichiers importés, résultats, réglages.
 * Il se restaure sur ce téléphone ou sur un autre.
 */
object Backup {
    private const val MARKER = "compilexcel-sauvegarde.json"

    suspend fun create(context: Context, repo: Repository, target: Uri) = withContext(Dispatchers.IO) {
        // Écrit le journal SQLite dans le fichier principal avant de le copier
        runCatching { repo.db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() } }
        val dbFile = context.getDatabasePath(AppDatabase.DB_NAME)
        val prefs = context.getSharedPreferences("reglages", Context.MODE_PRIVATE).all
        val out = context.contentResolver.openOutputStream(target, "wt") ?: throw ReadException("Impossible d'écrire la sauvegarde")
        ZipOutputStream(out).use { zip ->
            fun put(name: String, f: File) { zip.putNextEntry(ZipEntry(name)); f.inputStream().use { it.copyTo(zip) }; zip.closeEntry() }
            val meta = JSONObject().put("version", 1).put("date", System.currentTimeMillis())
            val p = JSONObject(); prefs.forEach { (k, v) -> p.put(k, v) }; meta.put("reglages", p)
            zip.putNextEntry(ZipEntry(MARKER)); zip.write(meta.toString().toByteArray()); zip.closeEntry()
            put("base/${AppDatabase.DB_NAME}", dbFile)
            repo.importDir.listFiles()?.filter { it.isFile && !it.name.startsWith("tmp_") }?.forEach { put("imports/${it.name}", it) }
            repo.compilationDir.listFiles()?.filter { it.isFile }?.forEach { put("compilations/${it.name}", it) }
        }
        repo.log("Sauvegarde", "Sauvegarde complète créée")
    }

    /** Remplace toutes les données par celles de la sauvegarde. L'application doit ensuite redémarrer. */
    suspend fun restore(context: Context, repo: Repository, source: Uri) = withContext(Dispatchers.IO) {
        val staging = File(context.cacheDir, "restauration").apply { deleteRecursively(); mkdirs() }
        var meta: JSONObject? = null
        context.contentResolver.openInputStream(source)?.use { input ->
            ZipInputStream(input).use { zip ->
                while (true) {
                    val e = zip.nextEntry ?: break
                    val name = e.name
                    // Seuls les emplacements attendus sont acceptés (pas de « ../ »)
                    val ok = name == MARKER || Regex("^(base|imports|compilations)/[^/\\\\]+$").matches(name)
                    if (ok && !e.isDirectory && !name.contains("..")) {
                        if (name == MARKER) meta = JSONObject(zip.readBytes().toString(Charsets.UTF_8))
                        else File(staging, name).apply { parentFile?.mkdirs() }.outputStream().use { zip.copyTo(it) }
                    }
                }
            }
        } ?: throw ReadException("Impossible de lire le fichier")
        val dbIn = File(staging, "base/${AppDatabase.DB_NAME}")
        if (meta == null || !dbIn.exists()) throw ReadException("Ce fichier n'est pas une sauvegarde CompilExcel")

        repo.db.close()
        val dbFile = context.getDatabasePath(AppDatabase.DB_NAME)
        File(dbFile.path + "-wal").delete(); File(dbFile.path + "-shm").delete()
        dbIn.copyTo(dbFile, overwrite = true)
        for (dir in listOf("imports", "compilations")) {
            val target = File(context.filesDir, dir).apply { deleteRecursively(); mkdirs() }
            File(staging, dir).listFiles()?.forEach { it.copyTo(File(target, it.name), overwrite = true) }
        }
        meta!!.optJSONObject("reglages")?.let { p ->
            val ed = context.getSharedPreferences("reglages", Context.MODE_PRIVATE).edit().clear()
            p.keys().forEach { k ->
                when (val v = p.get(k)) {
                    is Boolean -> ed.putBoolean(k, v)
                    is Int -> ed.putInt(k, v)
                    is Long -> ed.putLong(k, v)
                    else -> ed.putString(k, v.toString())
                }
            }
            ed.commit()
        }
        staging.deleteRecursively()
    }
}
