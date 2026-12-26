package ne.cleanmasterpro.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ne.cleanmasterpro.Interface
import ne.cleanmasterpro.ModeleVue
import ne.cleanmasterpro.core.Element
import ne.cleanmasterpro.core.Famille
import ne.cleanmasterpro.core.famille
import ne.cleanmasterpro.core.protege

private enum class Vue(val titre: String) { DOUBLONS("Doublons"), VIDEOS("Vidéos"), SIMILAIRES("Similaires"), CAPTURES("Captures"), RANGER("Ranger") }

private enum class Genre(val titre: String, val familles: Set<Famille>) {
    PHOTOS("Photos", setOf(Famille.IMAGES)),
    VIDEOS("Vidéos", setOf(Famille.VIDEOS)),
    DOCUMENTS("Documents", setOf(Famille.PDF, Famille.DOCUMENTS))
}

@Composable
fun Progression(ui: Interface, modele: ModeleVue) {
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        val a = ui.avancement
        val barre = Modifier.fillMaxWidth().padding(vertical = 16.dp).height(8.dp)
        if (a == null) LinearProgressIndicator(barre) else LinearProgressIndicator(progress = { a }, modifier = barre)
        Text(ui.message)
        OutlinedButton(onClick = modele::annuler) { Text(if (ui.suppression) "Arrêter" else "Annuler") }
    }
}

@Composable
private fun DemandeAnalyse(ui: Interface, modele: ModeleVue) {
    val demander = demandeurAcces(modele::actualiser)
    Carte {
        Text("Une analyse des fichiers est nécessaire.")
        Button(onClick = { if (ui.acces) modele.analyser(false) else demander() }) {
            Text(if (ui.acces) "Analyser" else "Autoriser l'accès aux fichiers")
        }
    }
}

@Composable
fun EcranMedias(ui: Interface, modele: ModeleVue) {
    var vue by rememberSaveable { mutableStateOf(Vue.DOUBLONS) }
    var genre by rememberSaveable { mutableStateOf(Genre.PHOTOS) }
    if (ui.enCours) {
        Progression(ui, modele)
        return
    }
    val r = ui.resultat
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Vue.entries.forEach { v -> FilterChip(vue == v, { vue = v }, { Text(v.titre) }) }
        }
        if (vue == Vue.RANGER) {
            Ranger(ui, modele)
            return
        }
        val captures = remember(r) {
            val limite = System.currentTimeMillis() - 90L * 86_400_000
            r?.familles?.get(Famille.IMAGES).orEmpty()
                .filter { "/screenshots/" in it.chemin.lowercase() && it.modifie < limite }
                .sortedBy { it.modifie }
        }
        val doublons = remember(r, genre) {
            r?.doublons.orEmpty().filter { g -> g.all { famille(it.nom) in genre.familles } }
        }
        val visibles: List<Element> = when (vue) {
            Vue.DOUBLONS -> doublons.flatten()
            Vue.VIDEOS -> r?.familles?.get(Famille.VIDEOS).orEmpty().take(200)
            Vue.CAPTURES -> captures
            else -> ui.similaires.orEmpty().flatten()
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (r == null) item { DemandeAnalyse(ui, modele) }
            else if (vue == Vue.DOUBLONS) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Genre.entries.forEach { g -> FilterChip(genre == g, { genre = g }, { Text(g.titre) }) }
                    }
                }
                item {
                    Carte {
                        if (!r.approfondie) {
                            Text("La recherche des doublons demande une analyse approfondie.")
                            Button(onClick = { modele.analyser(true) }) { Text("Lancer l'analyse approfondie") }
                        } else if (doublons.isEmpty()) {
                            Text("Aucun doublon dans « ${genre.titre} ». Vérifiez que la catégorie « Fichiers en double » est cochée dans les réglages.")
                        } else {
                            val copies = doublons.sumOf { it.size - 1 }
                            Text("${genre.titre} : ${doublons.size} fichier(s) ont des copies identiques, $copies copie(s) en trop (${taille(doublons.sumOf { g -> g.drop(1).sumOf { it.taille } })}).")
                            Button(onClick = { modele.cocherSaufUn(doublons) }) { Text("Tout sélectionner (garder une de chaque)") }
                            OutlinedButton(onClick = { modele.cocher(visibles.map { it.chemin }, false) }) { Text("Tout désélectionner") }
                        }
                    }
                }
                items(doublons, key = { it.first().chemin }) { groupe ->
                    Carte {
                        Text("${groupe.size} exemplaires identiques", fontWeight = FontWeight.Bold)
                        groupe.forEach { e ->
                            LigneFichier(e, e.chemin in ui.selection) { oui ->
                                val autres = groupe.count { it.chemin != e.chemin && it.chemin in ui.selection }
                                if (!oui || autres < groupe.size - 1) modele.cocher(listOf(e.chemin), oui)
                            }
                        }
                    }
                }
            } else if (vue == Vue.SIMILAIRES) {
                item {
                    Carte {
                        Text("Photos qui se ressemblent, sans être forcément identiques. Ouvrez-les avant de cocher.")
                        Button(onClick = modele::chercherSimilaires) { Text("Rechercher") }
                        ui.similaires?.let { groupes ->
                            Text("${groupes.size} groupe(s) trouvé(s)")
                            if (groupes.isNotEmpty()) OutlinedButton(onClick = { modele.cocherSaufUn(groupes) }) {
                                Text("Tout sélectionner (garder la plus lourde)")
                            }
                        }
                    }
                }
                items(ui.similaires.orEmpty(), key = { it.first().chemin }) { groupe ->
                    Carte {
                        Text("${groupe.size} photos proches", fontWeight = FontWeight.Bold)
                        groupe.forEach { e ->
                            LigneFichier(e, e.chemin in ui.selection) { oui ->
                                val autres = groupe.count { it.chemin != e.chemin && it.chemin in ui.selection }
                                if (!oui || autres < groupe.size - 1) modele.cocher(listOf(e.chemin), oui)
                            }
                        }
                    }
                }
            } else {
                item {
                    Text(
                        if (visibles.isEmpty()) "Rien à afficher."
                        else if (vue == Vue.VIDEOS) "Les plus lourdes en premier" else "Captures de plus de 90 jours"
                    )
                }
                items(visibles, key = { it.chemin }) { e ->
                    LigneFichier(e, e.chemin in ui.selection) { modele.cocher(listOf(e.chemin), it) }
                }
            }
        }
        if (r != null) BarreSuppression(ui, modele, remember(visibles) { visibles.map { it.chemin }.toSet() })
    }
}

