package ne.compilexcel.ui

import android.Manifest
import android.app.Application
import android.content.Intent
import android.os.Build
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import ne.compilexcel.MainViewModel
import ne.compilexcel.data.*
import ne.compilexcel.engine.ExamYear
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import ne.compilexcel.engine.TypeConverter
import ne.compilexcel.repo
import java.text.SimpleDateFormat
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackScaffold(title: String, nav: NavHostController, actions: @Composable RowScope.() -> Unit = {}, fab: @Composable () -> Unit = {}, content: @Composable (PaddingValues) -> Unit) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Retour") } },
                actions = actions,
            )
        },
        floatingActionButton = fab,
        contentWindowInsets = WindowInsets(0),
        content = content,
    )
}

// ============================================================================ Établissements
@Composable
fun EstablishmentsScreen(mainVm: MainViewModel, nav: NavHostController) {
    val app = LocalContext.current.applicationContext as Application
    val repo = app.repo
    val list by repo.establishments.collectAsStateWithLifecycle(emptyList())
    var query by rememberSaveable { mutableStateOf("") }
    var editing by remember { mutableStateOf<EstablishmentEntity?>(null) }
    var toDelete by remember { mutableStateOf<EstablishmentEntity?>(null) }
    var preview by remember { mutableStateOf<List<Repository.EstablishmentImport>?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) mainVm.run("Lecture de la liste…", { repo.readEstablishmentFile(uri) }) { l ->
            if (l.isEmpty()) mainVm.notify("Aucun établissement trouvé dans ce fichier") else preview = l
        }
    }
    var statusFilter by remember { mutableStateOf<String?>(null) }
    val k = TypeConverter.key(query)
    val visible = list.filter { (k.isEmpty() || TypeConverter.key(it.name + " " + it.aliases).contains(k)) && (statusFilter == null || it.status == statusFilter) }

    BackScaffold(
        "Établissements (${list.size})", nav,
        actions = { TextButton(onClick = { picker.launch(EXCEL_MIME) }) { Icon(Icons.Default.FileOpen, null); Spacer(Modifier.width(4.dp)); Text("Importer") } },
        fab = { ExtendedFloatingActionButton(onClick = { editing = EstablishmentEntity(name = "") }, icon = { Icon(Icons.Default.Add, null) }, text = { Text("Ajouter") }) },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                Text(
                    "Chaque établissement a un statut (Public ou Privé) et peut avoir des abréviations : « CES Diori Hamani » = « CES DH, Diori Hamani ». " +
                        "Dans un modèle, cochez « Utiliser la liste des établissements » sur la colonne Établissement : les abréviations seront remplacées par le nom complet. " +
                        "Le suivi des envois se trouve dans chaque résultat.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                SearchField(query, { query = it }, "Rechercher un établissement")
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(statusFilter == null, { statusFilter = null }, label = { Text("Tous (${list.size})") })
                    STATUSES.forEach { st -> FilterChip(statusFilter == st, { statusFilter = if (statusFilter == st) null else st }, label = { Text("$st (${list.count { it.status == st }})") }) }
                }
            }
            if (visible.isEmpty()) item {
                EmptyState(Icons.Default.School, if (list.isEmpty()) "Aucun établissement" else "Aucun résultat",
                    if (list.isEmpty()) "Ajoutez-les un par un, ou importez un fichier Excel contenant la liste : colonne du nom, et si elles existent, colonnes « Abréviation » (ou « Sigle ») et « Statut » (Public / Privé)." else "")
            }
            items(visible, key = { it.id }) { e ->
                Card(onClick = { editing = e }, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(e.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f, fill = false))
                                Spacer(Modifier.width(6.dp))
                                if (e.status.isNotBlank()) Tag(e.status,
                                    if (e.status == "Privé") MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.primaryContainer,
                                    if (e.status == "Privé") MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onPrimaryContainer)
                                else Tag("Statut ?", MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (e.aliases.isNotBlank()) Text("Aussi écrit : ${e.aliases}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { toDelete = e }) { Icon(Icons.Default.Delete, "Supprimer") }
                    }
                }
            }
        }
    }

    editing?.let { e ->
        var name by remember(e.id) { mutableStateOf(e.name) }
        var aliases by remember(e.id) { mutableStateOf(e.aliases) }
        var status by remember(e.id) { mutableStateOf(e.status) }
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text(if (e.id == 0L) "Nouvel établissement" else "Modifier l'établissement") },
            text = {
                Column {
                    OutlinedTextField(name, { name = it }, label = { Text("Nom complet") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(aliases, { aliases = it }, label = { Text("Abréviations et autres écritures") }, supportingText = { Text("Séparées par des virgules : CES DH, Diori Hamani") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("Statut", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        STATUSES.forEach { st -> FilterChip(status == st, { status = if (status == st) "" else st }, label = { Text(st) }) }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = name.isNotBlank(), onClick = {
                    val dup = list.any { it.id != e.id && TypeConverter.compactKey(it.name) == TypeConverter.compactKey(name) }
                    if (dup) mainVm.notify("Cet établissement existe déjà")
                    else { mainVm.run("Enregistrement…", { repo.saveEstablishment(e.copy(name = name, aliases = aliases, status = status)) }); editing = null }
                }) { Text("Enregistrer") }
            },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Annuler") } },
        )
    }
    toDelete?.let { e ->
        ConfirmDialog("Supprimer « ${e.name} » ?", "Il ne sera plus reconnu ni suivi. Les compilations déjà faites ne changent pas.",
            onConfirm = { mainVm.run("Suppression…", { repo.deleteEstablishments(listOf(e.id)) }) }, onDismiss = { toDelete = null })
    }
    preview?.let { l ->
        val newOnes = l.count { !it.exists }
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text("Importer ${l.size} établissement(s) ?") },
            text = {
                Column {
                    Text("$newOnes nouveau(x), ${l.size - newOnes} déjà dans la liste (leurs abréviations et statut seront complétés).", style = MaterialTheme.typography.bodyMedium)
                    val withStatus = l.count { it.status.isNotBlank() }
                    Text(if (withStatus > 0) "Statut lu pour $withStatus établissement(s) : ${l.count { it.status == "Public" }} public(s), ${l.count { it.status == "Privé" }} privé(s)."
                        else "Aucune colonne « Statut » (Public / Privé) trouvée : vous pourrez le renseigner ensuite.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    l.take(12).forEach { Text("• ${it.name}" + (if (it.aliases.isNotBlank()) " (${it.aliases})" else "") + (if (it.status.isNotBlank()) " · ${it.status}" else "") + (if (it.exists) " — déjà présent" else ""), style = MaterialTheme.typography.bodySmall) }
                    if (l.size > 12) Text("• … et ${l.size - 12} autre(s)", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { mainVm.run("Importation…", { repo.addEstablishments(l) }) { n -> mainVm.notify("$n établissement(s) ajouté(s)") }; preview = null }) { Text("Importer") } },
            dismissButton = { TextButton(onClick = { preview = null }) { Text("Annuler") } },
        )
    }
}

private val STATUSES = listOf("Public", "Privé")

// ============================================================================ Historique
@Composable
fun HistoryScreen(nav: NavHostController) {
    val app = LocalContext.current.applicationContext as Application
    val items by app.repo.history.collectAsStateWithLifecycle(emptyList())
    var confirmClear by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackScaffold("Historique", nav, actions = {
        if (items.isNotEmpty()) TextButton(onClick = { confirmClear = true }) { Text("Effacer") }
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (items.isEmpty()) item { EmptyState(Icons.Default.History, "Aucune opération", "Les importations, compilations, exports et suppressions apparaîtront ici.") }
            items(items, key = { it.id }) { h ->
                ListItem(
                    headlineContent = { Text(h.action, fontWeight = FontWeight.SemiBold) },
                    supportingContent = { Text(h.detail, maxLines = 3, overflow = TextOverflow.Ellipsis) },
                    trailingContent = { Text(formatDateTime(h.at), style = MaterialTheme.typography.labelSmall) },
                )
                HorizontalDivider()
            }
        }
    }
    if (confirmClear) ConfirmDialog("Effacer l'historique ?", "La liste des opérations sera vidée. Vos fichiers, modèles et compilations ne sont pas touchés.",
        confirmLabel = "Effacer", onConfirm = { scope.launch { app.repo.clearHistory() } }, onDismiss = { confirmClear = false })
}

// ============================================================================ Paramètres
private val WHATSAPP_TREE = DocumentsContract.buildDocumentUri(
    "com.android.externalstorage.documents", "primary:Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents",
)

@Composable
fun SettingsScreen(mainVm: MainViewModel, nav: NavHostController) {
    val context = LocalContext.current
    val app = context.applicationContext as Application
    val repo = app.repo
    val folders by repo.folders.collectAsStateWithLifecycle(emptyList())
    var pdf by remember { mutableStateOf(repo.pdfSettings()) }
    var yearText by remember { mutableStateOf(repo.examYear()?.toString() ?: "") }
    var missTitle by remember { mutableStateOf(repo.missingSignerTitle()) }
    var missName by remember { mutableStateOf(repo.missingSignerName()) }
    var confirmRestore by remember { mutableStateOf<android.net.Uri?>(null) }
    var addFolder by remember { mutableStateOf(false) }
    var folderSource by remember { mutableStateOf(FileSource.WHATSAPP) }
    var folderTemplate by remember { mutableStateOf<Long?>(null) }
    var folderSince by remember { mutableLongStateOf(0L) }
    var editFolder by remember { mutableStateOf<WatchedFolder?>(null) }
    val templates by repo.templates.collectAsStateWithLifecycle(emptyList())
    var found by remember { mutableStateOf<List<Repository.FolderDoc>?>(null) }

    val backupSaver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) mainVm.run("Création de la sauvegarde…", { Backup.create(context, repo, uri) }) { mainVm.notify("Sauvegarde créée") }
    }
    val backupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) confirmRestore = uri }
    val notifPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val label = DocumentsContract.getTreeDocumentId(uri).substringAfterLast('/').substringAfterLast(':').ifBlank { folderSource.label }
            mainVm.run("Ajout du dossier…", { repo.addFolder(uri, label, folderSource, folderTemplate, folderSince) }) {
                mainVm.notify("Dossier « $label » surveillé")
                if (Build.VERSION.SDK_INT >= 33) notifPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    BackScaffold("Paramètres", nav) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // ---- Dossiers surveillés
            item { Text("Dossiers surveillés", style = MaterialTheme.typography.titleMedium) }
            item {
                Text("L'application vérifie ces dossiers toutes les heures et à chaque ouverture, et vous signale les nouveaux fichiers Excel. Rien n'est importé sans votre accord.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(folders, key = { it.id }) { f ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                    Row(Modifier.padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(f.label + if (f.favorite) "  ★" else "", style = MaterialTheme.typography.titleSmall)
                            Text("Provenance : ${FileSource.of(f.source).label}", style = MaterialTheme.typography.bodySmall)
                            Text("Modèle : " + (templates.firstOrNull { it.id == f.templateId }?.name ?: "tous les modèles") +
                                " · " + (if (f.sinceMillis > 0) "fichiers depuis le ${formatDay(f.sinceMillis)}" else "toutes les dates"),
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { editFolder = f }) { Icon(Icons.Default.Edit, "Modèle et date") }
                        IconButton(onClick = { mainVm.run("…", { repo.updateFolder(f.copy(favorite = !f.favorite)) }) }) {
                            Icon(if (f.favorite) Icons.Default.Star else Icons.Default.StarBorder, "Dossier favori")
                        }
                        IconButton(onClick = { mainVm.run("…", { repo.removeFolder(f) }) { mainVm.notify("Dossier retiré") } }) { Icon(Icons.Default.Delete, "Retirer") }
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { addFolder = true }, modifier = Modifier.weight(1f)) { Text("Ajouter un dossier") }
                    OutlinedButton(onClick = { mainVm.run("Vérification des dossiers…", { repo.scanFolders() }) { l -> if (l.isEmpty()) mainVm.notify("Aucun nouveau fichier") else found = l } },
                        enabled = folders.isNotEmpty(), modifier = Modifier.weight(1f)) { Text("Vérifier maintenant") }
                }
            }

            // ---- Examen
            item { HorizontalDivider(); Spacer(Modifier.height(4.dp)); Text("Examen", style = MaterialTheme.typography.titleMedium) }
            item {
                Text("L'année de l'examen remplace l'année écrite dans le nom des compilations (ex. « BEPC 2026 » devient « BEPC 2027 ») dans la liste des manquants envoyée par WhatsApp, le titre du PDF et le nom des fichiers exportés. Laissez vide pour garder les noms tels quels.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                val bad = yearText.isNotBlank() && ExamYear.parse(yearText) == null
                OutlinedTextField(yearText, { yearText = it.filter(Char::isDigit).take(4) }, label = { Text("Année de l'examen (ex. 2027)") }, singleLine = true,
                    isError = bad, supportingText = if (bad) { { Text("Année entre 2000 et 2100") } } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
                Button(onClick = {
                    val y = ExamYear.parse(yearText)
                    repo.saveExamYear(y)
                    mainVm.notify(if (y == null) "Année de l'examen retirée" else "Année de l'examen : $y")
                }, enabled = !bad) { Text("Enregistrer l'année") }
            }
            item {
                Text("Signataire du PDF des établissements qui n'ont pas encore envoyé leur liste (onglet « Suivi des envois »).",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(missTitle, { missTitle = it }, label = { Text("Titre du signataire") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(missName, { missName = it }, label = { Text("Nom du signataire (facultatif)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(onClick = { repo.saveMissingSigner(missTitle, missName); mainVm.notify("Signataire enregistré") }, enabled = missTitle.isNotBlank()) { Text("Enregistrer le signataire") }
            }

            // ---- PDF
            item { HorizontalDivider(); Spacer(Modifier.height(4.dp)); Text("En-tête et signature du PDF", style = MaterialTheme.typography.titleMedium) }
            item {
                OutlinedTextField(pdf.letterhead, { pdf = pdf.copy(letterhead = it) }, label = { Text("En-tête officiel (une ligne par niveau)") }, minLines = 4, modifier = Modifier.fillMaxWidth())
            }
            item { OutlinedTextField(pdf.city, { pdf = pdf.copy(city = it) }, label = { Text("Ville (« Fait à … le … »)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
            item { OutlinedTextField(pdf.signerTitle, { pdf = pdf.copy(signerTitle = it) }, label = { Text("Titre du signataire") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
            item { OutlinedTextField(pdf.signerName, { pdf = pdf.copy(signerName = it) }, label = { Text("Nom du signataire (facultatif)") }, singleLine = true, modifier = Modifier.fillMaxWidth()) }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Page en format paysage", Modifier.weight(1f))
                    Switch(pdf.landscape, { pdf = pdf.copy(landscape = it) })
                }
                Button(onClick = { repo.savePdfSettings(pdf); mainVm.notify("Réglages du PDF enregistrés") }) { Text("Enregistrer les réglages du PDF") }
            }

            // ---- Sauvegarde
            item { HorizontalDivider(); Spacer(Modifier.height(4.dp)); Text("Sauvegarde et restauration", style = MaterialTheme.typography.titleMedium) }
            item {
                Text("La sauvegarde contient tout : fichiers importés, modèles, correspondances, compilations et leurs versions, établissements, historique et réglages. Elle se restaure sur ce téléphone ou sur un autre.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { backupSaver.launch("CompilExcel-sauvegarde-" + SimpleDateFormat("yyyy-MM-dd", Locale.FRANCE).format(Date()) + ".zip") }, modifier = Modifier.weight(1f)) { Text("Créer une sauvegarde") }
                    OutlinedButton(onClick = { backupPicker.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed")) }, modifier = Modifier.weight(1f)) { Text("Restaurer") }
                }
            }

            // ---- Apparence
            item { HorizontalDivider(); Spacer(Modifier.height(4.dp)); Text("Apparence", style = MaterialTheme.typography.titleMedium) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ThemeMode.entries.forEach { m -> FilterChip(mainVm.themeMode == m, { mainVm.setTheme(m) }, label = { Text(m.label) }) }
                }
                Spacer(Modifier.height(40.dp))
            }
        }
    }

    if (addFolder) FolderSettingsDialog(
        title = "Surveiller un dossier", templates = templates,
        source = folderSource, templateId = folderTemplate, since = folderSince,
        help = if (folderSource == FileSource.WHATSAPP) "Le sélecteur s'ouvrira sur « WhatsApp Documents » : appuyez sur « Utiliser ce dossier » puis « Autoriser »."
            else "Choisissez le dossier puis appuyez sur « Utiliser ce dossier » et « Autoriser ».",
        confirmLabel = "Choisir le dossier",
        onConfirm = { src, tpl, since ->
            folderSource = src; folderTemplate = tpl; folderSince = since; addFolder = false
            treePicker.launch(if (src == FileSource.WHATSAPP) WHATSAPP_TREE else null)
        },
        onDismiss = { addFolder = false },
    )
    editFolder?.let { f ->
        FolderSettingsDialog(
            title = "Dossier « ${f.label} »", templates = templates,
            source = FileSource.of(f.source), templateId = f.templateId, since = f.sinceMillis,
            help = "Les fichiers déjà proposés ne le seront plus ; les réglages s'appliquent aux prochaines vérifications.",
            confirmLabel = "Enregistrer",
            onConfirm = { src, tpl, since ->
                editFolder = null
                mainVm.run("Enregistrement…", { repo.updateFolder(f.copy(source = src.name, templateId = tpl, sinceMillis = since)) }) { mainVm.notify("Réglages du dossier enregistrés") }
            },
            onDismiss = { editFolder = null },
        )
    }

    found?.let { docs ->
        AlertDialog(
            onDismissRequest = { found = null },
            title = { Text("${docs.count { it.template != null }} fichier(s) correspondant à vos modèles") },
            text = {
                Column {
                    docs.filter { it.template != null }.take(10).forEach { Text("• ${it.name} → ${it.template!!.name}", style = MaterialTheme.typography.bodySmall) }
                    val others = docs.count { it.template == null }
                    if (others > 0) Text("$others autre(s) fichier(s) Excel ne correspondent à aucun modèle : ils ne seront pas importés.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                }
            },
            confirmButton = {
                TextButton(enabled = docs.any { it.template != null }, onClick = {
                    found = null; mainVm.run("Importation…", { repo.importFolderDocs(docs.filter { it.template != null }) }) { r -> mainVm.notify(r.summary()) }
                }) { Text("Importer") }
            },
            dismissButton = { TextButton(onClick = { found = null }) { Text("Fermer") } },
        )
    }

    confirmRestore?.let { uri ->
        ConfirmDialog(
            "Restaurer cette sauvegarde ?",
            "Toutes les données actuelles de l'application seront remplacées par celles de la sauvegarde. L'application redémarrera ensuite.",
            confirmLabel = "Restaurer",
            onConfirm = {
                mainVm.run("Restauration en cours…", { Backup.restore(context, repo, uri) }) {
                    val restart = context.packageManager.getLaunchIntentForPackage(context.packageName)?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    if (restart != null) context.startActivity(restart)
                    Runtime.getRuntime().exit(0)
                }
            },
            onDismiss = { confirmRestore = null },
        )
    }
}


fun formatDay(ms: Long): String = SimpleDateFormat("dd/MM/yyyy", Locale.FRANCE).format(Date(ms))

/** Provenance, modèle attendu et date de départ d'un dossier surveillé. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderSettingsDialog(
    title: String, templates: List<TemplateEntity>, source: FileSource, templateId: Long?, since: Long,
    help: String, confirmLabel: String, onConfirm: (FileSource, Long?, Long) -> Unit, onDismiss: () -> Unit,
) {
    var src by remember { mutableStateOf(source) }
    var tpl by remember { mutableStateOf(templateId) }
    var from by remember { mutableLongStateOf(since) }
    var pickDate by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SelectBox("Provenance des fichiers", FileSource.entries, src, { it.label }, { src = it })
                Spacer(Modifier.height(8.dp))
                SelectBox("Modèle attendu", listOf<Long?>(null) + templates.map { it.id }, tpl,
                    { id -> if (id == null) "Tous les modèles" else templates.firstOrNull { it.id == id }?.name ?: "Modèle supprimé" }, { tpl = it },
                    placeholder = "Tous les modèles")
                Text(if (tpl == null) "Les fichiers correspondant à n'importe lequel de vos modèles sont proposés."
                    else "Seuls les fichiers correspondant à ce modèle sont proposés.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Text("Importer les fichiers à partir du", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = { pickDate = true }, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.CalendarMonth, null); Spacer(Modifier.width(6.dp))
                        Text(if (from > 0) formatDay(from) else "Toutes les dates")
                    }
                    if (from > 0) TextButton(onClick = { from = 0 }) { Text("Effacer") }
                }
                Text("Date de réception ou de dernière modification du fichier.", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Text(help, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(src, tpl, from) }) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
    if (pickDate) {
        // Le sélecteur travaille en UTC : on le convertit en début de journée locale
        val zone = java.time.ZoneId.systemDefault()
        val initial = if (from > 0) java.time.Instant.ofEpochMilli(from).atZone(zone).toLocalDate() else java.time.LocalDate.now()
        val state = rememberDatePickerState(initialSelectedDateMillis = initial.atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli())
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { utc ->
                        val day = java.time.Instant.ofEpochMilli(utc).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                        from = day.atStartOfDay(zone).toInstant().toEpochMilli()
                    }
                    pickDate = false
                }) { Text("Valider") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Annuler") } },
        ) { DatePicker(state = state) }
    }
}
