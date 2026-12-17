package ne.quranwarsh

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import ne.quranwarsh.data.Coran
import ne.quranwarsh.ui.AppViewModel
import ne.quranwarsh.ui.ecrans.EcranAccueil
import ne.quranwarsh.ui.ecrans.EcranAudio
import ne.quranwarsh.ui.ecrans.EcranHifz
import ne.quranwarsh.ui.ecrans.EcranLecon
import ne.quranwarsh.ui.ecrans.EcranTajwid
import ne.quranwarsh.ui.ecrans.EcranSeanceHifz
import ne.quranwarsh.ui.ecrans.EcranCarnet
import ne.quranwarsh.ui.ecrans.EcranIndex
import ne.quranwarsh.ui.ecrans.EcranLecture
import ne.quranwarsh.ui.ecrans.EcranMushaf
import ne.quranwarsh.ui.ecrans.EcranParametres
import ne.quranwarsh.ui.ecrans.EcranRecherche
import ne.quranwarsh.ui.theme.ThemeQuran
import ne.quranwarsh.widgets.Ouverture

class MainActivity : ComponentActivity() {
    /** Demande d'ouverture venant d'un widget (au lancement ou quand l'application est déjà ouverte). */
    private val demande = mutableStateOf<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        demande.value = intent
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) demande.value = intent
        enableEdgeToEdge()
        setContent {
            val vm: AppViewModel = viewModel()
            val reglages by vm.reglages.collectAsState()
            ThemeQuran(reglages.theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val coran by vm.coran.collectAsState()
                    val erreur by vm.erreur.collectAsState()
                    val c = coran
                    when {
                        erreur != null -> Message(erreur!!)
                        c == null -> Chargement()
                        else -> Navigation(vm, c, demande.value) { demande.value = null }
                    }
                }
            }
        }
    }
}

@Composable
private fun Chargement() {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Text("Ouverture du Mushaf…", Modifier.padding(top = 16.dp))
    }
}

@Composable
private fun Message(texte: String) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(texte, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
    }
}

/** Ouvre un verset dans le mode choisi (lecture continue ou page du Mushaf). */
fun NavHostController.ouvrir(coran: Coran, sourate: Int, verset: Int, mode: String) {
    if (mode == "mushaf") {
        val page = coran.verset(sourate, verset)?.page ?: coran.sourate(sourate).pageDebut
        navigate("mushaf/$page")
    } else navigate("lecture/$sourate/$verset")
}

@Composable
private fun Navigation(vm: AppViewModel, coran: Coran, demande: Intent?, traitee: () -> Unit) {
    val nav = rememberNavController()
    LaunchedEffect(demande) {
        val i = demande ?: return@LaunchedEffect
        val r = vm.reglages.value
        when (i.getStringExtra(Ouverture.EXTRA)) {
            Ouverture.REPRENDRE -> when (r.dernierMode) {
                "mushaf" -> nav.navigate("mushaf/${r.dernierePage}")
                "lecture" -> nav.navigate("lecture/${r.derniereSourate}/${r.dernierVerset}")
                else -> nav.navigate("lecture/1/1")
            }
            Ouverture.VERSET -> {
                val s = i.getIntExtra(Ouverture.EXTRA_SOURATE, 1).coerceIn(1, 114)
                nav.navigate("lecture/$s/${i.getIntExtra(Ouverture.EXTRA_VERSET, 1).coerceAtLeast(1)}")
            }
            Ouverture.HIFZ -> nav.navigate("hifz")
        }
        traitee()
    }
    NavHost(nav, startDestination = "accueil") {
        composable("accueil") { EcranAccueil(vm, coran, nav) }
        composable(
            "index?onglet={onglet}",
            arguments = listOf(navArgument("onglet") { type = NavType.IntType; defaultValue = 0 })
        ) { e -> EcranIndex(vm, coran, nav, e.arguments?.getInt("onglet") ?: 0) }
        composable(
            "lecture/{s}/{v}",
            arguments = listOf(navArgument("s") { type = NavType.IntType }, navArgument("v") { type = NavType.IntType })
        ) { e -> EcranLecture(vm, coran, nav, e.arguments?.getInt("s") ?: 1, e.arguments?.getInt("v") ?: 1) }
        composable(
            "mushaf/{p}",
            arguments = listOf(navArgument("p") { type = NavType.IntType })
        ) { e -> EcranMushaf(vm, coran, nav, e.arguments?.getInt("p") ?: 1) }
        composable("recherche") { EcranRecherche(vm, coran, nav) }
        composable(
            "carnet?onglet={onglet}",
            arguments = listOf(navArgument("onglet") { type = NavType.IntType; defaultValue = 0 })
        ) { e -> EcranCarnet(vm, coran, nav, e.arguments?.getInt("onglet") ?: 0) }
        composable("parametres") { EcranParametres(vm, coran, nav) }
        composable("audio") { EcranAudio(vm, coran, nav) }
        composable("hifz") { EcranHifz(vm, coran, nav) }
        composable("tajwid") { EcranTajwid(vm, coran, nav) }
        composable("tajwid/{id}", arguments = listOf(navArgument("id") { type = NavType.StringType })) { e ->
            EcranLecon(vm, coran, nav, e.arguments?.getString("id") ?: "")
        }
        composable(
            "hifz/seance/{s}/{de}/{a}/{type}",
            arguments = listOf(
                navArgument("s") { type = NavType.IntType }, navArgument("de") { type = NavType.IntType },
                navArgument("a") { type = NavType.IntType }, navArgument("type") { type = NavType.StringType },
            )
        ) { e ->
            val a = e.arguments
            EcranSeanceHifz(vm, coran, nav, a?.getInt("s") ?: 1, a?.getInt("de") ?: 1, a?.getInt("a") ?: 1, a?.getString("type") ?: "nouveau")
        }
    }
}
