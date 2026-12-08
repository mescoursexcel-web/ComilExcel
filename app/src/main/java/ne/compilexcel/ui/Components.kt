package ne.compilexcel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ne.compilexcel.engine.TypeConverter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

private val DATE_FMT = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.FRANCE)
fun formatDateTime(ms: Long?): String = if (ms == null) "—" else DATE_FMT.format(Date(ms))

fun formatSize(bytes: Long): String = when {
    bytes < 1024 -> "$bytes o"
    bytes < 1024 * 1024 -> "%.1f Ko".format(Locale.FRANCE, bytes / 1024.0)
    else -> "%.1f Mo".format(Locale.FRANCE, bytes / 1024.0 / 1024.0)
}

/** Fenêtre de confirmation obligatoire avant toute suppression. */
@Composable
fun ConfirmDialog(
    title: String, message: String, confirmLabel: String = "Supprimer", destructive: Boolean = true,
    onConfirm: () -> Unit, onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = {
            TextButton(onClick = { onConfirm(); onDismiss() }) {
                Text(confirmLabel, color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
fun TextInputDialog(title: String, initial: String, label: String, confirmLabel: String = "Valider", onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    // TextFieldValue : le curseur part en fin de texte et suit les déplacements ; le texte long passe à la ligne
    var value by remember { mutableStateOf(TextFieldValue(initial, selection = TextRange(initial.length))) }
    val focus = remember { FocusRequester() }
    val text = value.text.replace('\n', ' ')
    fun confirm() { if (text.isNotBlank()) { onConfirm(text.trim()); onDismiss() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = value, onValueChange = { value = it.copy(text = it.text.replace('\n', ' ')) }, label = { Text(label) },
                singleLine = false, minLines = 1, maxLines = 5,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { confirm() }),
                trailingIcon = {
                    if (value.text.isNotEmpty()) IconButton(onClick = { value = TextFieldValue("") }) { Icon(Icons.Default.Clear, contentDescription = "Effacer") }
                },
                supportingText = { Text("${text.length} caractères") },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        },
        confirmButton = { TextButton(onClick = { confirm() }, enabled = text.isNotBlank()) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
fun SearchField(query: String, onChange: (String) -> Unit, placeholder: String = "Rechercher…", modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = query, onValueChange = onChange, singleLine = true,
        placeholder = { Text(placeholder) },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Default.Clear, contentDescription = "Effacer") } },
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxWidth(),
    )
}

/** Liste de choix simple : bouton + menu. */
@Composable
fun <T> SelectBox(
    label: String, options: List<T>, selected: T?, optionLabel: (T) -> String, onSelect: (T) -> Unit,
    modifier: Modifier = Modifier, placeholder: String = "Choisir…",
) {
    var open by remember { mutableStateOf(false) }
    Column(modifier) {
        if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box {
            OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small) {
                Text(selected?.let(optionLabel) ?: placeholder, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                options.forEach { o ->
                    DropdownMenuItem(text = { Text(optionLabel(o)) }, onClick = { onSelect(o); open = false })
                }
            }
        }
    }
}

@Composable
fun StatCard(label: String, value: String, icon: ImageVector, modifier: Modifier = Modifier, accent: Color = MaterialTheme.colorScheme.primary) {
    Card(modifier = modifier, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(8.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
        }
    }
}

@Composable
fun EmptyState(icon: ImageVector, title: String, message: String, action: (@Composable () -> Unit)? = null) {
    Column(
        Modifier.fillMaxWidth().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.outline)
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(4.dp))
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (action != null) { Spacer(Modifier.height(16.dp)); action() }
    }
}

@Composable
fun Tag(text: String, container: Color, content: Color) {
    Text(
        text, style = MaterialTheme.typography.labelSmall, color = content,
        modifier = Modifier.background(container, MaterialTheme.shapes.small).padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** Clé de tri : nombres puis dates jj/mm/aaaa puis texte. */
private fun sortKey(s: String): Pair<Int, Double> {
    TypeConverter.parseNumber(s)?.let { return 0 to it }
    Regex("^(\\d{2})/(\\d{2})/(\\d{4})$").matchEntire(s)?.let { m -> return 1 to (m.groupValues[3] + m.groupValues[2] + m.groupValues[1]).toDouble() }
    return 2 to 0.0
}

private val rowComparator = Comparator<Pair<Int, String>> { a, b ->
    val ka = sortKey(a.second)
    val kb = sortKey(b.second)
    when {
        ka.first != kb.first -> ka.first.compareTo(kb.first)
        ka.first == 2 -> TypeConverter.key(a.second).compareTo(TypeConverter.key(b.second))
        else -> ka.second.compareTo(kb.second)
    }
}

/**
 * Tableau avec défilement horizontal et vertical, recherche et tri par colonne.
 * [onCellClick] reçoit l'index d'origine de la ligne et l'index de colonne.
 */
@Composable
fun DataTable(
    headers: List<String>, rows: List<List<String>>, modifier: Modifier = Modifier,
    onCellClick: ((row: Int, col: Int) -> Unit)? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var sortCol by rememberSaveable { mutableIntStateOf(-1) }
    var ascending by rememberSaveable { mutableStateOf(true) }
    val widths = remember(headers, rows) {
        headers.indices.map { i ->
            val longest = maxOf(headers[i].length, rows.asSequence().take(300).maxOfOrNull { it.getOrElse(i) { "" }.length } ?: 0)
            (longest.coerceIn(5, 30) * 8 + 28).dp
        }
    }
    val visible = remember(rows, query, sortCol, ascending) {
        val k = TypeConverter.key(query)
        var list = rows.withIndex().filter { (_, r) -> k.isEmpty() || r.any { TypeConverter.key(it).contains(k) } }
        if (sortCol >= 0) {
            list = list.sortedWith { a, b -> rowComparator.compare(a.index to a.value.getOrElse(sortCol) { "" }, b.index to b.value.getOrElse(sortCol) { "" }) }
            if (!ascending) list = list.reversed()
        }
        list
    }
    val hScroll = rememberScrollState()
    Column(modifier) {
        SearchField(query, { query = it }, "Rechercher dans le tableau", Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        Text(
            "${visible.size} ligne(s) sur ${rows.size} · touchez un en-tête pour trier",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
        )
        Row(Modifier.horizontalScroll(hScroll).background(MaterialTheme.colorScheme.primaryContainer)) {
            Text("#", Modifier.width(52.dp).padding(8.dp), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
            headers.forEachIndexed { i, h ->
                Row(
                    Modifier.width(widths[i]).clickable {
                        if (sortCol == i) ascending = !ascending else { sortCol = i; ascending = true }
                    }.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(h, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (sortCol == i) Icon(if (ascending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward, contentDescription = null, modifier = Modifier.size(14.dp))
                }
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(visible, key = { _, it -> it.index }) { pos, (index, row) ->
                Row(
                    Modifier.horizontalScroll(hScroll)
                        .background(if (pos % 2 == 0) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Text("${index + 1}", Modifier.width(52.dp).padding(8.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
                    headers.indices.forEach { c ->
                        val cellMod = Modifier.width(widths[c]).let { if (onCellClick != null) it.clickable { onCellClick(index, c) } else it }.padding(8.dp)
                        Text(row.getOrElse(c) { "" }, cellMod, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
        }
    }
}
