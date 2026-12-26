package ne.cleanmasterpro

import android.app.Application
import android.media.MediaScannerConnection
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ne.cleanmasterpro.core.Analyseur
import ne.cleanmasterpro.core.Bilan
import ne.cleanmasterpro.core.Element
import ne.cleanmasterpro.core.Deplacement
import ne.cleanmasterpro.core.Famille
import ne.cleanmasterpro.core.Rangement
import ne.cleanmasterpro.core.Similaires
import ne.cleanmasterpro.data.Images
import ne.cleanmasterpro.data.Rappel
import ne.cleanmasterpro.core.Nettoyeur
import ne.cleanmasterpro.core.Options
import ne.cleanmasterpro.core.Resultat
import ne.cleanmasterpro.data.Appareil
import ne.cleanmasterpro.data.Base
import ne.cleanmasterpro.data.Entree
import ne.cleanmasterpro.data.Etat
import ne.cleanmasterpro.data.Preferences
import ne.cleanmasterpro.data.Reglages

data class Interface(
    val etat: Etat = Etat(),
    val acces: Boolean = false,
    val enCours: Boolean = false,
    val suppression: Boolean = false,
    val message: String = "",
    val avancement: Float? = null,
    val resultat: Resultat? = null,
    val selection: Set<String> = emptySet(),
    val bilan: Bilan? = null,
    val similaires: List<List<Element>>? = null,
    val plan: List<Deplacement>? = null,
    val ranges: List<Deplacement> = emptyList(),
    val preferences: Preferences = Preferences()
)

class ModeleVue(application: Application) : AndroidViewModel(application) {
    private val reglages = Reglages(application)
    private val dao = Base.ouvrir(application).historique()
    private var tache: Job? = null

    val ui = MutableStateFlow(Interface(preferences = reglages.lire()))
    val historique = dao.tout().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun actualiser() {
        val c = getApplication<Application>()
        ui.update { it.copy(etat = Appareil.etat(c), acces = Appareil.accesAutorise(c)) }
    }

    fun analyser(approfondie: Boolean) {
        if (ui.value.enCours || !ui.value.acces) return
        val p = ui.value.preferences
        ui.update {
            it.copy(enCours = true, suppression = false, message = "Préparation…", avancement = null,
                resultat = null, selection = emptySet(), bilan = null, similaires = null)
        }
        tache = viewModelScope.launch {
            try {
                val r = withContext(Dispatchers.Default) {
                    @Suppress("DEPRECATION")
                    val racine = Environment.getExternalStorageDirectory()
                    Analyseur(racine).analyser(
                        Options(p.categories, p.seuilMo * 1_000_000L, approfondie),
                        controle = { ensureActive() },
                        progression = { m, a -> ui.update { it.copy(message = m, avancement = a) } }
                    )
                }
                actualiser()
                ui.update { it.copy(resultat = r, selection = r.preselection) }
                val details = r.parCategorie.entries.joinToString("\n") { "${it.key.titre} : ${it.value.size}" }
                noter(false, r.recuperable, r.nombreFichiers,
                    (if (approfondie) "Analyse approfondie" else "Analyse rapide") + "\n" + details)
            } finally {
                ui.update { it.copy(enCours = false) }
            }
        }
    }

    fun annuler() {
        tache?.cancel()
    }

    fun cocher(chemins: Collection<String>, oui: Boolean) {
        ui.update { it.copy(selection = if (oui) it.selection + chemins else it.selection - chemins.toSet()) }
    }

    /** Coche toutes les copies de chaque groupe et décoche le premier, qui est conservé. */
    fun cocherSaufUn(groupes: List<List<Element>>) {
        cocher(groupes.flatMap { g -> g.drop(1).map { it.chemin } }, true)
        // Décochés en dernier : un fichier présent dans deux groupes reste conservé.
        cocher(groupes.map { it.first().chemin }, false)
    }

    /** Éléments affichables de l'analyse, indexés par chemin. */
    fun selectionnes(limite: Set<String>? = null): List<Element> {
        val s = ui.value
        val r = s.resultat ?: return emptyList()
        return (r.parCategorie.values.flatten() + r.familles.values.flatten())
            .filter { it.chemin in s.selection && (limite == null || it.chemin in limite) }.distinctBy { it.chemin }
    }

