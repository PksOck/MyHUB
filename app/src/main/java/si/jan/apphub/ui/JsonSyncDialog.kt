package si.jan.apphub.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import android.content.ClipData
import android.content.ClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import si.jan.apphub.data.HubRepository
import si.jan.apphub.model.*

@Composable
fun JsonSyncDialog(viewModel: HubViewModel, config: HubConfig, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(config.syncUrl) }
    var raw by remember { mutableStateOf("") }
    var paste by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<CatalogImport?>(null) }

    fun task(work: suspend () -> Unit) {
        if (busy) return
        busy = true
        feedback = ""
        scope.launch {
            try { work() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { feedback = e.localizedMessage ?: "Operacija ni uspela." }
            finally { busy = false }
        }
    }

    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) task {
            val text = withContext(Dispatchers.IO) {
                requireNotNull(context.contentResolver.openInputStream(uri)).use(HubRepository::readDocument)
            }
            preview = viewModel.preview(text)
        }
    }
    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) task {
            val json = viewModel.exportConfigJson()
            withContext(Dispatchers.IO) {
                requireNotNull(context.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use { it.write(json) }
            }
            feedback = "Katalog je izvožen."
        }
    }

    val plan = preview
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (plan == null) "Katalog in kopije" else "Predogled sprememb") },
        text = {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (plan == null) {
                    OutlinedTextField(url, { url = it }, label = { Text("Naslov kataloga JSON") }, singleLine = true)
                    TextButton(enabled = !busy && url.isNotBlank(), onClick = { task {
                        val source = HubLogic.normalizeUrl(url)
                        preview = viewModel.preview(viewModel.download(source), source)
                    } }) { Text("Preberi z naslova") }
                    HorizontalDivider()
                    TextButton(enabled = !busy, onClick = { open.launch(arrayOf("application/json", "text/*", "application/octet-stream")) }) { Text("Uvozi datoteko") }
                    TextButton(enabled = !busy, onClick = { create.launch("myhub-katalog.json") }) { Text("Izvozi datoteko") }
                    TextButton(onClick = { paste = !paste; raw = viewModel.exportConfigJson() }) { Text("Uredi ali kopiraj JSON") }
                    if (paste) {
                        OutlinedTextField(raw, { raw = it }, label = { Text("JSON") }, maxLines = 5)
                        Row {
                            TextButton(onClick = {
                                context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("MyHub", raw))
                                feedback = "JSON je kopiran."
                            }) { Text("Kopiraj") }
                            TextButton(enabled = !busy, onClick = { task { preview = viewModel.preview(raw) } }) { Text("Primerjaj") }
                        }
                    }
                    HorizontalDivider()
                    TextButton(enabled = !busy, onClick = { task { preview = viewModel.previous() } }) { Text("Obnovi zadnjo kopijo") }
                    TextButton(enabled = !busy, onClick = { preview = viewModel.starter() }) { Text("Obnovi osnovno predlogo") }
                } else {
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = plan.replace, onCheckedChange = { preview = plan.copy(replace = it) })
                        Text("Popolna zamenjava kataloga")
                    }
                    val result = plan.result(config)
                    val byId = config.apps.associateBy { it.id }
                    val incoming = plan.incoming.apps.mapTo(hashSetOf()) { it.id }
                    val added = result.apps.filter { it.id !in byId }
                    val changed = result.apps.filter { it.id in byId && it != byId[it.id] }
                    val missing = config.apps.filter { it.id !in incoming }
                    ChangeList("Dodano", added)
                    ChangeList("Spremenjeno", changed, byId)
                    ChangeList(if (plan.replace) "Za odstranitev" else "Ostane lokalno", missing)
                    if (result.servers != config.servers) {
                        Text("Strežniki", style = MaterialTheme.typography.titleSmall)
                        val oldHosts = config.servers.associateBy { it.id }
                        val newHosts = result.servers.associateBy { it.id }
                        for (id in oldHosts.keys + newHosts.keys) {
                            val before = oldHosts[id]
                            val after = newHosts[id]
                            if (before != after) Text(listOfNotNull(before?.let { "${it.name} (${it.type.label} · ${it.dns})" },
                                after?.let { "${it.name} (${it.type.label} · ${it.dns})" }).joinToString(" → ") +
                                if (after == null) " · odstranitev" else "")
                        }
                    }
                    if (config.theme != result.theme) Text("Tema · ${result.theme.label}")
                    if (config.syncUrl != result.syncUrl) Text("Vir · ${result.syncUrl}")
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (feedback.isNotBlank()) Text(feedback)
            }
        }, confirmButton = {
            if (plan != null) Button(onClick = {
                if (viewModel.applyImport(plan)) onDismiss() else feedback = "Kataloga ni bilo mogoče shraniti."
            }) { Text(if (plan.replace) "Zamenjaj" else "Združi") }
        }, dismissButton = { TextButton(onClick = { if (plan == null) onDismiss() else preview = null }) {
            Text(if (plan == null) "Zapri" else "Nazaj")
        } })
}

@Composable
private fun ChangeList(label: String, apps: List<HubApp>, old: Map<String, HubApp> = emptyMap()) {
    Text("$label · ${apps.size}", style = MaterialTheme.typography.titleSmall)
    apps.forEach { app ->
        val before = old[app.id]
        Text("${app.name} · ${app.environment.label}")
        Text(if (before != null && before.url != app.url) "${before.url} → ${app.url}" else app.url,
            style = MaterialTheme.typography.bodySmall)
    }
}
