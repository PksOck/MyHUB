package si.jan.apphub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import si.jan.apphub.model.AppEnvironment
import si.jan.apphub.model.HostType
import si.jan.apphub.model.HubApp

@Composable
fun AppEditorDialog(
    initialApp: HubApp?,
    onDismiss: () -> Unit,
    onSave: (HubApp) -> Unit
) {
    var name by remember { mutableStateOf(initialApp?.name.orEmpty()) }
    var url by remember { mutableStateOf(initialApp?.url.orEmpty()) }
    var hostType by remember { mutableStateOf(initialApp?.hostType ?: HostType.TRUENAS) }
    var environment by remember { mutableStateOf(initialApp?.environment ?: AppEnvironment.PROD) }
    var iconKey by remember { mutableStateOf(initialApp?.iconKey ?: "globe") }
    var colorHex by remember { mutableStateOf(initialApp?.colorHex ?: "#38BDF8") }
    var note by remember { mutableStateOf(initialApp?.note.orEmpty()) }
    var openExternal by remember { mutableStateOf(initialApp?.openExternalBrowser ?: false) }

    val canSave = name.isNotBlank() && url.isNotBlank()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialApp == null) "Dodaj aplikacijo" else "Uredi aplikacijo",
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Ime aplikacije") },
                    placeholder = { Text("npr. WareHub") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL (MagicDNS ali Web)") },
                    placeholder = { Text("http://truenas:8082 ali https://...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Quick URL prefix helpers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SuggestionChip(
                        onClick = {
                            url = "http://pc:"
                            hostType = HostType.PC
                        },
                        label = { Text("http://pc:") }
                    )
                    SuggestionChip(
                        onClick = {
                            url = "http://truenas:"
                            hostType = HostType.TRUENAS
                        },
                        label = { Text("http://truenas:") }
                    )
                    SuggestionChip(
                        onClick = {
                            url = "https://"
                            hostType = HostType.WEB
                        },
                        label = { Text("https://") }
                    )
                }

                // Host selector
                Text("Gostovanje", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HostType.entries.forEach { option ->
                        FilterChip(
                            selected = hostType == option,
                            onClick = { hostType = option },
                            label = { Text(option.label) }
                        )
                    }
                }

                // Environment badge selector
                Text("Oznaka okolja", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = environment == AppEnvironment.PROD,
                        onClick = { environment = AppEnvironment.PROD },
                        label = { Text("PROD") }
                    )
                    FilterChip(
                        selected = environment == AppEnvironment.DEV,
                        onClick = { environment = AppEnvironment.DEV },
                        label = { Text("DEV") }
                    )
                    FilterChip(
                        selected = environment == AppEnvironment.NONE,
                        onClick = { environment = AppEnvironment.NONE },
                        label = { Text("Brez") }
                    )
                }

                // Color picker
                Text("Barva", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HubIcons.swatches.forEach { hex ->
                        val c = HubIcons.parseComposeColor(hex)
                        val selected = colorHex.equals(hex, ignoreCase = true)
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(c)
                                .then(
                                    if (selected) Modifier.border(3.dp, Color.White, CircleShape)
                                    else Modifier
                                )
                                .clickable { colorHex = hex }
                        )
                    }
                }

                // Icon picker
                Text("Ikona", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HubIcons.all.forEach { opt ->
                        val selected = iconKey == opt.key
                        val accent = HubIcons.parseComposeColor(colorHex)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (selected) accent.copy(alpha = 0.25f)
                                    else MaterialTheme.colorScheme.surfaceVariant
                                )
                                .then(
                                    if (selected) Modifier.border(1.5.dp, accent, RoundedCornerShape(10.dp))
                                    else Modifier
                                )
                                .clickable { iconKey = opt.key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = opt.icon,
                                contentDescription = opt.label,
                                tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Opomba (neobvezno)") },
                    placeholder = { Text("npr. Glavna baza / Vite dev") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Odpri v zunanjem brskalniku",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Privzeto: Chrome Custom Tabs (najhitreje)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = openExternal,
                        onCheckedChange = { openExternal = it }
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val saved = (initialApp ?: HubApp(name = name, url = url)).copy(
                        name = name,
                        url = url,
                        hostType = hostType,
                        environment = environment,
                        iconKey = iconKey,
                        colorHex = colorHex,
                        note = note,
                        openExternalBrowser = openExternal
                    )
                    onSave(saved)
                }
            ) {
                Text("Shrani")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Prekliči")
            }
        }
    )
}
