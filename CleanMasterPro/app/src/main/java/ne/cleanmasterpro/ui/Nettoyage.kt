package ne.cleanmasterpro.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ne.cleanmasterpro.Interface
import ne.cleanmasterpro.ModeleVue
import ne.cleanmasterpro.core.Categorie
import ne.cleanmasterpro.core.Element

@Composable
fun LigneFichier(e: Element, coche: Boolean, note: String = "", surCoche: (Boolean) -> Unit) {
    val c = LocalContext.current
    Row(
        Modifier.fillMaxWidth().clickable { if (!e.dossier) partager(c, e.chemin, true) }.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(coche, surCoche)
        Column(Modifier.weight(1f)) {
            Text(e.nom, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                e.chemin.removePrefix("/storage/emulated/0/").substringBeforeLast('/', ""),
                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                listOf(taille(e.taille), date(e.modifie), note).filter { it.isNotEmpty() }.joinToString(" · "),
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (!e.dossier) IconButton(onClick = { partager(c, e.chemin, false) }) {
            Icon(Icons.Rounded.Share, contentDescription = "Partager")
        }
    }
}

/** Barre de suppression avec confirmation obligatoire. */
@Composable
fun BarreSuppression(ui: Interface, modele: ModeleVue, limite: Set<String>? = null) {
    var confirmer by remember { mutableStateOf(false) }
    val choix = remember(ui.selection, ui.resultat, limite) { modele.selectionnes(limite) }
    val total = choix.sumOf { it.taille }
    BoutonPilule(
        "Nettoyer · ${choix.size} élément(s) · ${taille(total)}",
        { confirmer = true },
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).height(56.dp),
        choix.isNotEmpty()
    )

    if (confirmer) AlertDialog(
        onDismissRequest = { confirmer = false },
        title = { Text("Supprimer définitivement ?") },
        text = {
            Text("${choix.size} élément(s), ${taille(total)}.\nCette suppression ne peut pas être annulée.")
        },
        confirmButton = {
            TextButton(onClick = { confirmer = false; modele.supprimer(limite) }) { Text("Supprimer") }
        },
        dismissButton = { TextButton(onClick = { confirmer = false }) { Text("Annuler") } }
    )
}

@Composable
fun Nettoyage(ui: Interface, modele: ModeleVue) {
    val demander = demandeurAcces(modele::actualiser)
    val caches = outilCaches(modele::actualiser)
    var ouverte by remember { mutableStateOf<Categorie?>(null) }
    val r = ui.resultat

    if (ui.enCours) {
        Progression(ui, modele)
        return
    }

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (r == null) {
                item {
                    Carte {
                        Text("Aucune analyse en mémoire", fontWeight = FontWeight.Bold)
                        Text("Rapide : fichiers inutiles, anciens et volumineux.\nApprofondie : ajoute la recherche des doublons.")
                        if (ui.acces) {
                            Button(onClick = { modele.analyser(false) }) { Text("Analyse rapide") }
                            Button(onClick = { modele.analyser(true) }) { Text("Analyse approfondie") }
                        } else Button(onClick = demander) { Text("Autoriser l'accès aux fichiers") }
                    }
                }
            } else {
                item {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Voici ce qui a été trouvé", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("Récupérable")
                        Text(
                            taille(r.recuperable), fontSize = 34.sp, fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val coches = remember(ui.selection, r) { modele.selectionnes().sumOf { it.taille } }
                        Text(
                            "Total sélectionné : ${taille(coches)}",
                            modifier = Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            fontSize = 13.sp
                        )
                        Text("${r.nombreFichiers} fichiers examinés", fontSize = 12.sp)
                        if (r.parCategorie.isEmpty()) Text("Rien à nettoyer dans les catégories choisies.")
                        TextButton(onClick = { modele.analyser(r.approfondie) }) { Text("Relancer l'analyse") }
                    }
                }
                Categorie.entries.forEach { cat ->
                    val elements = r.parCategorie[cat] ?: return@forEach
                    item(key = cat.name) {
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer)
                                .clickable { ouverte = if (ouverte == cat) null else cat }
                                .padding(horizontal = 4.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Les doublons et fichiers personnels se cochent un par un.
                            if (cat.sur) Checkbox(
                                elements.all { it.chemin in ui.selection },
                                { modele.cocher(elements.map { it.chemin }, it) }
                            ) else Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(cat.titre, fontWeight = FontWeight.Bold)
                                Text("${elements.size} élément(s)", fontSize = 12.sp)
                                if (ouverte == cat) Text(cat.explication, fontSize = 12.sp)
                            }
                            Text(taille(elements.sumOf { it.taille }), fontWeight = FontWeight.Bold)
                            Icon(if (ouverte == cat) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, "Détails")
                        }
                    }
                    if (cat == Categorie.DOUBLONS) item(key = "toutesCopies") {
                        Button(onClick = { modele.cocherSaufUn(r.doublons) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Cocher toutes les copies, garder une de chaque")
                        }
                    }
                    if (ouverte == cat) {
                        if (cat == Categorie.DOUBLONS) {
                            r.doublons.forEachIndexed { i, groupe ->
                                item(key = "groupe$i") {
                                    Carte {
                                        Text("Groupe ${i + 1} : ${groupe.size} copies identiques", fontWeight = FontWeight.Bold)
                                        groupe.forEachIndexed { j, e ->
                                            LigneFichier(e, e.chemin in ui.selection, if (j == 0) "à conserver (la plus ancienne)" else "") { oui ->
                                                // Impossible de cocher toutes les copies d'un groupe.
                                                val autres = groupe.count { it.chemin != e.chemin && it.chemin in ui.selection }
                                                if (!oui || autres < groupe.size - 1) modele.cocher(listOf(e.chemin), oui)
                                            }
                                        }
                                        TextButton(onClick = {
                                            modele.cocher(listOf(groupe[0].chemin), false)
                                            modele.cocher(groupe.drop(1).map { it.chemin }, true)
                                        }) { Text("Cocher les copies, garder la première") }
                                    }
                                }
                            }
                        } else {
                            items(elements, key = { cat.name + it.chemin }) { e ->
                                LigneFichier(e, e.chemin in ui.selection) { modele.cocher(listOf(e.chemin), it) }
                            }
                        }
                    }
                }
            }
            item {
                Carte {
                    Text("Caches des applications", fontWeight = FontWeight.Bold)
                    Text("Android interdit à une application de lire ou vider le cache des autres. Vous pouvez le demander à Android, qui affichera sa propre confirmation.")
                    OutlinedButton(onClick = caches, enabled = ui.acces) { Text("Ouvrir l'outil Android") }
                }
            }
        }
        if (r != null) BarreSuppression(ui, modele)
    }
}
