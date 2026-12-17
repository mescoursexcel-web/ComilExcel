package ne.quranwarsh.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import ne.quranwarsh.audio.LecteurAudio
import ne.quranwarsh.audio.Repetition
import ne.quranwarsh.audio.Telechargements
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ne.quranwarsh.data.Carnet
import ne.quranwarsh.data.Coran
import ne.quranwarsh.data.EcoleTajwid
import ne.quranwarsh.widgets.WidgetHifz
import ne.quranwarsh.widgets.WidgetReprendre
import ne.quranwarsh.widgets.Widgets
import ne.quranwarsh.data.Favori
import ne.quranwarsh.data.Tajwid
import ne.quranwarsh.data.Hifz
import ne.quranwarsh.data.PassageHifz
import ne.quranwarsh.data.SeanceHifz
import ne.quranwarsh.data.TableauHifz
import ne.quranwarsh.data.VersetAppris
import ne.quranwarsh.data.Normalisation
import ne.quranwarsh.data.Note
import ne.quranwarsh.data.Passage
import ne.quranwarsh.data.Reglages
import ne.quranwarsh.data.Signet
import ne.quranwarsh.data.Sourate
import ne.quranwarsh.data.StockReglages
import ne.quranwarsh.data.Verset
import org.json.JSONObject
import java.time.LocalDate
import kotlin.random.Random

data class Statistiques(
    val pagesLues: Int = 0,
    val pagesAujourdhui: Int = 0,
    val semaine: List<Int> = List(7) { 0 },
)

