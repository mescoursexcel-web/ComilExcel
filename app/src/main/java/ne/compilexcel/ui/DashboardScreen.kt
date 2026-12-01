package ne.compilexcel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import ne.compilexcel.MainViewModel
import ne.compilexcel.data.DashboardStats
import ne.compilexcel.data.FileSource
import ne.compilexcel.goTab
import ne.compilexcel.repo

@Composable
fun DashboardScreen(mainVm: MainViewModel, nav: NavHostController) {
    val app = LocalContext.current.applicationContext as android.app.Application
    val stats by app.repo.stats.collectAsStateWithLifecycle(DashboardStats(0, 0, 0, 0, 0, 0, null))
    val importer = rememberImportLauncher(mainVm) { nav.goTab("files") }
    val importTemplate = rememberTemplateImportLauncher(mainVm, nav)
    var themeMenu by remember { mutableStateOf(false) }
    var newDocs by remember { mutableStateOf<List<ne.compilexcel.data.Repository.FolderDoc>>(emptyList()) }
    var showOthers by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { newDocs = runCatching { app.repo.scanFolders() }.getOrDefault(emptyList()) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        // En-tête
        Column(
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary).statusBarsPadding().padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("CompilExcel", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onPrimary)
                    Text("Compilation de fichiers Excel, hors ligne", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f))
                }
                Box {
                    IconButton(onClick = { themeMenu = true }) { Icon(Icons.Default.DarkMode, contentDescription = "Thème", tint = MaterialTheme.colorScheme.onPrimary) }
                    DropdownMenu(expanded = themeMenu, onDismissRequest = { themeMenu = false }) {
                        ThemeMode.entries.forEach { m ->
                            DropdownMenuItem(
                                text = { Text(m.label) },
                                leadingIcon = { if (mainVm.themeMode == m) Icon(Icons.Default.Check, null) },
                                onClick = { mainVm.setTheme(m); themeMenu = false },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Dernière compilation", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f))
            Text(formatDateTime(stats.lastCompilation), style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onPrimary)
        }

        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            val cards = listOf(
                Triple("Fichiers importés", stats.files.toString(), Icons.Default.Description),
                Triple("Modèles disponibles", stats.templates.toString(), Icons.Default.ViewColumn),
                Triple("Compilations effectuées", stats.compilations.toString(), Icons.Default.TableChart),
                Triple("Fichiers en attente", stats.pending.toString(), Icons.Default.HourglassTop),
                Triple("Lignes compilées", "%,d".format(stats.compiledRows).replace(',', ' '), Icons.Default.Numbers),
                Triple("Anomalies détectées", stats.anomalies.toString(), Icons.Default.ReportProblem),
            )
            cards.chunked(2).forEach { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { (l, v, i) ->
                        StatCard(l, v, i, Modifier.weight(1f), accent = if (i == Icons.Default.ReportProblem) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Nouveaux fichiers dans les dossiers surveillés : seuls ceux qui correspondent à un modèle sont proposés
            if (newDocs.isNotEmpty()) {
                val matching = newDocs.filter { it.template != null }
                val others = newDocs.filter { it.template == null }
                val shown = if (showOthers) newDocs else matching
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)) {
                    Column(Modifier.padding(14.dp)) {
                        val fg = MaterialTheme.colorScheme.onTertiaryContainer
                        Text(
                            if (matching.isEmpty()) "Aucun nouveau fichier ne correspond à vos modèles"
                            else "${matching.size} nouveau(x) fichier(s) à compiler",
                            style = MaterialTheme.typography.titleMedium, color = fg,
                        )
                        // Regroupés par modèle reconnu
                        shown.groupBy { it.template?.name ?: "Sans modèle correspondant" }.forEach { (tpl, docs) ->
                            Text(tpl, style = MaterialTheme.typography.labelLarge, color = fg, modifier = Modifier.padding(top = 6.dp))
                            docs.take(6).forEach { d ->
                                Text("• ${d.name}" + (if (d.template != null) " (${(d.score * 100).toInt()} % des colonnes)" else "") + " — ${d.folder.label}",
                                    style = MaterialTheme.typography.bodySmall, color = fg)
                            }
                            if (docs.size > 6) Text("• … et ${docs.size - 6} autre(s)", style = MaterialTheme.typography.bodySmall, color = fg)
                        }
                        if (others.isNotEmpty()) TextButton(onClick = { showOthers = !showOthers }) {
                            Text(if (showOthers) "Masquer les fichiers sans modèle" else "${others.size} autre(s) fichier(s) Excel sans modèle correspondant : afficher")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
                            Button(enabled = shown.any { it.template != null } || showOthers, onClick = {
                                val toImport = if (showOthers) newDocs else matching
                                mainVm.run("Importation des nouveaux fichiers…", { app.repo.importFolderDocs(toImport) }) { r ->
                                    mainVm.notify(r.summary()); newDocs = newDocs - toImport.toSet(); nav.goTab("files")
                                }
                            }) { Text(if (showOthers) "Tout importer" else "Importer") }
                            OutlinedButton(onClick = { mainVm.run("…", { app.repo.markSeen(shown) }) { newDocs = newDocs - shown.toSet() } }) { Text("Ignorer") }
                        }
                    }
                }
            }

            Text("Raccourcis", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp))
            Shortcut(Icons.Default.UploadFile, "Importer des fichiers Excel", "Mémoire interne, carte SD, Téléchargements, Drive…") { importer.start(null) }
            Shortcut(Icons.Default.Forum, "Récupérer les fichiers WhatsApp", "Ouvre le dossier des documents reçus sur WhatsApp") { importer.start(FileSource.WHATSAPP) }
            Shortcut(Icons.Default.AddBox, "Créer un modèle", "Définir les colonnes et leurs types") { nav.navigate("template/0") }
            Shortcut(Icons.Default.FileOpen, "Importer un modèle Excel", "Lire les en-têtes d'un fichier existant") { importTemplate() }
            Shortcut(Icons.Default.PlayCircle, "Compiler les fichiers", "${stats.pending} fichier(s) en attente") { nav.goTab("compile") }
            Shortcut(Icons.Default.TableChart, "Consulter les résultats", "Tableaux compilés, rapports d'anomalies, exports") { nav.goTab("results") }
            Shortcut(Icons.Default.School, "Établissements et suivi des envois", "Liste avec abréviations, import Excel, qui a envoyé, qui manque") { nav.navigate("establishments") }
            Shortcut(Icons.Default.History, "Historique des opérations", "Importations, compilations, exports, suppressions") { nav.navigate("history") }
            Shortcut(Icons.Default.Settings, "Paramètres", "Sauvegarde, dossiers surveillés, en-tête du PDF") { nav.navigate("settings") }
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun Shortcut(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    ElevatedCard(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(42.dp).background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium),
                contentAlignment = Alignment.Center,
            ) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}
