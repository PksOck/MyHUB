package si.jan.apphub.data

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import okhttp3.Request
import si.jan.apphub.model.*
import java.io.File
import java.io.InputStream
import java.util.UUID
import java.util.concurrent.TimeUnit

class HubRepository(context: Context) {
    private val failedCatalog = AtomicFile(File(context.filesDir, "myhub-unreadable.json"))
    private val catalog = AtomicFile(File(context.filesDir, "myhub-config.json"))
    private val backup = AtomicFile(File(context.filesDir, "myhub-before-import.json"))
    private val syncClient = OkHttpClient.Builder().callTimeout(10, TimeUnit.SECONDS).build()

    fun loadConfig(): HubConfig {
        val raw = try {
            catalog.openRead().bufferedReader().use { it.readText() }
        } catch (_: java.io.FileNotFoundException) {
            return HubConfig(apps = StarterApps.defaults()).withServers().also(::saveConfig)
        }
        val config = parseConfigJson(raw)
        if (config.version == 2) return config.withServers()
        val migrated = config.withServers()
        write(backup, raw)
        saveConfig(migrated)
        return migrated
    }

    fun saveConfig(config: HubConfig) = write(catalog, exportJson(config))

    fun applyImport(current: HubConfig, next: HubConfig, recovering: Boolean = false) {
        if (recovering) {
            write(failedCatalog, catalog.openRead().bufferedReader().use { it.readText() })
        } else {
            write(backup, exportJson(current))
        }
        saveConfig(next)
    }

    fun previous(): HubConfig = backup.openRead().bufferedReader().use { parseConfigJson(it.readText()).withServers() }

    private fun write(file: AtomicFile, value: String) {
        val stream = file.startWrite()
        try {
            stream.write(value.toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }

    fun findAppById(id: String): HubApp? = runCatching { loadConfig().apps.firstOrNull { it.id == id } }.getOrNull()
    fun exportJson(config: HubConfig): String = json.encodeToString(config)

    suspend fun download(url: String): String = withContext(Dispatchers.IO) {
        require(httpAddress(url) != null) { "Neveljaven naslov kataloga." }
        val request = Request.Builder().url(url).header("Accept", "application/json").build()
        syncClient.newCall(request).execute().use { response ->
            require(response.isSuccessful) { "HTTP ${response.code}" }
            requireNotNull(response.body).byteStream().use(::readDocument)
        }
    }

    companion object {
        const val MAX_BYTES = 4 * 1024 * 1024
        val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

        fun readDocument(input: InputStream): String {
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                require(output.size() + count <= MAX_BYTES) { "Katalog presega 4 MB." }
                output.write(buffer, 0, count)
            }
            return output.toString("UTF-8")
        }

        fun parseConfigJson(rawJson: String): HubConfig {
            val document = json.parseToJsonElement(rawJson)
            val root = if (document is JsonArray) buildJsonObject { put("apps", document) } else document.jsonObject
            val entries = requireNotNull(root["apps"]) { "Manjka seznam aplikacij." }.jsonArray.map { element ->
                val app = element.jsonObject
                if ("id" in app) app else {
                    val key = listOf("name", "url", "environment", "hostType").joinToString("|") { app[it].toString() }
                    JsonObject(app + ("id" to JsonPrimitive(UUID.nameUUIDFromBytes(key.toByteArray()).toString())))
                }
            }
            return json.decodeFromJsonElement(JsonObject(root + ("apps" to JsonArray(entries))))
        }

        fun prepare(raw: String, current: HubConfig, source: String? = null): CatalogImport {
            val parsed = parseConfigJson(raw)
            val incoming = parsed.copy(apps = parsed.apps.map { app ->
                val url = HubLogic.normalizeUrl(app.url, app.hostType)
                require(app.name.isNotBlank() && httpAddress(url) != null) { "Preveri ime in URL vnosa ${app.name}." }
                app.copy(url = url)
            }).withServers()
            val hasTheme = (json.parseToJsonElement(raw) as? JsonObject)?.containsKey("theme") == true
            return CatalogImport(incoming.copy(
                theme = if (hasTheme) incoming.theme else current.theme,
                syncUrl = source ?: incoming.syncUrl.ifBlank { current.syncUrl }
            ), inferredServers = incoming.servers.map { it.id }.toSet() - parsed.servers.map { it.id }.toSet())
        }
    }
}
