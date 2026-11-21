package si.jan.apphub.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import si.jan.apphub.data.HubRepository
import si.jan.apphub.launcher.AppLauncher
import si.jan.apphub.model.HubApp
import si.jan.apphub.model.HubConfig
import si.jan.apphub.model.HubLogic
import si.jan.apphub.model.ProbeStatus
import si.jan.apphub.model.StarterApps
import si.jan.apphub.model.ThemePreference
import si.jan.apphub.network.CachedAppIcon
import si.jan.apphub.network.HealthChecker
import si.jan.apphub.network.PwaIconFetcher
import si.jan.apphub.network.TailscaleMonitor

data class HubUiState(
    val apps: List<HubApp> = emptyList(),
    val probeStatuses: Map<String, ProbeStatus> = emptyMap(),
    val cachedIcons: Map<String, CachedAppIcon> = emptyMap(),
    val themePreference: ThemePreference = ThemePreference.AUTO,
    val isVpnActive: Boolean = false,
    val syncUrl: String = "",
    val isRefreshing: Boolean = false,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null
)

class HubViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = HubRepository(application)
    private val healthChecker = HealthChecker()
    private val iconFetcher = PwaIconFetcher(application)

    private val _uiState = MutableStateFlow(HubUiState())
    val uiState: StateFlow<HubUiState> = _uiState.asStateFlow()

    private var probeJob: Job? = null
    private var iconJob: Job? = null

    init {
        val config = repository.loadConfig()
        val preloadedIcons = loadDiskIcons(config.apps)
        _uiState.update {
            it.copy(
                apps = config.apps,
                cachedIcons = preloadedIcons,
                themePreference = config.theme,
                syncUrl = config.syncUrl,
                isVpnActive = TailscaleMonitor.isVpnActive(application)
            )
        }
        AppLauncher.syncDynamicShortcuts(application, config.apps)
        refreshAll(fetchMissingIcons = true)
    }

    fun onResume() {
        refreshAll(fetchMissingIcons = true)
    }

    fun refreshAll(fetchMissingIcons: Boolean = false) {
        val ctx = getApplication<Application>()
        val vpnActive = TailscaleMonitor.isVpnActive(ctx)
        val apps = _uiState.value.apps

        _uiState.update { state ->
            // Keep previously known status during refresh to avoid jarring flicker;
            // leave first-time entries blank (Idle) until first probe resolves.
            val nextStatuses = apps.associate { app ->
                app.id to (state.probeStatuses[app.id] ?: ProbeStatus.Idle)
            }
            state.copy(
                isVpnActive = vpnActive,
                isRefreshing = true,
                probeStatuses = nextStatuses
            )
        }

        probeJob?.cancel()
        probeJob = viewModelScope.launch {
            coroutineScope {
                apps.map { app ->
                    async {
                        val result = healthChecker.probe(app.url)
                        _uiState.update { state ->
                            state.copy(probeStatuses = state.probeStatuses + (app.id to result))
                        }
                    }
                }.awaitAll()
            }
            _uiState.update { it.copy(isRefreshing = false) }
        }

        if (fetchMissingIcons) {
            fetchIconsInBackground(apps = apps, forceRefresh = false)
        }
    }

    fun refreshAllIcons() {
        val apps = _uiState.value.apps
        _uiState.update { it.copy(statusMessage = "Osvežujem PWA ikone...") }
        fetchIconsInBackground(apps = apps, forceRefresh = true, notifyOnDone = true)
    }

    fun setThemePreference(preference: ThemePreference) {
        val state = _uiState.value
        val config = HubConfig(
            version = 1,
            syncUrl = state.syncUrl,
            theme = preference,
            apps = state.apps
        )
        repository.saveConfig(config)
        _uiState.update { it.copy(themePreference = preference) }
    }

    fun saveApp(app: HubApp) {
        val normalized = app.copy(
            name = app.name.trim(),
            url = HubLogic.normalizeUrl(app.url, app.hostType),
            note = app.note.trim()
        )
        val current = _uiState.value.apps
        val existing = current.firstOrNull { it.id == normalized.id }
        val urlChanged = existing != null && existing.url != normalized.url
        val updatedApps = if (existing != null) {
            current.map { if (it.id == normalized.id) normalized else it }
        } else {
            current + normalized
        }

        if (urlChanged) {
            iconFetcher.deleteCachedIcon(normalized.id)
            _uiState.update { it.copy(cachedIcons = it.cachedIcons - normalized.id) }
        }

        persistConfig(apps = updatedApps)
        probeSingleApp(normalized)
        fetchIconsInBackground(apps = listOf(normalized), forceRefresh = urlChanged || existing == null)
    }

    fun deleteApp(appId: String) {
        iconFetcher.deleteCachedIcon(appId)
        val updated = _uiState.value.apps.filterNot { it.id == appId }
        persistConfig(apps = updated)
        _uiState.update { state ->
            state.copy(
                probeStatuses = state.probeStatuses - appId,
                cachedIcons = state.cachedIcons - appId,
                statusMessage = "Aplikacija odstranjena"
            )
        }
    }

    fun moveAppWithinGroup(appId: String, delta: Int) {
        val current = _uiState.value.apps.toMutableList()
        val targetApp = current.firstOrNull { it.id == appId } ?: return
        val groupIndices = current.indices.filter { current[it].environment == targetApp.environment }
        val posInGroup = groupIndices.indexOfFirst { current[it].id == appId }
        val swapPosInGroup = posInGroup + delta
        if (posInGroup == -1 || swapPosInGroup !in groupIndices.indices) return

        val idxA = groupIndices[posInGroup]
        val idxB = groupIndices[swapPosInGroup]
        val temp = current[idxA]
        current[idxA] = current[idxB]
        current[idxB] = temp
        persistConfig(apps = current)
    }

    fun exportConfigJson(): String {
        val state = _uiState.value
        return repository.exportJson(
            HubConfig(
                version = 1,
                syncUrl = state.syncUrl,
                theme = state.themePreference,
                apps = state.apps
            )
        )
    }

    fun importConfigJson(rawJson: String): Boolean {
        val state = _uiState.value
        val result = repository.importJson(rawJson, state.syncUrl, state.themePreference)
        return result.fold(
            onSuccess = { config ->
                val diskIcons = loadDiskIcons(config.apps)
                _uiState.update {
                    it.copy(
                        apps = config.apps,
                        cachedIcons = diskIcons,
                        themePreference = config.theme,
                        syncUrl = config.syncUrl,
                        statusMessage = "Uvoženih ${config.apps.size} aplikacij"
                    )
                }
                AppLauncher.syncDynamicShortcuts(getApplication(), config.apps)
                refreshAll(fetchMissingIcons = true)
                true
            },
            onFailure = { err ->
                _uiState.update { it.copy(statusMessage = "Napaka pri uvozu: ${err.message}") }
                false
            }
        )
    }

    fun syncFromRemoteUrl(url: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val result = repository.syncFromRemoteUrl(url, _uiState.value.themePreference)
            result.fold(
                onSuccess = { config ->
                    val diskIcons = loadDiskIcons(config.apps)
                    _uiState.update {
                        it.copy(
                            apps = config.apps,
                            cachedIcons = diskIcons,
                            themePreference = config.theme,
                            syncUrl = config.syncUrl,
                            isSyncing = false,
                            statusMessage = "Sinhroniziranih ${config.apps.size} aplikacij"
                        )
                    }
                    AppLauncher.syncDynamicShortcuts(getApplication(), config.apps)
                    refreshAll(fetchMissingIcons = true)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isSyncing = false,
                            statusMessage = "Sinhronizacija ni uspela: ${err.message}"
                        )
                    }
                }
            )
        }
    }

    fun resetToStarterApps() {
        iconFetcher.clearAllCachedIcons()
        val starters = StarterApps.defaults()
        persistConfig(apps = starters)
        _uiState.update {
            it.copy(
                cachedIcons = emptyMap(),
                statusMessage = "Obnovljena predloga aplikacij"
            )
        }
        refreshAll(fetchMissingIcons = true)
    }

    fun notifyMessage(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun loadDiskIcons(apps: List<HubApp>): Map<String, CachedAppIcon> {
        val map = mutableMapOf<String, CachedAppIcon>()
        for (app in apps) {
            iconFetcher.loadCachedIcon(app.id, app.url)?.let { map[app.id] = it }
        }
        return map
    }

    private fun fetchIconsInBackground(
        apps: List<HubApp>,
        forceRefresh: Boolean,
        notifyOnDone: Boolean = false
    ) {
        iconJob?.cancel()
        iconJob = viewModelScope.launch {
            var updatedCount = 0
            coroutineScope {
                apps.map { app ->
                    async {
                        val icon = iconFetcher.fetchAndCacheIcon(app, forceRefresh = forceRefresh)
                        if (icon != null) {
                            updatedCount++
                            _uiState.update { state ->
                                state.copy(cachedIcons = state.cachedIcons + (app.id to icon))
                            }
                        }
                    }
                }.awaitAll()
            }
            AppLauncher.syncDynamicShortcuts(getApplication(), _uiState.value.apps)
            if (notifyOnDone) {
                _uiState.update {
                    it.copy(statusMessage = "PWA ikone osvežene ($updatedCount)")
                }
            }
        }
    }

    private fun persistConfig(apps: List<HubApp>) {
        val state = _uiState.value
        val config = HubConfig(
            version = 1,
            syncUrl = state.syncUrl,
            theme = state.themePreference,
            apps = apps
        )
        repository.saveConfig(config)
        _uiState.update { it.copy(apps = apps) }
        AppLauncher.syncDynamicShortcuts(getApplication(), apps)
    }

    private fun probeSingleApp(app: HubApp) {
        viewModelScope.launch {
            val status = healthChecker.probe(app.url)
            _uiState.update { it.copy(probeStatuses = it.probeStatuses + (app.id to status)) }
        }
    }
}
