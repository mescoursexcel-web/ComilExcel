package ne.quranwarsh.audio

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Début et fin (en millisecondes dans le fichier de la sourate) de chaque verset. */
class Minutage(val debuts: LongArray, val fins: LongArray) {
    val nb get() = debuts.size
    fun debut(verset: Int) = debuts[verset - 1]
    fun fin(verset: Int) = fins[verset - 1]

    /** Verset en cours à la position donnée (0 avant le premier verset : isti‘adha, basmala). */
    fun versetA(pos: Long): Int {
        if (nb == 0 || pos < debuts[0]) return 0
        var lo = 0; var hi = nb - 1
        while (lo < hi) {
            val mid = (lo + hi + 1) / 2
            if (debuts[mid] <= pos) lo = mid else hi = mid - 1
        }
        return lo + 1
    }
}

sealed class EtatMinutage {
    data object Absent : EtatMinutage()
    data class Valide(val m: Minutage) : EtatMinutage()
    data class Refuse(val raison: String) : EtatMinutage()
}

/** Fichiers audio et minutages, rangés dans le stockage privé de l'application. */
object StockageAudio {
    private fun racine(ctx: Context) = File(ctx.filesDir, "audio")
    fun dossier(ctx: Context, r: Recitateur) = File(racine(ctx), "${r.id}").apply { mkdirs() }
    fun fichier(ctx: Context, r: Recitateur, s: Int) = File(dossier(ctx, r), "%03d.mp3".format(s))
    private fun fichierMinutage(ctx: Context, r: Recitateur, s: Int) = File(dossier(ctx, r), "%03d.json".format(s))

    fun estTelecharge(ctx: Context, r: Recitateur, s: Int) = fichier(ctx, r, s).let { it.exists() && it.length() > 0 }

    fun taille(ctx: Context, r: Recitateur? = null): Long =
        (if (r == null) racine(ctx) else dossier(ctx, r)).walkTopDown().filter { it.isFile }.sumOf { it.length() }

    fun supprimer(ctx: Context, r: Recitateur, s: Int? = null) {
        if (s == null) dossier(ctx, r).listFiles()?.filter { it.name.endsWith(".mp3") }?.forEach { it.delete() }
        else fichier(ctx, r, s).delete()
    }

    /**
     * Minutage d'une sourate : lu dans le cache, sinon téléchargé puis gardé.
     * Il n'est accepté que s'il couvre exactement les versets de la sourate selon le compte Warsh,
     * numérotés 1, 2, 3… sans trou ni doublon, avec des temps croissants.
     */
    suspend fun minutage(ctx: Context, r: Recitateur, s: Int, nbVersetsWarsh: Int): EtatMinutage = withContext(Dispatchers.IO) {
        val cache = fichierMinutage(ctx, r, s)
        val texte = if (cache.exists()) cache.readText() else try {
            telechargerTexte(r.urlMinutage(s)).also { cache.writeText(it) }
        } catch (e: Exception) {
            return@withContext EtatMinutage.Absent
        }
        val res = valider(texte, nbVersetsWarsh)
        // Un minutage refusé n'est pas gardé : il sera redemandé (et revérifié) la prochaine fois.
        if (res !is EtatMinutage.Valide) cache.delete()
        res
    }

