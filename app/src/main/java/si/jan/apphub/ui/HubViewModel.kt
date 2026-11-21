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
import si.jan.apphub.model.AppEnvironment
import si.jan.apphub.model.HostType
import si.jan.apphub.model.HubApp
import si.jan.apphub.model.HubConfig
import si.jan.apphub.model.HubLogic
import si.jan.apphub.model.ProbeStatus
import si.jan.apphub.model.StarterApps
import si.jan.apphub.network.HealthChecker
import si.jan.apphub.network.TailscaleMonitor

data class HubUiState(
    val apps: List<HubApp> = emptyList(),
    val probeStatuses: Map<String, ProbeStatus> = emptyMap(),
    val hostFilter: HostType? = null,
    val envFilter: AppEnvironment? = null,
    val searchQuery: String = "",
    val isVpnActive: Boolean = false,
    val isTailscaleInstalled: Boolean = false,
    val syncUrl: String = "",
    val isRefreshing: Boolean = false,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null
) {
    val visibleApps: List<HubApp>
        get() = HubLogic.filterApps(apps, hostFilter, envFilter, searchQuery)
}

class HubViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = HubRepository(application)
    private val healthChecker = HealthChecker()

    private val _uiState = MutableStateFlow(HubUiState())
    val uiState: StateFlow<HubUiState> = _uiState.asStateFlow()

    private var probeJob: Job? = null

    init {
        val config = repository.loadConfig()
        _uiState.update {
            it.copy(
                apps = config.apps,
                syncUrl = config.syncUrl,
                isVpnActive = TailscaleMonitor.isVpnActive(application),
                isTailscaleInstalled = TailscaleMonitor.isTailscaleInstalled(application)
            )
        }
        AppLauncher.syncDynamicShortcuts(application, config.apps)
        refreshAll()
    }

    fun onResume() {
        refreshAll()
    }

    fun refreshAll() {
        val ctx = getApplication<Application>()
        val vpnActive = TailscaleMonitor.isVpnActive(ctx)
        val tsInstalled = TailscaleMonitor.isTailscaleInstalled(ctx)
        val apps = _uiState.value.apps

        _uiState.update { state ->
            state.copy(
                isVpnActive = vpnActive,
                isTailscaleInstalled = tsInstalled,
                isRefreshing = true,
                probeStatuses = apps.associate { it.id to ProbeStatus.Checking }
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
    }

    fun setHostFilter(hostType: HostType?) {
        _uiState.update { it.copy(hostFilter = hostType) }
    }

    fun setEnvFilter(env: AppEnvironment?) {
        _uiState.update { it.copy(envFilter = if (it.envFilter == env) null else env) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun saveApp(app: HubApp) {
        val normalized = app.copy(
            name = app.name.trim(),
            url = HubLogic.normalizeUrl(app.url, app.hostType),
            note = app.note.trim()
        )
        val current = _uiState.value.apps
        val exists = current.any { it.id == normalized.id }
        val updatedApps = if (exists) {
            current.map { if (it.id == normalized.id) normalized else it }
        } else {
            current + normalized
        }
        persistApps(updatedApps)
        probeSingleApp(normalized)
    }

    fun deleteApp(appId: String) {
        val updated = _uiState.value.apps.filterNot { it.id == appId }
        persistApps(updated)
        _uiState.update { state ->
            state.copy(
                probeStatuses = state.probeStatuses - appId,
                statusMessage = "Aplikacija odstranjena"
            )
        }
    }

    fun toggleFavorite(appId: String) {
        val updated = _uiState.value.apps.map {
            if (it.id == appId) it.copy(favorite = !it.favorite) else it
        }
        persistApps(updated)
    }

    fun moveApp(appId: String, delta: Int) {
        val current = _uiState.value.apps.toMutableList()
        val index = current.indexOfFirst { it.id == appId }
        val target = index + delta
        if (index != -1 && target in current.indices) {
            val item = current.removeAt(index)
            current.add(target, item)
            persistApps(current)
        }
    }

    fun exportConfigJson(): String {
        val state = _uiState.value
        return repository.exportJson(
            HubConfig(version = 1, syncUrl = state.syncUrl, apps = state.apps)
        )
    }

    fun importConfigJson(rawJson: String): Boolean {
        val result = repository.importJson(rawJson, _uiState.value.syncUrl)
        return result.fold(
            onSuccess = { config ->
                _uiState.update {
                    it.copy(
                        apps = config.apps,
                        syncUrl = config.syncUrl,
                        statusMessage = "Uvoženih ${config.apps.size} aplikacij"
                    )
                }
                AppLauncher.syncDynamicShortcuts(getApplication(), config.apps)
                refreshAll()
                true
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(statusMessage = "Napaka pri uvozu: ${err.message}")
                }
                false
            }
        )
    }

    fun syncFromRemoteUrl(url: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val result = repository.syncFromRemoteUrl(url)
            result.fold(
                onSuccess = { config ->
                    _uiState.update {
                        it.copy(
                            apps = config.apps,
                            syncUrl = config.syncUrl,
                            isSyncing = false,
                            statusMessage = "Sinhroniziranih ${config.apps.size} aplikacij"
                        )
                    }
                    AppLauncher.syncDynamicShortcuts(getApplication(), config.apps)
                    refreshAll()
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
        val starters = StarterApps.defaults()
        persistApps(starters)
        _uiState.update { it.copy(statusMessage = "Obnovljena predloga aplikacij") }
        refreshAll()
    }

    fun notifyMessage(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun persistApps(apps: List<HubApp>) {
        val config = HubConfig(version = 1, syncUrl = _uiState.value.syncUrl, apps = apps)
        repository.saveConfig(config)
        _uiState.update { it.copy(apps = apps) }
        AppLauncher.syncDynamicShortcuts(getApplication(), apps)
    }

    private fun probeSingleApp(app: HubApp) {
        viewModelScope.launch {
            _uiState.update { it.copy(probeStatuses = it.probeStatuses + (app.id to ProbeStatus.Checking)) }
            val status = healthChecker.probe(app.url)
            _uiState.update { it.copy(probeStatuses = it.probeStatuses + (app.id to status)) }
        }
    }
}
