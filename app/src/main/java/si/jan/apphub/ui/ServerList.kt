package si.jan.apphub.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import si.jan.apphub.model.*
import si.jan.apphub.network.ProbeReading
import si.jan.apphub.ui.theme.LocalMyHubPalette
import java.text.DateFormat
import java.util.Date

internal fun readingTime(reading: ProbeReading) = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(reading.time))

@Composable
internal fun CatalogTab(text: String, selected: Boolean, click: () -> Unit) {
    TextButton(onClick = click, colors = ButtonDefaults.textButtonColors(
        contentColor = if (selected) LocalMyHubPalette.current.ink else LocalMyHubPalette.current.inkMuted
    )) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text)
            if (selected) HorizontalDivider(Modifier.width(24.dp), color = LocalMyHubPalette.current.ink)
        }
    }
}

@Composable
internal fun ServerList(state: HubUiState, server: HubServer?, onSelect: (HubServer?) -> Unit,
    onEdit: (HubServer) -> Unit, onOpen: (HubApp) -> Unit, onDetails: (HubApp) -> Unit, onRemoveEmpty: ((String) -> Unit)? = null) {
    val palette = LocalMyHubPalette.current
    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp)) {
        if (server == null) {
            item {
                TextButton(onClick = { onEdit(HubServer(name = "", type = HostType.TRUENAS)) }) { Text("Dodaj strežnik") }
            }
            items(state.config.servers, key = { it.id }) { host ->
                val apps = state.apps.filter { it.serverId == host.id }
                val online = apps.count { state.probeStatuses[it.id] is ProbeStatus.Online }
                val offline = apps.count { state.probeStatuses[it.id] is ProbeStatus.Offline }
                ListItem(modifier = Modifier.clickable { onSelect(host) },
                    headlineContent = { Text(host.name) },
                    overlineContent = { Text(host.type.label) },
                    supportingContent = { Text("$online dosegljivo · $offline nedosegljivo · ${apps.size - online - offline} nepreverjeno") },
                    colors = ListItemDefaults.colors(containerColor = palette.background))
                HorizontalDivider(color = palette.border)
            }
        } else {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { onSelect(null) }) { Text("‹ Vsi strežniki") }
                    TextButton(onClick = { onEdit(server) }) { Text("Uredi strežnik") }
                }
                Text(server.name, style = MaterialTheme.typography.titleLarge)
                Text(listOf(server.type.label, server.dns).filter { it.isNotBlank() }.joinToString(" · "), color = palette.inkMuted)
            }
            val apps = state.apps.filter { it.serverId == server.id }
            if (apps.isEmpty()) item {
                Text("Na ta strežnik še ni dodanih aplikacij.", Modifier.padding(vertical = 16.dp))
                if (onRemoveEmpty != null) TextButton(onClick = { onRemoveEmpty(server.id) }) { Text("Odstrani prazen strežnik") }
            }
            items(apps, key = { it.id }) { app ->
                val status = when (val probe = state.probeStatuses[app.id]) {
                    is ProbeStatus.Online -> "HTTP ${probe.httpCode}"
                    is ProbeStatus.Offline -> probe.reason
                    else -> "Nepreverjeno"
                }
                ListItem(modifier = Modifier.clickable { onOpen(app) }, headlineContent = { Text(app.name) },
                    overlineContent = { Text(app.environment.label) }, supportingContent = {
                        Text(listOfNotNull(HubLogic.extractDisplayHost(app.url), status, state.readings[app.id]?.let(::readingTime)).joinToString(" · "))
                    }, trailingContent = { IconButton(onClick = { onDetails(app) }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Podrobnosti za ${app.name}")
                    } }, colors = ListItemDefaults.colors(containerColor = palette.background))
                HorizontalDivider(color = palette.border)
            }
        }
    }
}

@Composable
internal fun ServerEditor(target: HubServer, onDismiss: () -> Unit, onSave: (HubServer) -> Unit) {
    var name by remember { mutableStateOf(target.name) }
    var dns by remember { mutableStateOf(target.dns) }
    var type by remember { mutableStateOf(target.type) }
    val host = dns.trim()
    val valid = host.isEmpty() || httpAddress("http://$host")?.host.equals(host, ignoreCase = true)
    AlertDialog(onDismissRequest = onDismiss, title = { Text("Strežnik") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(name, { name = it }, label = { Text("Prikazno ime") }, singleLine = true)
            OutlinedTextField(dns, { dns = it }, label = { Text("Privzeto ime DNS (neobvezno)") }, singleLine = true,
                isError = !valid, supportingText = { Text("Na primer truenas ali nas.example.com") })
            Row { HostType.entries.forEach { option ->
                FilterChip(selected = type == option, onClick = { type = option }, label = { Text(option.label) })
            } }
        }
    }, confirmButton = { TextButton(enabled = name.isNotBlank() && valid,
        onClick = { onSave(target.copy(name = name.trim(), dns = host, type = type)) }) { Text("Shrani") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Prekliči") } })
}
