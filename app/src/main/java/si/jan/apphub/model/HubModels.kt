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
    PROD("PROD"),
    DEV("DEV"),
    NONE("")
}

@Serializable
data class HubApp(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val hostType: HostType = HostType.WEB,
    val environment: AppEnvironment = AppEnvironment.NONE,
    val iconKey: String = "globe",
    val colorHex: String = "#38BDF8",
    val note: String = "",
    val openExternalBrowser: Boolean = false,
    val favorite: Boolean = false
)

@Serializable
data class HubConfig(
    val version: Int = 1,
    val syncUrl: String = "",
    val apps: List<HubApp> = emptyList()
)

sealed interface ProbeStatus {
    data object Idle : ProbeStatus
    data object Checking : ProbeStatus
    data class Online(
        val latencyMs: Long,
        val httpCode: Int = 200,
        val selfSigned: Boolean = false
    ) : ProbeStatus
    data class Offline(val reason: String) : ProbeStatus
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

    fun isHttpCodeOnline(code: Int): Boolean = code in 100..499

    fun filterApps(
        apps: List<HubApp>,
        hostFilter: HostType?,
        envFilter: AppEnvironment?,
        query: String
    ): List<HubApp> {
        val q = query.trim().lowercase()
        return apps
            .filter { app ->
                val matchesHost = hostFilter == null || app.hostType == hostFilter
                val matchesEnv = envFilter == null || app.environment == envFilter
                val matchesQuery = q.isEmpty() ||
                    app.name.lowercase().contains(q) ||
                    app.url.lowercase().contains(q) ||
                    app.note.lowercase().contains(q) ||
                    app.hostType.label.lowercase().contains(q) ||
                    app.environment.label.lowercase().contains(q)
                matchesHost && matchesEnv && matchesQuery
            }
            .sortedByDescending { it.favorite }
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
            iconKey = "home",
            colorHex = "#10B981",
            note = "cPanel • Zamenjaj z realnim URL",
            favorite = true
        ),
        HubApp(
            id = "warehub-prod",
            name = "WareHub",
            url = "https://warehub.example.com",
            hostType = HostType.WEB,
            environment = AppEnvironment.PROD,
            iconKey = "warehouse",
            colorHex = "#38BDF8",
            note = "cPanel • Zamenjaj z realnim URL",
            favorite = true
        ),
        HubApp(
            id = "centsmart-prod",
            name = "CentSmart",
            url = "http://truenas:8082",
            hostType = HostType.TRUENAS,
            environment = AppEnvironment.PROD,
            iconKey = "wallet",
            colorHex = "#8B5CF6",
            note = "TrueNAS MagicDNS",
            favorite = true
        ),
        HubApp(
            id = "autotrading-prod",
            name = "Autotrading",
            url = "http://truenas:3000",
            hostType = HostType.TRUENAS,
            environment = AppEnvironment.PROD,
            iconKey = "chart",
            colorHex = "#F59E0B",
            note = "TrueNAS MagicDNS",
            favorite = true
        ),
        HubApp(
            id = "stopnice-dev",
            name = "Stopnice Konfigurator",
            url = "http://pc:5173",
            hostType = HostType.PC,
            environment = AppEnvironment.DEV,
            iconKey = "stairs",
            colorHex = "#EC4899",
            note = "PC MagicDNS • Vite dev"
        ),
        HubApp(
            id = "posestvo-dev",
            name = "POSESTVO",
            url = "http://pc:8000",
            hostType = HostType.PC,
            environment = AppEnvironment.DEV,
            iconKey = "home",
            colorHex = "#14B8A6",
            note = "PC MagicDNS • Lokalni dev"
        ),
        HubApp(
            id = "warehub-dev",
            name = "WareHub",
            url = "http://truenas:8081",
            hostType = HostType.TRUENAS,
            environment = AppEnvironment.DEV,
            iconKey = "warehouse",
            colorHex = "#0EA5E9",
            note = "TrueNAS MagicDNS • Test"
        )
    )
}
