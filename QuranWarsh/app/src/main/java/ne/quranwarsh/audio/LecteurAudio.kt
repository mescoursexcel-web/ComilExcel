package ne.quranwarsh.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Répétition d'une plage de versets [de..a] (un seul verset si de == a). fois = 0 : sans fin. */
data class Repetition(
    val sourate: Int,
    val de: Int,
    val a: Int,
    val fois: Int,
    val faites: Int = 0,
    val pauseALaFin: Boolean = false,
    /** Vrai : chaque verset est répété « fois » fois avant de passer au suivant (mémorisation). */
    val parVerset: Boolean = false,
    val courant: Int = de,
) {
    val libelle: String
        get() {
            if (parVerset) return "verset $courant (${faites + 1}/${if (fois == 0) "∞" else fois}) · chacun des versets $de à $a"
            val plage = if (de == a) "verset $de" else "versets $de à $a"
            val n = if (fois == 0) "en boucle" else if (fois == 1) "une fois" else "${faites + 1}/$fois"
            return "$plage · $n"
        }
}

data class EtatLecteur(
    val actif: Boolean = false,
    val enLecture: Boolean = false,
    val chargement: Boolean = false,
    val recitateur: Int = Recitateurs.tous.first().id,
    val sourate: Int = 1,
    val verset: Int = 0,               // 0 : avant le premier verset (isti‘adha, basmala)
    val position: Long = 0,
    val duree: Long = 0,
    val minutage: EtatMinutage = EtatMinutage.Absent,
    val vitesse: Float = 1f,
    val continu: Boolean = true,
    val repetition: Repetition? = null,
    val horsLigne: Boolean = false,
    val erreur: String? = null,
) {
    val synchronise get() = minutage is EtatMinutage.Valide
}

/**
 * Lecteur unique de l'application (ExoPlayer). Le service ServiceLecture expose ce même lecteur
 * au système : lecture en arrière-plan, notification et commandes de l'écran de verrouillage.
 */
object LecteurAudio {
    private val portee = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var joueur: ExoPlayer? = null
    private var controleur: com.google.common.util.concurrent.ListenableFuture<MediaController>? = null
    private lateinit var appCtx: Context
    private var nbVersets: List<Int> = emptyList()
    private var nomsSourates: List<String> = emptyList()
    private val minutages = HashMap<Pair<Int, Int>, EtatMinutage>()

    private val _etat = MutableStateFlow(EtatLecteur())
    val etat: StateFlow<EtatLecteur> = _etat.asStateFlow()

    /** À appeler une fois (données de la sourate nécessaires au contrôle du minutage). */
    fun initialiser(ctx: Context, versetsParSourate: List<Int>, noms: List<String>, recitateur: Int, vitesse: Float, continu: Boolean) {
        appCtx = ctx.applicationContext
        nbVersets = versetsParSourate
        nomsSourates = noms
        if (!_etat.value.actif) _etat.value = _etat.value.copy(recitateur = recitateur, vitesse = vitesse, continu = continu)
    }

