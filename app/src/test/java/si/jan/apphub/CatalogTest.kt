package si.jan.apphub

import org.junit.Assert.*
import org.junit.Test
import si.jan.apphub.data.HubRepository
import si.jan.apphub.model.*
import si.jan.apphub.network.ProbeReading

class CatalogTest {
    private val a = HubApp("a", "WareHub", "http://nas:8081/app?x=3#page", HostType.TRUENAS, favorite = true)
    private val b = a.copy(id = "b", url = "https://nas:8082", environment = AppEnvironment.DEV)
    private val local = HubConfig(apps = listOf(a, b), theme = ThemePreference.MIDNIGHT_SLATE).withServers()

    @Test fun migrationPreservesEndpointsAndStableIds() {
        assertEquals(1, local.servers.size)
        assertEquals(listOf(a.url, b.url), local.apps.map { it.url })
        assertEquals(listOf("a", "b"), local.apps.map { it.id })
        assertEquals(local, local.withServers())
        val broken = HubConfig(apps = listOf(a.copy(url = "http://"))).withServers()
        assertNull(broken.apps.single().serverId)
    }

    @Test fun mergeKeepsLocalAppsFavoritesThemeAndOrder() {
        val raw = """[{"id":"a","name":"Novo","url":"http://nas:5050","hostType":"TRUENAS"}]"""
        val plan = HubRepository.prepare(raw, local, "https://nas/catalog")
        val merged = plan.result(local)
        assertEquals(listOf("a", "b"), merged.apps.map { it.id })
        assertTrue(merged.apps.first().favorite)
        assertEquals("http://nas:5050", merged.apps.first().url)
        assertEquals(local.apps.last(), merged.apps.last())
        assertEquals(local.theme, merged.theme)
        assertEquals("https://nas/catalog", merged.syncUrl)
        assertEquals(merged, plan.result(merged))
        assertEquals(listOf("a"), plan.copy(replace = true).result(local).apps.map { it.id })
        assertEquals(local, local.withServers())
    }

    @Test fun importingOldListKeepsRenamedLocalServer() {
        val renamed = local.copy(servers = listOf(local.servers.single().copy(name = "Domači TrueNAS")))
        val raw = """[{"id":"a","name":"A","url":"http://nas:8081","hostType":"TRUENAS"}]"""
        assertEquals(renamed.servers, HubRepository.prepare(raw, renamed).result(renamed).servers)
    }

    @Test fun oldDocumentsWithoutIdsCanBeImportedTwice() {
        val raw = """[{"name":"Stara","url":"http://nas:8484"}]"""
        val merged = HubRepository.prepare(raw, local).result(local)
        assertEquals(merged, HubRepository.prepare(raw, merged).result(merged))
    }

    @Test fun incompleteAndDuplicateInputsAreRejected() {
        listOf("{}", "{", """{"version":3,"apps":[]}""",
            """[{"id":"a","name":"A","url":"http://nas"},{"id":"a","name":"B","url":"http://pc"}]""",
            """[{"id":"a","name":"A","url":"http://"}]""").forEach {
            assertTrue(it, runCatching { HubRepository.prepare(it, local) }.isFailure)
        }
    }

    @Test fun canRestoreAnEmptyCatalogAndHostsWithoutApps() {
        val empty = local.copy(apps = emptyList())
        val raw = HubRepository.json.encodeToString(HubConfig.serializer(), empty)
        val restored = HubRepository.prepare(raw, local).copy(replace = true).result(local)
        assertEquals(empty, restored)
    }

    @Test fun hostShortcutsAndExplicitUrlsResolveConsistently() {
        val server = local.servers.single()
        assertEquals("http://nas:8081/app?q=yes", resolveAddress("8081/app?q=yes", server, server.type))
        assertEquals("http://nas/ui", resolveAddress("/ui", server, server.type))
        assertEquals(a.url, resolveAddress(a.url, server, server.type))
        assertNull(httpAddress("http://nas:90000"))
        assertNull(httpAddress("ftp://nas/test"))
    }

    @Test fun freshnessExpiresAtSixtySecondsAndRejectsFutureClock() {
        val reading = ProbeReading.from(a.url, ProbeStatus.Offline("HTTP 503"), 1000)
        assertTrue(reading.fresh(60999))
        assertFalse(reading.fresh(61000))
        assertFalse(reading.fresh(999))
        assertEquals(ProbeStatus.Offline("HTTP 503"), reading.status())
    }
}