    fun valider(texte: String, nbVersetsWarsh: Int): EtatMinutage {
        val a = try { JSONArray(texte) } catch (e: Exception) { return EtatMinutage.Refuse("minutage illisible") }
        if (a.length() == 0) return EtatMinutage.Refuse("aucun minutage publié pour ce récitateur")
        if (a.length() != nbVersetsWarsh) return EtatMinutage.Refuse("${a.length()} versets minutés au lieu de $nbVersetsWarsh (compte Warsh)")
        val d = LongArray(a.length()); val f = LongArray(a.length())
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            if (o.optInt("ayah") != i + 1) return EtatMinutage.Refuse("numérotation du minutage incohérente")
            d[i] = o.optLong("start_time", -1); f[i] = o.optLong("end_time", -1)
            if (d[i] < 0 || f[i] <= d[i]) return EtatMinutage.Refuse("temps invalides au verset ${i + 1}")
            if (i > 0 && d[i] < d[i - 1]) return EtatMinutage.Refuse("temps non croissants au verset ${i + 1}")
        }
        return EtatMinutage.Valide(Minutage(d, f))
    }

    private fun connexion(url: String): HttpURLConnection = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15000; readTimeout = 30000; instanceFollowRedirects = true
        setRequestProperty("User-Agent", "AL-QURAN-WARSH/2.0 (Android)")
    }

    private fun telechargerTexte(url: String): String {
        val c = connexion(url)
        try {
            if (c.responseCode !in 200..299) throw IllegalStateException("HTTP ${c.responseCode}")
            return c.inputStream.bufferedReader().readText()
        } finally { c.disconnect() }
    }

    /** Télécharge un fichier dans un fichier temporaire puis le renomme : jamais de fichier à moitié écrit. */
    fun telechargerFichier(url: String, dest: File, progression: (Long, Long) -> Unit, actif: () -> Boolean) {
        val tmp = File(dest.path + ".part")
        val c = connexion(url)
        try {
            if (c.responseCode !in 200..299) throw IllegalStateException("HTTP ${c.responseCode}")
            val total = c.contentLengthLong
            var lu = 0L
            c.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (!actif()) throw InterruptedException("annulé")
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n); lu += n
                        progression(lu, total)
                    }
                }
            }
            if (total > 0 && lu != total) throw IllegalStateException("téléchargement incomplet")
            dest.delete(); tmp.renameTo(dest)
        } finally {
            c.disconnect()
            if (tmp.exists() && !dest.exists()) tmp.delete()
        }
    }
}

data class EtatTelechargement(
    val file: List<Pair<Int, Int>> = emptyList(),   // (récitateur, sourate) en attente
    val enCours: Pair<Int, Int>? = null,
    val octets: Long = 0,
    val total: Long = 0,
    val erreur: String? = null,
    val version: Int = 0,                           // change à chaque fichier terminé
)

/** File de téléchargements (une sourate à la fois), qui continue tant que l'application tourne. */
object Telechargements {
    private val portee = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _etat = MutableStateFlow(EtatTelechargement())
    val etat: StateFlow<EtatTelechargement> = _etat.asStateFlow()
    private var travail: Job? = null
    private val attente = ArrayDeque<Pair<Int, Int>>()

    @Synchronized
    fun ajouter(ctx: Context, r: Recitateur, sourates: List<Int>) {
        val app = ctx.applicationContext
        sourates.filter { !StockageAudio.estTelecharge(app, r, it) }
            .map { r.id to it }
            .filter { it !in attente && it != _etat.value.enCours }
            .forEach { attente.addLast(it) }
        _etat.value = _etat.value.copy(file = attente.toList(), erreur = null)
        if (travail?.isActive != true) travail = portee.launch { boucle(app) }
    }

    @Synchronized
    fun toutAnnuler() {
        attente.clear()
        travail?.cancel()
        _etat.value = _etat.value.copy(file = emptyList(), enCours = null, octets = 0, total = 0)
    }

    @Synchronized
    private fun suivant(): Pair<Int, Int>? = attente.removeFirstOrNull().also {
        _etat.value = _etat.value.copy(file = attente.toList(), enCours = it, octets = 0, total = 0)
    }

    private suspend fun boucle(ctx: Context) {
        while (true) {
            val (rid, s) = suivant() ?: break
            val r = Recitateurs.parId(rid)
            try {
                StockageAudio.telechargerFichier(r.url(s), StockageAudio.fichier(ctx, r, s),
                    progression = { lu, total -> _etat.value = _etat.value.copy(octets = lu, total = total) },
                    actif = { portee.isActive && travail?.isActive != false })
                _etat.value = _etat.value.copy(version = _etat.value.version + 1)
            } catch (e: Exception) {
                if (e is InterruptedException || e is kotlinx.coroutines.CancellationException) break
                _etat.value = _etat.value.copy(erreur = "Sourate $s : ${e.message ?: "erreur réseau"}. Vérifiez la connexion.")
                synchronized(this) { attente.clear() }
                break
            }
        }
        _etat.value = _etat.value.copy(enCours = null, file = synchronized(this) { attente.toList() })
    }
}