data class ResultatRecherche(
    val requete: String = "",
    val reference: Verset? = null,
    val page: Int? = null,
    val juz: Int? = null,
    val sourates: List<Sourate> = emptyList(),
    val versets: List<Verset> = emptyList(),
    val total: Int = 0,
)

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val stock = StockReglages(app)
    private val carnet = Carnet(app)

    private val _coran = MutableStateFlow<Coran?>(null)
    val coran: StateFlow<Coran?> = _coran.asStateFlow()
    private val _erreur = MutableStateFlow<String?>(null)
    val erreur: StateFlow<String?> = _erreur.asStateFlow()

    private val _reglages = MutableStateFlow(stock.lire())
    val reglages: StateFlow<Reglages> = _reglages.asStateFlow()

    private val _favoris = MutableStateFlow<List<Favori>>(emptyList())
    val favoris: StateFlow<List<Favori>> = _favoris.asStateFlow()
    private val _notes = MutableStateFlow<List<Note>>(emptyList())
    val notes: StateFlow<List<Note>> = _notes.asStateFlow()
    private val _signets = MutableStateFlow<List<Signet>>(emptyList())
    val signets: StateFlow<List<Signet>> = _signets.asStateFlow()
    private val _historique = MutableStateFlow<List<Passage>>(emptyList())
    val historique: StateFlow<List<Passage>> = _historique.asStateFlow()
    private val _stats = MutableStateFlow(Statistiques())
    val stats: StateFlow<Statistiques> = _stats.asStateFlow()
    private val _hifz = MutableStateFlow(TableauHifz())
    val hifz: StateFlow<TableauHifz> = _hifz.asStateFlow()
    private val _appris = MutableStateFlow<Map<Int, VersetAppris>>(emptyMap())
    val appris: StateFlow<Map<Int, VersetAppris>> = _appris.asStateFlow()
    private val _seancesHifz = MutableStateFlow<List<SeanceHifz>>(emptyList())
    val seancesHifz: StateFlow<List<SeanceHifz>> = _seancesHifz.asStateFlow()

    /** Leçons de tajwid, chargées à la première ouverture de l'école. */
    val ecoleTajwid: EcoleTajwid by lazy { Tajwid.charger(getApplication()) }
    private val _scoresTajwid = MutableStateFlow<Map<String, Int>>(emptyMap())
    val scoresTajwid: StateFlow<Map<String, Int>> = _scoresTajwid.asStateFlow()

    fun enregistrerScore(lecon: String, score: Int) {
        viewModelScope.launch(Dispatchers.IO) { carnet.enregistrerScore(lecon, score); _scoresTajwid.value = carnet.scoresTajwid() }
    }

    private val _versetDuJour = MutableStateFlow<Verset?>(null)
    val versetDuJour: StateFlow<Verset?> = _versetDuJour.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                val c = withContext(Dispatchers.IO) { Coran.charger(app) }
                _coran.value = c
                Widgets.actualiser(app)   // la base vient d'être vérifiée : les widgets peuvent l'afficher
                if (!c.integre) _erreur.value = "Le contrôle d'intégrité du texte coranique a échoué. Réinstallez l'application."
                _versetDuJour.value = versetDuJour(c, LocalDate.now().toEpochDay())
                val r = _reglages.value
                LecteurAudio.initialiser(app, c.sourates.map { it.nbVersets }, c.sourates.map { it.nomLat },
                    r.recitateur, r.vitesse, r.lectureContinue)
            } catch (e: Exception) {
                _erreur.value = "Impossible d'ouvrir le texte du Coran : ${e.message}"
            }
            rafraichirCarnet()
        }
    }

    init {
        // Un téléchargement terminé : le fichier local remplacera la diffusion en ligne.
        viewModelScope.launch {
            Telechargements.etat.map { it.version }.distinctUntilChanged().collect { if (it > 0) LecteurAudio.actualiserSources() }
        }
    }

    // ---------- Audio ----------
    fun ecouter(sourate: Int, verset: Int = 1, repetition: Repetition? = null) {
        LecteurAudio.jouer(_reglages.value.recitateur, sourate, verset, repetition)
    }

    fun choisirRecitateur(id: Int) {
        modifierReglages { it.copy(recitateur = id) }
        val e = LecteurAudio.etat.value
        if (e.actif) LecteurAudio.jouer(id, e.sourate, e.verset.coerceAtLeast(1), e.repetition)
    }

    fun choisirVitesse(v: Float) { modifierReglages { it.copy(vitesse = v) }; LecteurAudio.vitesse(v) }
    fun choisirContinu(c: Boolean) { modifierReglages { it.copy(lectureContinue = c) }; LecteurAudio.continu(c) }

    private fun candidatsCitation(c: Coran) = c.versets.filter { it.texte.length in 45..230 }

    private fun versetDuJour(c: Coran, graine: Long): Verset {
        val liste = candidatsCitation(c)
        return liste[Random(graine).nextInt(liste.size)]
    }

    fun nouvelleCitation() {
        val c = _coran.value ?: return
        _versetDuJour.value = versetDuJour(c, System.nanoTime())
    }

    fun rafraichirCarnet() {
        viewModelScope.launch(Dispatchers.IO) {
            _favoris.value = carnet.favoris()
            _notes.value = carnet.notes()
            _signets.value = carnet.signets()
            _historique.value = carnet.historique()
            _stats.value = Statistiques(carnet.nbPagesLues(), carnet.nbPagesLuesAujourdhui(), carnet.pagesParJour())
            rafraichirHifz()
            _scoresTajwid.value = carnet.scoresTajwid()
        }
    }

    private fun rafraichirHifz() {
        val c = _coran.value ?: return
        val r = _reglages.value
        val appris = carnet.hifz()
        val seances = carnet.sessionsHifz(2000)
        _appris.value = appris.associateBy { it.sourate * 1000 + it.verset }
        _seancesHifz.value = seances
        _hifz.value = Hifz.tableau(c, appris, seances, Hifz.ordre(r.hifzProgramme, r.hifzChoix), r.hifzVersetsParJour)
    }

    // ---------- Mémorisation ----------
    fun enregistrerSeance(p: PassageHifz, type: String, note: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            carnet.enregistrerSeance(p.sourate, p.de, p.a, type, note, Hifz.aujourdhui()); rafraichirHifz()
            Widgets.actualiser(getApplication<Application>(), WidgetHifz::class.java)
        }
    }

    fun oublier(p: PassageHifz) {
        viewModelScope.launch(Dispatchers.IO) { carnet.oublier(p.sourate, p.de, p.a); rafraichirHifz() }
    }

    fun reglerHifz(f: (Reglages) -> Reglages) {
        modifierReglages(f)
        viewModelScope.launch(Dispatchers.IO) { rafraichirHifz() }
    }

    // ---------- Réglages ----------
    fun modifierReglages(f: (Reglages) -> Reglages) {
        val r = f(_reglages.value)
        _reglages.value = r
        stock.ecrire(r)
    }

    // ---------- Position de lecture ----------
    fun ouvrirSourate(v: Verset) {
        viewModelScope.launch(Dispatchers.IO) {
            carnet.noterPassage(v.sourate, v.numero, v.page, "lecture"); rafraichirCarnet()
        }
    }

    fun positionLecture(v: Verset) {
        modifierReglages { it.copy(dernierMode = "lecture", derniereSourate = v.sourate, dernierVerset = v.numero, dernierePage = v.page) }
        viewModelScope.launch(Dispatchers.IO) { carnet.marquerPageLue(v.page); majStats(); Widgets.actualiser(getApplication<Application>(), WidgetReprendre::class.java) }
    }

    fun positionMushaf(page: Int) {
        val premier = _coran.value?.versetsPage(page)?.firstOrNull()
        modifierReglages {
            it.copy(dernierMode = "mushaf", dernierePage = page,
                derniereSourate = premier?.sourate ?: it.derniereSourate, dernierVerset = premier?.numero ?: it.dernierVerset)
        }
        viewModelScope.launch(Dispatchers.IO) {
            carnet.marquerPageLue(page)
            if (premier != null) carnet.noterPassage(premier.sourate, premier.numero, page, "mushaf")
            _historique.value = carnet.historique()
            majStats()
            Widgets.actualiser(getApplication<Application>(), WidgetReprendre::class.java)
        }
    }

    private fun majStats() {
        _stats.value = Statistiques(carnet.nbPagesLues(), carnet.nbPagesLuesAujourdhui(), carnet.pagesParJour())
    }

    // ---------- Favoris, notes, signets ----------
    fun ajouterFavori(v: Verset, collection: String) = io { carnet.ajouterFavori(v.sourate, v.numero, collection) }
    fun retirerFavori(sourate: Int, verset: Int, collection: String? = null) = io { carnet.retirerFavori(sourate, verset, collection) }
    fun enregistrerNote(v: Verset, texte: String) = io { carnet.enregistrerNote(v.sourate, v.numero, texte) }
    fun supprimerNote(sourate: Int, verset: Int) = io { carnet.enregistrerNote(sourate, verset, "") }
    fun ajouterSignet(nom: String, v: Verset) = io { carnet.ajouterSignet(nom, v.sourate, v.numero, v.page) }
    fun supprimerSignet(id: Long) = io { carnet.supprimerSignet(id) }
    fun effacerHistorique() = io { carnet.effacerHistorique() }

    private fun io(bloc: () -> Unit) {
        viewModelScope.launch(Dispatchers.IO) { bloc(); rafraichirCarnet() }
    }

    // ---------- Sauvegarde / restauration ----------
    suspend fun exporter(uri: Uri): String = withContext(Dispatchers.IO) {
        try {
            val o = carnet.exporter().put("reglages", stock.versJson(_reglages.value))
            getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.use {
                it.write(o.toString(2).toByteArray(Charsets.UTF_8))
            } ?: return@withContext "Impossible d'écrire le fichier."
            "Sauvegarde enregistrée."
        } catch (e: Exception) {
            "Échec de la sauvegarde : ${e.message}"
        }
    }

    suspend fun importer(uri: Uri): String = withContext(Dispatchers.IO) {
        try {
            val texte = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                it.readBytes().toString(Charsets.UTF_8)
            } ?: return@withContext "Impossible de lire le fichier."
            val o = JSONObject(texte)
            val n = carnet.importer(o)
            o.optJSONObject("reglages")?.let { r -> modifierReglages { stock.depuisJson(r, it) } }
            rafraichirCarnet()
            "Restauration terminée : $n éléments."
        } catch (e: Exception) {
            "Échec de la restauration : ${e.message}"
        }
    }

    // ---------- Recherche (hors connexion) ----------
    suspend fun rechercher(brut: String): ResultatRecherche = withContext(Dispatchers.Default) {
        val c = _coran.value ?: return@withContext ResultatRecherche(brut)
        val q = brut.trim()
        if (q.isEmpty()) return@withContext ResultatRecherche(brut)

        val chiffres = q.map { ch -> if (ch in '٠'..'٩') '0' + (ch - '٠') else ch }.joinToString("")
        Regex("^(\\d{1,3})\\s*[:.,/ ]\\s*(\\d{1,3})$").find(chiffres)?.let { m ->
            val v = c.verset(m.groupValues[1].toInt(), m.groupValues[2].toInt())
            return@withContext ResultatRecherche(brut, reference = v, total = if (v != null) 1 else 0)
        }
        Regex("^(?:p|page)\\s*(\\d{1,3})$", RegexOption.IGNORE_CASE).find(chiffres)?.let { m ->
            val p = m.groupValues[1].toInt()
            if (p in 1..604) return@withContext ResultatRecherche(brut, page = p, total = 1)
        }
        Regex("^(?:juz|jouz|jozz|j)\\s*(\\d{1,2})$", RegexOption.IGNORE_CASE).find(chiffres)?.let { m ->
            val j = m.groupValues[1].toInt()
            if (j in 1..30) return@withContext ResultatRecherche(brut, juz = j, total = 1)
        }
        if (Regex("^\\d{1,3}$").matches(chiffres)) {
            val n = chiffres.toInt()
            return@withContext ResultatRecherche(brut, sourates = c.sourates.filter { it.numero == n }, total = if (n in 1..114) 1 else 0)
        }

        if (Normalisation.contientArabe(q)) {
            val nq = Normalisation.arabe(q)
            if (nq.isEmpty()) return@withContext ResultatRecherche(brut)
            val sq = Normalisation.sansAlif(nq)
            val sourates = c.sourates.filter { Normalisation.arabe(it.nomAr).contains(nq) || Normalisation.sansAlif(Normalisation.arabe(it.nomAr)).contains(sq) }
            val trouves = c.versets.filter { it.recherche.contains(nq) || (sq.length >= 2 && it.rechercheSansAlif.contains(sq)) }
            ResultatRecherche(brut, sourates = sourates, versets = trouves.take(500), total = trouves.size)
        } else {
            val lq = Normalisation.latin(q)
            val sourates = c.sourates.filter {
                val nom = Normalisation.latin(it.nomLat)
                nom.contains(lq) || nom.replace(" ", "").contains(lq.replace(" ", ""))
            }
            ResultatRecherche(brut, sourates = sourates, total = sourates.size)
        }
    }
}
