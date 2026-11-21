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
    fun isHttpCodeOnline_treatsAuthAndRedirectAsAliveAndGatewayErrorsAsOffline() {
        assertTrue(HubLogic.isHttpCodeOnline(200))
        assertTrue(HubLogic.isHttpCodeOnline(302))
        assertTrue(HubLogic.isHttpCodeOnline(401))
        assertTrue(HubLogic.isHttpCodeOnline(403))
        assertFalse(HubLogic.isHttpCodeOnline(502))
        assertFalse(HubLogic.isHttpCodeOnline(503))
        assertFalse(HubLogic.isHttpCodeOnline(504))
    }

    @Test
    fun filterApps_filtersByHostEnvQueryAndOrdersFavoritesFirst() {
        val apps = listOf(
            HubApp(id = "1", name = "POSESTVO", url = "http://pc:8000", hostType = HostType.PC, environment = AppEnvironment.DEV, favorite = false),
            HubApp(id = "2", name = "WareHub", url = "https://warehub.si", hostType = HostType.WEB, environment = AppEnvironment.PROD, favorite = true),
            HubApp(id = "3", name = "CentSmart", url = "http://truenas:8082", hostType = HostType.TRUENAS, environment = AppEnvironment.PROD, favorite = false),
            HubApp(id = "4", name = "Autotrading", url = "http://truenas:3000", hostType = HostType.TRUENAS, environment = AppEnvironment.PROD, favorite = true)
        )

        val nasApps = HubLogic.filterApps(apps, HostType.TRUENAS, null, "")
        assertEquals(listOf("4", "3"), nasApps.map { it.id })

        val prodApps = HubLogic.filterApps(apps, null, AppEnvironment.PROD, "")
        assertEquals(listOf("2", "4", "3"), prodApps.map { it.id })

        val portSearch = HubLogic.filterApps(apps, null, null, "8082")
        assertEquals(listOf("3"), portSearch.map { it.id })
    }

    @Test
    fun parseConfigJson_supportsBothWrappedObjectAndBareArray() {
        val config = HubConfig(
            version = 1,
            syncUrl = "http://truenas:8080/apphub.json",
            apps = listOf(
                HubApp(id = "a", name = "WareHub", url = "http://truenas:8081", hostType = HostType.TRUENAS, environment = AppEnvironment.DEV)
            )
        )
        val encoded = HubRepository.json.encodeToString(HubConfig.serializer(), config)
        val decoded = HubRepository.parseConfigJson(encoded)
        assertEquals(1, decoded.apps.size)
        assertEquals("http://truenas:8080/apphub.json", decoded.syncUrl)

        val bareArrayJson = """
            [
              {
                "id": "b",
                "name": "Stopnice",
                "url": "http://pc:5173",
                "hostType": "PC",
                "environment": "DEV"
              }
            ]
        """.trimIndent()
        val fromArray = HubRepository.parseConfigJson(bareArrayJson)
        assertEquals(1, fromArray.apps.size)
        assertEquals("Stopnice", fromArray.apps.first().name)
        assertEquals(HostType.PC, fromArray.apps.first().hostType)
    }
}
