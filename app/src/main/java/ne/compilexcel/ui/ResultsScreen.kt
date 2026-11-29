package ne.compilexcel.ui

import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import ne.compilexcel.MainViewModel
import ne.compilexcel.data.CompilationEntity
import ne.compilexcel.data.Repository
import ne.compilexcel.data.ViewTable
import ne.compilexcel.engine.TypeConverter
import ne.compilexcel.repo

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResultsScreen(mainVm: MainViewModel, nav: NavHostController) {
    val app = LocalContext.current.applicationContext as Application
    val list by app.repo.compilations.collectAsStateWithLifecycle(emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<CompilationEntity?>(null) }
    val visible = list.filter { query.isBlank() || TypeConverter.key(it.name + " " + it.templateName).contains(TypeConverter.key(query)) }

    Scaffold(topBar = { TopAppBar(title = { Text("Résultats") }) }, contentWindowInsets = WindowInsets(0)) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            SearchField(query, { query = it }, "Rechercher une compilation", Modifier.padding(horizontal = 16.dp))
            if (visible.isEmpty()) EmptyState(Icons.Default.TableChart, "Aucune compilation", "Les compilations enregistrées apparaîtront ici.")
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(visible, key = { it.id }) { c ->
                    Card(onClick = { nav.navigate("result/${c.id}") }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(c.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Modèle : ${c.templateName} · version ${c.version}" + if (c.label.isNotBlank() && c.version > 1) " (${c.label})" else "", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${c.fileCount} fichier(s) · ${c.rowCount} ligne(s) · ${c.duplicateCount} doublon(s) · ${c.anomalyCount} anomalie(s)",
                                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(formatDateTime(c.createdAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline)
                            }
                            IconButton(onClick = { toDelete = c }) { Icon(Icons.Default.Delete, "Supprimer") }
                        }
                    }
                }
            }
        }
    }
    toDelete?.let { c ->
        ConfirmDialog("Supprimer « ${c.name} » ?", "Le tableau compilé, son rapport d'anomalies et toutes ses versions seront supprimés de l'application. Les fichiers sources ne sont pas touchés.",
            onConfirm = { mainVm.run("Suppression…", { app.repo.deleteCompilation(c) }) { mainVm.notify("Compilation supprimée") } },
            onDismiss = { toDelete = null })
    }
}

