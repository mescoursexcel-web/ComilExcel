package ne.compilexcel.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ne.compilexcel.engine.Similarity
import ne.compilexcel.engine.TypeConverter

/**
 * Établissement non reconnu : l'associer à un établissement déjà dans la liste (il devient une abréviation)
 * ou l'ajouter comme nouvel établissement, avec son statut.
 * Par défaut, « Associer » est proposé si un nom de la liste ressemble nettement, sinon « Ajouter ».
 */
@Composable
fun UnknownEstablishmentDialog(
    value: String,
    canon: List<String>,
    onAssociate: (target: String) -> Unit,
    onAdd: (name: String, status: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val ranked = remember(value, canon) {
        val k = TypeConverter.compactKey(value)
        canon.map { it to Similarity.ratio(TypeConverter.compactKey(it), k) }.sortedByDescending { it.second }
    }
    val closest = ranked.firstOrNull()
    var associate by remember(value) { mutableStateOf(closest != null && closest.second >= 0.75) }
    var target by remember(value) { mutableStateOf(closest?.first) }
    var name by remember(value) { mutableStateOf(TypeConverter.properName(value)) }
    var status by remember(value) { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("« $value » non reconnu") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Cet établissement ne figure pas dans la liste. Que voulez-vous faire ?", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(8.dp))
                Choice(associate && canon.isNotEmpty(), "L'associer à un établissement de la liste", canon.isNotEmpty()) { associate = true }
                if (associate && canon.isNotEmpty()) Column(Modifier.padding(start = 40.dp, bottom = 6.dp)) {
                    SelectBox("", ranked.map { it.first }, target, { it }, { target = it })
                    Text("« $value » deviendra une autre écriture de cet établissement, reconnue dans toutes les compilations.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Choice(!associate || canon.isEmpty(), "L'ajouter comme nouvel établissement") { associate = false }
                if (!associate || canon.isEmpty()) Column(Modifier.padding(start = 40.dp)) {
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Nom officiel") }, modifier = Modifier.fillMaxWidth())
                    if (TypeConverter.compactKey(name) != TypeConverter.compactKey(value) && name.isNotBlank())
                        Text("« $value » sera gardé comme abréviation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(6.dp))
                    Text("Statut", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Public", "Privé", "").forEach { s ->
                            FilterChip(status == s, { status = s }, label = { Text(s.ifEmpty { "Non précisé" }) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            val ok = if (associate && canon.isNotEmpty()) target != null else name.isNotBlank()
            TextButton(enabled = ok, onClick = {
                if (associate && canon.isNotEmpty()) target?.let(onAssociate) else onAdd(name.trim(), status)
                onDismiss()
            }) { Text(if (associate && canon.isNotEmpty()) "Associer" else "Ajouter à la liste") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Annuler") } },
    )
}

@Composable
private fun Choice(selected: Boolean, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().selectable(selected = selected, enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = onClick, enabled = enabled)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}