    fun joueur(ctx: Context): ExoPlayer {
        if (!::appCtx.isInitialized) appCtx = ctx.applicationContext
        joueur?.let { return it }
        val p = ExoPlayer.Builder(ctx.applicationContext)
            .setAudioAttributes(
                AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(),
                /* handleAudioFocus = */ true,
            )
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        p.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _etat.value = _etat.value.copy(enLecture = isPlaying)
            }
            override fun onPlaybackStateChanged(state: Int) {
                _etat.value = _etat.value.copy(chargement = state == Player.STATE_BUFFERING)
            }
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val s = p.currentMediaItemIndex + 1
                _etat.value = _etat.value.copy(sourate = s, verset = 0, repetition = _etat.value.repetition?.takeIf { it.sourate == s })
                chargerMinutage(s)
            }
            override fun onPlayerError(error: PlaybackException) {
                _etat.value = _etat.value.copy(
                    erreur = "Lecture impossible. Vérifiez la connexion Internet, ou téléchargez la sourate pour l'écouter hors connexion.",
                    enLecture = false,
                )
            }
        })
        p.setPlaybackSpeed(_etat.value.vitesse)
        p.pauseAtEndOfMediaItems = !_etat.value.continu
        joueur = p
        boucle()
        return p
    }

    private fun lierService() {
        if (controleur != null) return
        val jeton = SessionToken(appCtx, ComponentName(appCtx, ServiceLecture::class.java))
        controleur = MediaController.Builder(appCtx, jeton).buildAsync()
    }

    private fun recitateur() = Recitateurs.parId(_etat.value.recitateur)

    private fun elements(r: Recitateur): List<MediaItem> = (1..114).map { s ->
        val local = StockageAudio.fichier(appCtx, r, s)
        val uri = if (local.exists() && local.length() > 0) Uri.fromFile(local) else Uri.parse(r.url(s))
        MediaItem.Builder()
            .setMediaId("${r.id}/$s")
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle("$s. ${nomsSourates.getOrElse(s - 1) { "" }}")
                    .setArtist(r.nom)
                    .setAlbumTitle("AL-QURAN WARSH · riwaya Warsh")
                    .build()
            )
            .build()
    }

    private fun chargerMinutage(s: Int, apres: (() -> Unit)? = null) {
        val r = recitateur()
        val cle = r.id to s
        minutages[cle]?.let { m ->
            if (m !is EtatMinutage.Absent) {
                _etat.value = _etat.value.copy(minutage = m); apres?.invoke(); return
            }
        }
        _etat.value = _etat.value.copy(minutage = EtatMinutage.Absent)
        portee.launch {
            val m = StockageAudio.minutage(appCtx, r, s, nbVersets.getOrElse(s - 1) { 0 })
            minutages[cle] = m
            if (_etat.value.sourate == s && _etat.value.recitateur == r.id) _etat.value = _etat.value.copy(minutage = m)
            apres?.invoke()
        }
    }

    /** Joue une sourate à partir d'un verset (le début du fichier si verset = 1 : isti‘adha et basmala comprises). */
    fun jouer(recitateurId: Int, sourate: Int, verset: Int = 1, repetition: Repetition? = null) {
        val p = joueur(appCtx)
        lierService()
        val changementRecitateur = recitateurId != _etat.value.recitateur || p.mediaItemCount == 0
        _etat.value = _etat.value.copy(
            actif = true, recitateur = recitateurId, sourate = sourate, verset = 0, erreur = null, repetition = repetition,
            horsLigne = StockageAudio.estTelecharge(appCtx, Recitateurs.parId(recitateurId), sourate),
        )
        chargerMinutage(sourate) {
            val m = (_etat.value.minutage as? EtatMinutage.Valide)?.m
            val depart = if (verset > 1 && m != null) m.debut(verset) else 0L
            if (changementRecitateur) {
                p.setMediaItems(elements(recitateur()), sourate - 1, depart)
                p.prepare()
            } else {
                p.seekTo(sourate - 1, depart)
                if (p.playbackState == Player.STATE_IDLE) p.prepare()
            }
            p.play()
        }
    }

    /** Recharge la liste (après un téléchargement, le fichier local remplace la diffusion en ligne). */
    fun actualiserSources() {
        val p = joueur ?: return
        if (p.mediaItemCount == 0 || p.isPlaying) return
        val i = p.currentMediaItemIndex; val pos = p.currentPosition
        p.setMediaItems(elements(recitateur()), i, pos)
        p.prepare()
    }

    fun basculer() {
        val p = joueur ?: return
        if (p.isPlaying) p.pause() else {
            if (p.playbackState == Player.STATE_ENDED) p.seekTo(p.currentMediaItemIndex, 0)
            if (p.playbackState == Player.STATE_IDLE) p.prepare()
            p.play()
        }
    }

    fun pause() { joueur?.pause() }

    fun arreter() {
        joueur?.let { it.stop(); it.clearMediaItems() }
        _etat.value = _etat.value.copy(actif = false, enLecture = false, repetition = null, verset = 0, position = 0, duree = 0)
    }

    fun versetSuivant() {
        val p = joueur ?: return
        val e = _etat.value
        val m = (e.minutage as? EtatMinutage.Valide)?.m
        if (m == null) { p.seekTo((p.currentPosition + 10_000).coerceAtMost(p.duration.coerceAtLeast(0))); return }
        if (e.verset < m.nb) p.seekTo(m.debut(e.verset + 1))
        else if (p.hasNextMediaItem()) p.seekToNextMediaItem()
    }

    fun versetPrecedent() {
        val p = joueur ?: return
        val e = _etat.value
        val m = (e.minutage as? EtatMinutage.Valide)?.m
        if (m == null) { p.seekTo((p.currentPosition - 10_000).coerceAtLeast(0)); return }
        when {
            e.verset > 1 && p.currentPosition - m.debut(e.verset) > 1500 -> p.seekTo(m.debut(e.verset))
            e.verset > 1 -> p.seekTo(m.debut(e.verset - 1))
            else -> p.seekTo(0)
        }
    }

    fun allerA(position: Long) { joueur?.seekTo(position) }

    fun vitesse(v: Float) {
        _etat.value = _etat.value.copy(vitesse = v)
        joueur?.setPlaybackSpeed(v)
    }

    fun continu(c: Boolean) {
        _etat.value = _etat.value.copy(continu = c)
        joueur?.pauseAtEndOfMediaItems = !c
    }

    fun repeter(r: Repetition?) {
        _etat.value = _etat.value.copy(repetition = r)
        val p = joueur ?: return
        val m = (_etat.value.minutage as? EtatMinutage.Valide)?.m ?: return
        if (r != null && r.sourate == _etat.value.sourate && _etat.value.verset !in r.de..r.a) {
            p.seekTo(m.debut(r.de))
        }
    }

    fun effacerErreur() { _etat.value = _etat.value.copy(erreur = null) }

    /** Suivi de la position : verset en cours et répétitions (vérifiées toutes les 50 ms). */
    private fun boucle() {
        portee.launch {
            while (true) {
                val p = joueur
                if (p != null && p.mediaItemCount > 0) {
                    val pos = p.currentPosition
                    val e = _etat.value
                    val m = (e.minutage as? EtatMinutage.Valide)?.m
                    val v = m?.versetA(pos) ?: 0
                    val rep = e.repetition
                    var nouvelleRep = rep
                    if (m != null && rep != null && rep.parVerset && p.isPlaying && rep.sourate == e.sourate) {
                        val c = rep.courant
                        when {
                            (v == c && pos >= m.fin(c) - 40) || v == c + 1 -> {
                                val faites = rep.faites + 1
                                nouvelleRep = when {
                                    rep.fois == 0 || faites < rep.fois -> { p.seekTo(m.debut(c)); rep.copy(faites = faites) }
                                    c < rep.a -> rep.copy(courant = c + 1, faites = 0)
                                    else -> { if (rep.pauseALaFin) { p.pause(); p.seekTo(m.debut(rep.a)) }; null }
                                }
                            }
                            // Saut manuel vers un autre verset de la plage : la répétition reprend à partir de lui.
                            v in (c + 2)..rep.a || v in rep.de until (c - 1) -> nouvelleRep = rep.copy(courant = v, faites = 0)
                            // Saut hors de la plage : retour au verset en cours.
                            v != 0 && (v < rep.de || v > rep.a + 1) -> p.seekTo(m.debut(c))
                        }
                    } else if (m != null && rep != null && p.isPlaying && rep.sourate == e.sourate && v >= rep.de &&
                        (pos >= m.fin(rep.a) - 40 || v > rep.a)
                    ) {
                        val faites = rep.faites + 1
                        if (rep.fois == 0 || faites < rep.fois) {
                            p.seekTo(m.debut(rep.de))
                            nouvelleRep = rep.copy(faites = faites)
                        } else {
                            nouvelleRep = null
                            if (rep.pauseALaFin) { p.pause(); p.seekTo(m.debut(rep.a)) }
                        }
                    }
                    val d = p.duration
                    if (pos != e.position || v != e.verset || nouvelleRep != rep) {
                        _etat.value = e.copy(position = pos, verset = if (nouvelleRep != rep) e.verset else v,
                            duree = if (d > 0) d else e.duree, repetition = nouvelleRep)
                    }
                }
                delay(if (_etat.value.repetition != null) 50 else 150)
            }
        }
    }
}
