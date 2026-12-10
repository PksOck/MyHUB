package si.jan.apphub.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import si.jan.apphub.model.AppEnvironment
import si.jan.apphub.model.HostType
import si.jan.apphub.model.HubServer
import si.jan.apphub.model.httpAddress
import si.jan.apphub.model.resolveAddress
import si.jan.apphub.model.HubApp
import si.jan.apphub.ui.theme.IbmPlexMonoFontFamily
import si.jan.apphub.ui.theme.LocalMyHubPalette

@Composable
fun AppEditorDialog(
    initialApp: HubApp?,
    servers: List<HubServer>,
    defaultServer: HubServer? = null,
    onDismiss: () -> Unit,
    onSave: (HubApp) -> Unit
) {
    val palette = LocalMyHubPalette.current
    var name by remember { mutableStateOf(initialApp?.name.orEmpty()) }
    var url by remember { mutableStateOf(initialApp?.url.orEmpty()) }
    var hostType by remember { mutableStateOf(initialApp?.hostType ?: defaultServer?.type ?: HostType.TRUENAS) }
    var environment by remember { mutableStateOf(initialApp?.environment ?: AppEnvironment.PROD) }
    var openExternal by remember { mutableStateOf(initialApp?.openExternalBrowser ?: false) }

    var serverId by remember { mutableStateOf(initialApp?.serverId ?: defaultServer?.id) }
    val server = servers.find { it.id == serverId }
    val resolved = resolveAddress(url, server, hostType)
    val canSave = name.isNotBlank() && httpAddress(resolved) != null

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        titleContentColor = palette.ink,
        textContentColor = palette.ink,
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
                    placeholder = { Text(if (server?.dns?.isNotEmpty() == true) "8082/pot ali celoten URL" else "http://truenas:8082") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = IbmPlexMonoFontFamily),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (url.isNotBlank() && url != resolved) Text(resolved, color = palette.inkMuted)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = serverId == null, onClick = { serverId = null }, label = { Text("Po naslovu") })
                    servers.forEach { host ->
                        FilterChip(selected = serverId == host.id, onClick = {
                            serverId = host.id
                            hostType = host.type
                        }, label = { Text(host.name) })
                    }
                }

                Text(
                    text = "Skupina",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = environment == AppEnvironment.PROD,
                        onClick = { environment = AppEnvironment.PROD },
                        label = { Text("Produkcija") }
                    )
                    FilterChip(
                        selected = environment == AppEnvironment.DEV,
                        onClick = { environment = AppEnvironment.DEV },
                        label = { Text("Razvoj") }
                    )
                    FilterChip(
                        selected = environment == AppEnvironment.NONE,
                        onClick = { environment = AppEnvironment.NONE },
                        label = { Text("Brez") }
                    )
                }

                Text(
                    text = "Gostovanje",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.inkMuted
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    HostType.entries.forEach { option ->
                        FilterChip(
                            selected = hostType == option,
                            onClick = { hostType = option; serverId = null },
                            label = { Text(option.label) }
                        )
                    }
                }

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
                            text = "Privzeto: Chrome Custom Tabs",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.inkMuted
                        )
                    }
                    Switch(
                        checked = openExternal,
                        onCheckedChange = { openExternal = it }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = canSave,
                onClick = {
                    val saved = (initialApp ?: HubApp(name = name, url = url)).copy(
                        name = name.trim(),
                        url = resolved,
                        serverId = serverId,
                        hostType = hostType,
                        environment = environment,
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
