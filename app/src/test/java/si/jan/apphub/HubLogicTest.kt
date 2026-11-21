package si.jan.apphub

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import si.jan.apphub.data.HubRepository
import si.jan.apphub.model.AppEnvironment
import si.jan.apphub.model.HostType
import si.jan.apphub.model.HubApp
import si.jan.apphub.model.HubConfig
import si.jan.apphub.model.HubLogic
import si.jan.apphub.model.ThemePreference
import si.jan.apphub.network.PwaIconFetcher

class HubLogicTest {

    @Test
    fun normalizeUrl_preservesExplicitSchemesAndHandlesMagicDns() {
        assertEquals("http://pc:5173", HubLogic.normalizeUrl("pc:5173", HostType.PC))
        assertEquals("http://truenas:8082", HubLogic.normalizeUrl("truenas:8082", HostType.TRUENAS))
        assertEquals(
            "https://truenas.tail123.ts.net",
            HubLogic.normalizeUrl("truenas.tail123.ts.net", HostType.TRUENAS)
        )
        assertEquals("https://warehub.example.com", HubLogic.normalizeUrl("warehub.example.com", HostType.WEB))
        assertEquals("http://legacy.example.com", HubLogic.normalizeUrl("http://legacy.example.com", HostType.WEB))
    }

    @Test
    fun extractDisplayHost_stripsSchemeAndKeepsPortAndPath() {
        assertEquals("truenas:8082", HubLogic.extractDisplayHost("http://truenas:8082"))
        assertEquals("pc:5173/app", HubLogic.extractDisplayHost("http://pc:5173/app"))
        assertEquals("warehub.example.com", HubLogic.extractDisplayHost("https://warehub.example.com/"))
    }

    @Test
    fun isHttpCodeOnline_acceptsSuccessRedirectAndAuth_rejects404And5xx() {
        assertTrue(HubLogic.isHttpCodeOnline(200))
        assertTrue(HubLogic.isHttpCodeOnline(302))
        assertTrue(HubLogic.isHttpCodeOnline(401))
        assertTrue(HubLogic.isHttpCodeOnline(403))
        assertFalse(HubLogic.isHttpCodeOnline(404))
        assertFalse(HubLogic.isHttpCodeOnline(500))
        assertFalse(HubLogic.isHttpCodeOnline(502))
        assertFalse(HubLogic.isHttpCodeOnline(503))
        assertFalse(HubLogic.isHttpCodeOnline(504))
    }

    @Test
    fun monogramFor_handlesSingleMultiWordAndSlovenianDiacritics() {
        assertEquals("S" to "k", HubLogic.monogramFor("Stopnice Konfigurator"))
        assertEquals("P" to "o", HubLogic.monogramFor("POSESTVO"))
        assertEquals("Č" to "ž", HubLogic.monogramFor("Čas Žetve"))
    }

    @Test
    fun parseConfigJson_preservesThemePreferenceAndSupportsBareArray() {
        val config = HubConfig(
            version = 1,
            syncUrl = "http://truenas:8080/myhub.json",
            theme = ThemePreference.MIDNIGHT_SLATE,
            apps = listOf(
                HubApp(id = "a", name = "WareHub", url = "http://truenas:8081", hostType = HostType.TRUENAS, environment = AppEnvironment.DEV)
            )
        )
        val encoded = HubRepository.json.encodeToString(HubConfig.serializer(), config)
        val decoded = HubRepository.parseConfigJson(encoded)
        assertEquals(ThemePreference.MIDNIGHT_SLATE, decoded.theme)
        assertEquals(1, decoded.apps.size)

        val bareArrayJson = """
            [
              {
                "id": "b",
                "name": "Stopnice Konfigurator",
                "url": "http://pc:5173",
                "hostType": "PC",
                "environment": "DEV"
              }
            ]
        """.trimIndent()
        val fromArray = HubRepository.parseConfigJson(bareArrayJson)
        assertEquals(ThemePreference.AUTO, fromArray.theme)
        assertEquals("Stopnice Konfigurator", fromArray.apps.first().name)
    }

    @Test
    fun pwaIconFetcher_extractsManifestAndHtmlIconsCleanly() {
        val html = """
            <html><head>
              <link rel="manifest" href="/manifest.webmanifest">
              <link rel="apple-touch-icon" sizes="180x180" href="/icons/apple.png">
              <link rel="icon" type="image/svg+xml" href="/logo.svg">
              <link rel="icon" sizes="32x32" href="/favicon-32.png">
            </head></html>
        """.trimIndent()

        assertEquals(
            "http://truenas:8082/manifest.webmanifest",
            PwaIconFetcher.extractManifestHref(html, "http://truenas:8082/dashboard")
        )
        val htmlIcons = PwaIconFetcher.extractHtmlIconCandidates(html, "http://truenas:8082/dashboard")
        assertEquals(2, htmlIcons.size) // SVG skipped
        assertEquals("http://truenas:8082/icons/apple.png", htmlIcons.first().url)

        val manifestJson = """
            {
              "icons": [
                { "src": "icons/icon-192.png", "sizes": "192x192", "type": "image/png", "purpose": "any maskable" },
                { "src": "icons/vector.svg", "sizes": "any", "type": "image/svg+xml" }
              ]
            }
        """.trimIndent()
        val manifestIcons = PwaIconFetcher.parseManifestIcons(
            manifestJson,
            "http://truenas:8082/manifest.webmanifest"
        )
        assertEquals(1, manifestIcons.size)
        assertTrue(manifestIcons.first().isMaskable)
        assertEquals("http://truenas:8082/icons/icon-192.png", manifestIcons.first().url)
    }
}