    /** [limite] restreint la suppression aux fichiers de l'écran affiché. */
    fun supprimer(limite: Set<String>? = null) {
        val r = ui.value.resultat ?: return
        val choix = selectionnes(limite)
        if (choix.isEmpty() || ui.value.enCours) return
        ui.update { it.copy(enCours = true, suppression = true, message = "Suppression…", avancement = 0f) }
        tache = viewModelScope.launch {
            // Lu ici : « tache » n'est pas encore affectée quand la coroutine démarre.
            val moi = coroutineContext[Job]
            try {
                // L'annulation arrête avant le fichier suivant ; le bilan reste enregistré.
                withContext(kotlinx.coroutines.NonCancellable) {
                    val bilan = withContext(Dispatchers.IO) {
                        Nettoyeur.supprimer(choix, r.doublons + ui.value.similaires.orEmpty(), annule = { moi?.isActive == false }) { f, t ->
                            ui.update { it.copy(message = "Suppression : $f / $t", avancement = f.toFloat() / t) }
                        }
                    }
                    MediaScannerConnection.scanFile(
                        getApplication(), bilan.supprimes.map { it.chemin }.toTypedArray(), null, null
                    )
                    actualiser()
                    val partis = bilan.supprimes.map { it.chemin }.toSet()
                    ui.update {
                        it.copy(
                            bilan = bilan,
                            resultat = r.sans(partis),
                            selection = it.selection - partis,
                            similaires = it.similaires?.map { g -> g.filter { e -> e.chemin !in partis } }
                                ?.filter { g -> g.size > 1 }
                        )
                    }
                    val effaces = bilan.supprimes.map { it.chemin }.toHashSet()
                    val parCategorie = r.parCategorie.mapNotNull { (cat, v) ->
                        val n = v.count { it.chemin in effaces }
                        if (n > 0) "${cat.titre} : $n" else null
                    }.joinToString("\n")
                    noter(true, bilan.libere, bilan.supprimes.size, parCategorie)
                }
            } finally {
                ui.update { it.copy(enCours = false, suppression = false) }
            }
        }
    }

    fun chercherSimilaires() {
        val images = ui.value.resultat?.familles?.get(Famille.IMAGES) ?: return
        if (ui.value.enCours) return
        ui.update { it.copy(enCours = true, message = "Préparation…", avancement = 0f, similaires = null, selection = emptySet()) }
        tache = viewModelScope.launch {
            try {
                val groupes = withContext(Dispatchers.Default) {
                    val empreintes = images.mapIndexedNotNull { i, e ->
                        ensureActive()
                        if (i % 20 == 0) ui.update {
                            it.copy(message = "Photos comparées : $i / ${images.size}", avancement = i.toFloat() / images.size)
                        }
                        Images.empreinte(e.chemin)?.let { h -> e to h }
                    }
                    Similaires.grouper(empreintes, controle = { ensureActive() })
                }
                ui.update { it.copy(similaires = groupes) }
            } finally {
                ui.update { it.copy(enCours = false) }
            }
        }
    }

    @Suppress("DEPRECATION")
    fun preparerRangement() {
        viewModelScope.launch {
            val plan = withContext(Dispatchers.IO) { Rangement.plan(Environment.getExternalStorageDirectory()) }
            ui.update { it.copy(plan = plan) }
        }
    }

    fun ranger() {
        val plan = ui.value.plan ?: return
        viewModelScope.launch {
            val faits = withContext(Dispatchers.IO) { Rangement.appliquer(plan) }
            signaler(faits)
            // Les chemins ont changé : l'ancienne analyse n'est plus valable.
            ui.update { it.copy(plan = null, ranges = it.ranges + faits, resultat = null, selection = emptySet(), similaires = null) }
        }
    }

    fun annulerRangement() {
        val faits = ui.value.ranges
        viewModelScope.launch {
            val restes = withContext(Dispatchers.IO) { Rangement.annuler(faits) }
            signaler(faits)
            ui.update { it.copy(ranges = restes, plan = null, resultat = null, selection = emptySet(), similaires = null) }
        }
    }

    private fun signaler(d: List<Deplacement>) {
        MediaScannerConnection.scanFile(getApplication(), d.flatMap { listOf(it.de, it.vers) }.toTypedArray(), null, null)
    }

    fun fermerBilan() = ui.update { it.copy(bilan = null) }

    fun changer(p: Preferences) {
        reglages.ecrire(p)
        Rappel.programmer(getApplication(), p.rappel)
        ui.update { it.copy(preferences = p) }
    }

    fun viderHistorique() {
        viewModelScope.launch { dao.vider() }
    }

    private suspend fun noter(nettoyage: Boolean, octets: Long, fichiers: Int, details: String) {
        val e = ui.value.etat
        dao.ajouter(
            Entree(date = System.currentTimeMillis(), nettoyage = nettoyage, octets = octets,
                fichiers = fichiers, details = details, utilise = e.utilise, total = e.total)
        )
    }
}
