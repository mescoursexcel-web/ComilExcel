package ne.cleanmasterpro.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import ne.cleanmasterpro.Interface
import ne.cleanmasterpro.ModeleVue
import ne.cleanmasterpro.core.Categorie
import ne.cleanmasterpro.data.Preferences
import ne.cleanmasterpro.data.Theme

@Composable
fun Parametres(ui: Interface, modele: ModeleVue) {
    val c = LocalContext.current
    val p = ui.preferences
    var vider by remember { mutableStateOf(false) }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { oui ->
        if (oui) modele.changer(modele.ui.value.preferences.copy(rappel = true))
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Carte {
            Text("Thème", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Theme.entries.forEach { t ->
                    FilterChip(p.theme == t, { modele.changer(p.copy(theme = t)) }, { Text(t.titre) })
                }
            }
        }
        Carte {
            Text("Un fichier est volumineux à partir de", fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(20, 50, 100, 500).forEach { mo ->
                    FilterChip(p.seuilMo == mo, { modele.changer(p.copy(seuilMo = mo)) }, { Text("$mo Mo") })
                }
            }
        }
        Carte {
            Text("Catégories à analyser", fontWeight = FontWeight.Bold)
            Categorie.entries.forEach { cat ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(cat in p.categories, { oui ->
                        modele.changer(p.copy(categories = if (oui) p.categories + cat else p.categories - cat))
                    })
                    Text(cat.titre)
                }
            }
        }
        Carte {
            Text("Rappel", fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(p.rappel, { oui ->
                    if (oui && Build.VERSION.SDK_INT >= 33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                    else modele.changer(p.copy(rappel = oui))
                })
                Text("Me rappeler chaque semaine de vérifier le stockage")
            }
        }
        Carte {
            Text("Autorisations", fontWeight = FontWeight.Bold)
            Text(if (ui.acces) "Accès aux fichiers : autorisé" else "Accès aux fichiers : non autorisé")
            OutlinedButton(onClick = {
                lancer(c, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${c.packageName}")))
            }) { Text("Gérer dans Android") }
        }
        Carte {
            Text("Données", fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = { vider = true }) { Text("Effacer l'historique") }
            OutlinedButton(onClick = { modele.changer(Preferences()) }) { Text("Réinitialiser les réglages") }
        }
        Carte {
            Text("Confidentialité", fontWeight = FontWeight.Bold)
            Text("Aucune connexion Internet, aucune publicité, aucune donnée envoyée. Version 2.0")
        }
    }

    if (vider) AlertDialog(
        onDismissRequest = { vider = false },
        title = { Text("Effacer l'historique ?") },
        confirmButton = { TextButton(onClick = { vider = false; modele.viderHistorique() }) { Text("Effacer") } },
        dismissButton = { TextButton(onClick = { vider = false }) { Text("Annuler") } }
    )
}
