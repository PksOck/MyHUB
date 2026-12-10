package si.jan.apphub.model

import kotlinx.serialization.Serializable
import java.net.URI
import java.util.UUID

@Serializable
data class HubServer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: HostType,
    val dns: String = ""
)

fun httpAddress(url: String): URI? = runCatching { URI(url) }.getOrNull()?.takeIf {
    (it.scheme.equals("http", true) || it.scheme.equals("https", true)) &&
        !it.rawAuthority.orEmpty().endsWith(":") && it.host != null && it.rawUserInfo == null && it.port in -1..65535 && it.port != 0
}

fun resolveAddress(input: String, server: HubServer?, type: HostType): String {
    val value = input.trim()
    if (server != null && server.dns.isNotBlank()) {
        val base = HubLogic.normalizeUrl(server.dns, server.type)
        when {
            value.startsWith("/") || value.startsWith(":") -> return base + value
            value.substringBefore('/').toIntOrNull() != null -> return "$base:$value"
        }
    }
    return HubLogic.normalizeUrl(value, type)
}

fun HubConfig.withServers(): HubConfig {
    require(version in 1..2) { "Nepodprta različica kataloga ($version)." }
    require(apps.all { it.id.isNotBlank() } && apps.distinctBy { it.id }.size == apps.size) {
        "Aplikacije potrebujejo enolične ID-je."
    }
    require(servers.all { it.id.isNotBlank() && it.name.isNotBlank() } &&
        servers.distinctBy { it.id }.size == servers.size) { "Neveljavni ali podvojeni strežniki." }
    val hosts = servers.associateByTo(linkedMapOf()) { it.id }
    val entries = apps.map { app ->
        if (app.serverId != null) {
            val server = requireNotNull(hosts[app.serverId]) { "Neznan strežnik za ${app.name}." }
            return@map app.copy(hostType = server.type)
        }
        val url = HubLogic.normalizeUrl(app.url, app.hostType)
        val dns = httpAddress(url)?.host?.lowercase() ?: return@map app
        val host = hosts.values.firstOrNull { it.type == app.hostType && it.dns.equals(dns, true) }
            ?: run {
                val id = UUID.nameUUIDFromBytes("${app.hostType}/$dns".toByteArray()).toString()
                val availableId = if (id in hosts) UUID.randomUUID().toString() else id
                HubServer(availableId, dns, app.hostType, dns).also { hosts[it.id] = it }
            }
        app.copy(url = url, serverId = host.id)
    }
    return copy(version = 2, apps = entries, servers = hosts.values.toList())
}

data class CatalogImport(
    val incoming: HubConfig,
    val replace: Boolean = false,
    val inferredServers: Set<String> = emptySet()
) {
    fun result(current: HubConfig): HubConfig {
        if (replace) return incoming
        // Older files describe hosting only by type and URL. Keep local server names and IDs.
        val existingHosts = incoming.servers.filter { it.id in inferredServers }.mapNotNull { generated ->
            current.servers.firstOrNull {
                it.id == generated.id || (it.type == generated.type && it.dns.equals(generated.dns, true))
            }?.let { generated.id to it }
        }.toMap()
        val entries = incoming.apps.map { app ->
            existingHosts[app.serverId]?.let { app.copy(serverId = it.id, hostType = it.type) } ?: app
        }
        val newApps = entries.associateBy { it.id }
        val oldIds = current.apps.mapTo(hashSetOf()) { it.id }
        val merged = current.apps.map { old ->
            newApps[old.id]?.copy(favorite = old.favorite) ?: old
        } + entries.filter { it.id !in oldIds }
        val hosts = (current.servers + incoming.servers.filterNot { it.id in existingHosts }).associateBy { it.id }.values.toList()
        return current.copy(apps = merged, servers = hosts, syncUrl = incoming.syncUrl.ifBlank { current.syncUrl }).withServers()
    }
}
