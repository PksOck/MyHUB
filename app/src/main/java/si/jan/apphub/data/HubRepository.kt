package si.jan.apphub.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import si.jan.apphub.model.HubApp
import si.jan.apphub.model.HubConfig
import si.jan.apphub.model.HubLogic
import si.jan.apphub.model.StarterApps
import si.jan.apphub.model.ThemePreference
import java.io.File
import java.util.concurrent.TimeUnit

class HubRepository(private val context: Context) {

    private val configFile: File
        get() = File(context.filesDir, CONFIG_FILE_NAME)

    private val syncClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(5, TimeUnit.SECONDS)
            .readTimeout(8, TimeUnit.SECONDS)
            .callTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun loadConfig(): HubConfig {
        val file = configFile
        if (!file.exists()) {
            val initial = HubConfig(version = 1, apps = StarterApps.defaults())
            saveConfig(initial)
            return initial
        }
        return try {
            val raw = file.readText(Charsets.UTF_8)
            parseConfigJson(raw)
        } catch (_: Exception) {
            HubConfig(version = 1, apps = StarterApps.defaults())
        }
    }

    fun saveConfig(config: HubConfig) {
        val encoded = json.encodeToString(config)
        val tempFile = File(context.filesDir, "$CONFIG_FILE_NAME.tmp")
        tempFile.writeText(encoded, Charsets.UTF_8)
        if (!tempFile.renameTo(configFile)) {
            configFile.writeText(encoded, Charsets.UTF_8)
            tempFile.delete()
        }
    }

    fun findAppById(id: String): HubApp? = loadConfig().apps.firstOrNull { it.id == id }

    fun exportJson(config: HubConfig): String = json.encodeToString(config)

    fun importJson(
        rawJson: String,
        currentSyncUrl: String,
        currentTheme: ThemePreference = ThemePreference.AUTO
    ): Result<HubConfig> = runCatching {
        val parsed = parseConfigJson(rawJson)
        val hasExplicitTheme = rawJson.contains("\"theme\"")
        val merged = parsed.copy(
            syncUrl = parsed.syncUrl.ifBlank { currentSyncUrl },
            theme = if (hasExplicitTheme) parsed.theme else currentTheme,
            apps = parsed.apps.map { app ->
                app.copy(url = HubLogic.normalizeUrl(app.url, app.hostType))
            }
        )
        require(merged.apps.isNotEmpty()) { "JSON ne vsebuje nobene aplikacije." }
        saveConfig(merged)
        merged
    }

    suspend fun syncFromRemoteUrl(
        url: String,
        currentTheme: ThemePreference = ThemePreference.AUTO
    ): Result<HubConfig> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedUrl = HubLogic.normalizeUrl(url)
            require(normalizedUrl.isNotBlank()) { "Vnesi veljaven JSON URL." }
            val request = Request.Builder()
                .url(normalizedUrl)
                .header("Accept", "application/json")
                .get()
                .build()
            syncClient.newCall(request).execute().use { response ->
                require(response.isSuccessful) { "Strežnik je vrnil HTTP ${response.code}." }
                val body = response.body?.string().orEmpty()
                require(body.isNotBlank()) { "Prazen JSON odgovor." }
                val parsed = parseConfigJson(body)
                require(parsed.apps.isNotEmpty()) { "JSON ne vsebuje nobene aplikacije." }
                val hasExplicitTheme = body.contains("\"theme\"")
                val updated = parsed.copy(
                    syncUrl = normalizedUrl,
                    theme = if (hasExplicitTheme) parsed.theme else currentTheme,
                    apps = parsed.apps.map { app ->
                        app.copy(url = HubLogic.normalizeUrl(app.url, app.hostType))
                    }
                )
                saveConfig(updated)
                updated
            }
        }
    }

    companion object {
        private const val CONFIG_FILE_NAME = "myhub-config.json"

        val json: Json = Json {
            prettyPrint = true
            ignoreUnknownKeys = true
            encodeDefaults = true
            isLenient = true
        }

        fun parseConfigJson(rawJson: String): HubConfig {
            val trimmed = rawJson.trim()
            return if (trimmed.startsWith("[")) {
                val apps = json.decodeFromString<List<HubApp>>(trimmed)
                HubConfig(version = 1, apps = apps)
            } else {
                json.decodeFromString<HubConfig>(trimmed)
            }
        }
    }
}
