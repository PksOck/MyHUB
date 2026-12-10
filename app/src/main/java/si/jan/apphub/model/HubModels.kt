package si.jan.apphub.model

import kotlinx.serialization.Serializable
import java.net.URI
import java.util.UUID

@Serializable
enum class HostType(val label: String, val shortLabel: String, val requiresTailscale: Boolean) {
    PC("PC", "PC", true),
    TRUENAS("TrueNAS", "NAS", true),
    WEB("Web", "Web", false)
}

@Serializable
enum class AppEnvironment(val label: String) {
    PROD("Produkcija"),
    DEV("Razvoj"),
    NONE("Nerazvrščeno")
}

@Serializable
enum class ThemePreference(val label: String) {
    AUTO("Samodejno"),
    BOTANICAL_LINEN("Botanical Linen"),
    MIDNIGHT_SLATE("Midnight Slate")
}

@Serializable
data class HubApp(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val hostType: HostType = HostType.WEB,
    val environment: AppEnvironment = AppEnvironment.PROD,
    val iconKey: String = "globe",
    val colorHex: String = "#38BDF8",
    val note: String = "",
    val openExternalBrowser: Boolean = false,
    val favorite: Boolean = false,
    val serverId: String? = null
)

@Serializable
data class HubConfig(
    val version: Int = 1,
    val syncUrl: String = "",
    val theme: ThemePreference = ThemePreference.AUTO,
    val apps: List<HubApp> = emptyList(),
    val servers: List<HubServer> = emptyList()
)

sealed interface ProbeStatus {
    data object Idle : ProbeStatus
    data object Checking : ProbeStatus
    data class Online(
        val latencyMs: Long,
        val httpCode: Int = 200
    ) : ProbeStatus
    data class Offline(
        val reason: String,
        val isTlsError: Boolean = false
    ) : ProbeStatus
}

object HubLogic {

    fun normalizeUrl(raw: String, hostType: HostType = HostType.WEB): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }
        val scheme = when {
            hostType == HostType.PC || hostType == HostType.TRUENAS -> {
                if (trimmed.contains(".ts.net", ignoreCase = true) && !trimmed.contains(":")) {
                    "https://"
                } else {
                    "http://"
                }
            }
            trimmed.startsWith("localhost", ignoreCase = true) ||
                trimmed.startsWith("127.") ||
                trimmed.startsWith("100.") ||
                trimmed.startsWith("192.168.") ||
                trimmed.startsWith("10.") -> "http://"
            else -> "https://"
        }
        return "$scheme$trimmed"
    }

    fun extractDisplayHost(url: String): String {
        val trimmed = url.trim()
        return try {
            val uri = URI(trimmed)
            val host = uri.host ?: return trimmed.removePrefix("https://").removePrefix("http://")
            val portPart = if (uri.port != -1) ":${uri.port}" else ""
            val pathPart = uri.path?.takeIf { it.isNotBlank() && it != "/" }.orEmpty()
            "$host$portPart$pathPart"
        } catch (_: Exception) {
            trimmed.removePrefix("https://").removePrefix("http://")
        }
    }

    /**
     * 200..399 (OK / redirects to login) and 401/403 (auth required) mean the configured entry URL is live.
     * 404 (wrong path) and 5xx (broken upstream/gateway) are treated as Offline.
     */
    fun isHttpCodeOnline(code: Int): Boolean =
        code in 200..399 || code == 401 || code == 403

    /**
     * Generates a clean typographic 2-character monogram (upright first letter + italic second letter)
     * for apps without a fetched PWA icon. Properly handles Slovenian diacritics (Č, Š, Ž).
     */
    fun monogramFor(name: String): Pair<String, String> {
        val cleaned = name.trim()
        if (cleaned.isEmpty()) return "M" to "h"
        val words = cleaned.split(Regex("\\s+")).filter { it.isNotBlank() }
        return if (words.size >= 2) {
            val first = words[0].first().uppercase()
            val second = words[1].first().lowercase()
            first to second
        } else {
            val w = words[0]
            val first = w.first().uppercase()
            val second = if (w.length > 1) w[1].lowercase() else ""
            first to second
        }
    }

    fun filterApps(
        apps: List<HubApp>,
        hostFilter: HostType?,
        envFilter: AppEnvironment?,
        query: String
    ): List<HubApp> {
        val q = query.trim().lowercase()
        return apps.filter { app ->
            val matchesHost = hostFilter == null || app.hostType == hostFilter
            val matchesEnv = envFilter == null || app.environment == envFilter
            val matchesQuery = q.isEmpty() ||
                app.name.lowercase().contains(q) ||
                app.url.lowercase().contains(q) ||
                app.note.lowercase().contains(q) ||
                app.hostType.label.lowercase().contains(q) ||
                app.environment.label.lowercase().contains(q) ||
                app.environment.name.lowercase().contains(q)
            matchesHost && matchesEnv && matchesQuery
        }
    }
}

object StarterApps {
    fun defaults(): List<HubApp> = listOf(
        HubApp(
            id = "posestvo-prod",
            name = "POSESTVO",
            url = "https://posestvo.example.com",
            hostType = HostType.WEB,
            environment = AppEnvironment.PROD,
            note = "cPanel"
        ),
        HubApp(
            id = "warehub-prod",
            name = "WareHub",
            url = "https://warehub.example.com",
            hostType = HostType.WEB,
            environment = AppEnvironment.PROD,
            note = "cPanel"
        ),
        HubApp(
            id = "centsmart-prod",
            name = "CentSmart",
            url = "http://truenas:8082",
            hostType = HostType.TRUENAS,
            environment = AppEnvironment.PROD,
            note = "TrueNAS MagicDNS"
        ),
        HubApp(
            id = "autotrading-prod",
            name = "Autotrading",
            url = "http://truenas:3000",
            hostType = HostType.TRUENAS,
            environment = AppEnvironment.PROD,
            note = "TrueNAS MagicDNS"
        ),
        HubApp(
            id = "stopnice-dev",
            name = "Stopnice Konfigurator",
            url = "http://pc:5173",
            hostType = HostType.PC,
            environment = AppEnvironment.DEV,
            note = "PC MagicDNS"
        ),
        HubApp(
            id = "posestvo-dev",
            name = "POSESTVO",
            url = "http://pc:8000",
            hostType = HostType.PC,
            environment = AppEnvironment.DEV,
            note = "PC MagicDNS"
        ),
        HubApp(
            id = "warehub-dev",
            name = "WareHub",
            url = "http://truenas:8081",
            hostType = HostType.TRUENAS,
            environment = AppEnvironment.DEV,
            note = "TrueNAS MagicDNS"
        )
    )
}