@Composable
private fun Ranger(ui: Interface, modele: ModeleVue) {
    var confirmer by remember { mutableStateOf(false) }
    val demander = demandeurAcces(modele::actualiser)
    val plan = ui.plan

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Carte {
                Text("Ranger le dossier Download", fontWeight = FontWeight.Bold)
                Text("Les fichiers sont déplacés par type vers Pictures, Movies, Music et Documents. Rien n'est supprimé ni écrasé.")
                Button(onClick = { if (ui.acces) modele.preparerRangement() else demander() }) { Text("Voir la proposition") }
                if (ui.ranges.isNotEmpty()) {
                    Text("${ui.ranges.size} fichier(s) déplacé(s).")
                    OutlinedButton(onClick = modele::annulerRangement) { Text("Annuler le rangement") }
                }
                if (plan != null && plan.isEmpty()) Text("Aucun fichier à ranger.")
                if (!plan.isNullOrEmpty()) Button(onClick = { confirmer = true }) { Text("Ranger ${plan.size} fichier(s)") }
            }
        }
        items(plan.orEmpty(), key = { it.de }) { d ->
            Text("${d.de.substringAfterLast('/')}  →  ${d.vers.substringBeforeLast('/').substringAfter("/0/")}")
        }
    }

    if (confirmer) AlertDialog(
        onDismissRequest = { confirmer = false },
        title = { Text("Déplacer ces fichiers ?") },
        text = { Text("Vous pourrez annuler tant que l'application reste ouverte.") },
        confirmButton = { TextButton(onClick = { confirmer = false; modele.ranger() }) { Text("Ranger") } },
        dismissButton = { TextButton(onClick = { confirmer = false }) { Text("Annuler") } }
    )
}

@Composable
fun EcranMessageries(ui: Interface, modele: ModeleVue) {
    var source by rememberSaveable { mutableStateOf("whatsapp") }
    if (ui.enCours) {
        Progression(ui, modele)
        return
    }
    val r = ui.resultat
    val fichiers = remember(r, source) {
        r?.familles?.values?.flatten().orEmpty()
            .filter { source in it.chemin.lowercase() && !protege(it.chemin) }
            .sortedByDescending { it.taille }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("whatsapp" to "WhatsApp", "telegram" to "Telegram").forEach { (cle, nom) ->
                FilterChip(source == cle, { source = cle }, { Text(nom) })
            }
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(16.dp)) {
            if (r == null) item { DemandeAnalyse(ui, modele) }
            else item {
                Text("${fichiers.size} fichier(s) · ${taille(fichiers.sumOf { it.taille })}. Ce sont vos fichiers : rien n'est coché d'office. Les sauvegardes et les zones privées de l'application ne sont pas affichées.")
            }
            items(fichiers, key = { it.chemin }) { e ->
                LigneFichier(e, e.chemin in ui.selection) { modele.cocher(listOf(e.chemin), it) }
            }
        }
        if (r != null) BarreSuppression(ui, modele, remember(fichiers) { fichiers.map { it.chemin }.toSet() })
    }
}
