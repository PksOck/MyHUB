package si.jan.apphub.ui

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.serialization.encodeToString
import si.jan.apphub.data.HubRepository
import si.jan.apphub.launcher.AppLauncher
import si.jan.apphub.model.*
import si.jan.apphub.network.*

data class HubUiState(
    val config: HubConfig = HubConfig(version = 2),
    val probeStatuses: Map<String, ProbeStatus> = emptyMap(),
    val readings: Map<String, ProbeReading> = emptyMap(),
    val cachedIcons: Map<String, CachedAppIcon> = emptyMap(),
    val isVpnActive: Boolean = false,
    val hasNetwork: Boolean = false,
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null
) {
    val apps get() = config.apps
    val themePreference get() = config.theme
    val syncUrl get() = config.syncUrl
}

class HubViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = HubRepository(application)
    private val healthChecker = HealthChecker()
    private val iconFetcher = PwaIconFetcher(application)
    private val history = application.getSharedPreferences("probe-history", 0)
    private val connectivity = application.getSystemService(ConnectivityManager::class.java)
    private val _uiState = MutableStateFlow(HubUiState())
    val uiState = _uiState.asStateFlow()
    private val slots = Semaphore(4)
    private val iconSlots = Semaphore(3)
    private val running = mutableMapOf<String, Job>()
    private var expiry: Job? = null
    private var iconJob: Job? = null
    private val lastIconAttempt = mutableMapOf<String, Pair<String, Long>>()
    private var network: Network? = null
    private var foreground = false
    private var catalogReadFailed = false
    private val callback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = networkChanged()
        override fun onLost(network: Network) = networkChanged()
        private fun networkChanged() { viewModelScope.launch { updateNetwork() } }
    }

    init {
        val loaded = runCatching { repository.loadConfig() }
        catalogReadFailed = loaded.isFailure
        val config = loaded.getOrDefault(HubConfig(version = 2))
        val readings = config.apps.mapNotNull { app ->
            history.getString(app.id, null)?.let { raw ->
                runCatching { HubRepository.json.decodeFromString<ProbeReading>(raw) }.getOrNull()
                    ?.takeIf { it.url == app.url }?.let { app.id to it }
            }
        }.toMap()
        _uiState.value = HubUiState(config = config, cachedIcons = loadDiskIcons(config.apps), readings = readings,
            statusMessage = loaded.exceptionOrNull()?.let { "Branje kataloga ni uspelo: ${it.message}" })
        AppLauncher.syncDynamicShortcuts(application, config.apps)
        connectivity.registerDefaultNetworkCallback(callback)
    }

    fun onResume() {
        foreground = true
        updateNetwork()
        expire()
        probe(_uiState.value.apps, force = false)
        val now = System.currentTimeMillis()
        val missing = _uiState.value.apps.filter { app ->
            val previous = lastIconAttempt[app.id]
            app.id !in _uiState.value.cachedIcons && (previous?.first != app.url || now - previous.second !in 0 until 60_000)
        }
        if (network != null && missing.isNotEmpty() && iconJob?.isActive != true) fetchIconsInBackground(missing, false)
    }

    fun onPause() { foreground = false }

    override fun onCleared() {
        connectivity.unregisterNetworkCallback(callback)
        super.onCleared()
    }

    private fun updateNetwork() {
        val current = connectivity.activeNetwork
        val changed = current != network
        network = current
        _uiState.update { it.copy(hasNetwork = current != null,
            isVpnActive = TailscaleMonitor.isVpnActive(getApplication()),
            probeStatuses = if (changed) emptyMap() else it.probeStatuses) }
        if (changed) {
            running.values.toList().forEach { it.cancel() }
            running.clear()
            _uiState.update { it.copy(isRefreshing = false) }
            if (foreground) probe(_uiState.value.apps, force = false)
        }
    }

    fun refresh(apps: List<HubApp>) {
        updateNetwork()
        probe(apps, force = true)
    }

    private fun probe(apps: List<HubApp>, force: Boolean) {
        val active = network ?: return
        val state = _uiState.value
        for (app in apps) {
            if (running.containsKey(app.id)) continue
            if (!force && app.id in state.probeStatuses && state.readings[app.id]?.fresh(System.currentTimeMillis()) == true) continue
            val job = viewModelScope.launch(start = CoroutineStart.LAZY) {
                try {
                    val status = slots.withPermit { healthChecker.probe(app.url) }
                    if (!isActive || active != connectivity.activeNetwork ||
                        _uiState.value.apps.none { it.id == app.id && it.url == app.url }) return@launch
                    val reading = ProbeReading.from(app.url, status, System.currentTimeMillis())
                    history.edit().putString(app.id, HubRepository.json.encodeToString(reading)).apply()
                    _uiState.update { it.copy(readings = it.readings + (app.id to reading),
                        probeStatuses = it.probeStatuses + (app.id to status)) }
                    expire()
                } finally {
                    if (running[app.id] === coroutineContext[Job]) running.remove(app.id)
                    _uiState.update { it.copy(isRefreshing = running.isNotEmpty()) }
                }
            }
            running[app.id] = job
            _uiState.update { it.copy(isRefreshing = true) }
            job.start()
        }
    }

    private fun expire() {
        expiry?.cancel()
        val now = System.currentTimeMillis()
        _uiState.update { state -> state.copy(probeStatuses = state.probeStatuses.filterKeys { state.readings[it]?.fresh(now) == true }) }
        val state = _uiState.value
        val first = state.probeStatuses.keys.mapNotNull { state.readings[it]?.time }.minOrNull() ?: return
        expiry = viewModelScope.launch { delay((first + ProbeReading.FRESH_MS - now).coerceAtLeast(1)); expire() }
    }

    private fun store(config: HubConfig, bulk: Boolean = false): Boolean {
        val previous = _uiState.value.config
        if (catalogReadFailed && !bulk) {
            notifyMessage("Najprej obnovi katalog v nastavitvah.")
            return false
        }
        val next = config.withServers()
        try {
            if (bulk) repository.applyImport(previous, next, catalogReadFailed) else repository.saveConfig(next)
            catalogReadFailed = false
        } catch (e: Exception) {
            notifyMessage("Shranjevanje ni uspelo: ${e.message}")
            return false
        }
        val urls = next.apps.associate { it.id to it.url }
        val invalid = previous.apps.filter { urls[it.id] != it.url }.map { it.id }.toSet()
        invalid.forEach { id ->
            running.remove(id)?.cancel()
            lastIconAttempt.remove(id)
            history.edit().remove(id).apply()
            iconFetcher.deleteCachedIcon(id)
        }
        _uiState.update { it.copy(config = next, probeStatuses = it.probeStatuses - invalid,
            readings = it.readings - invalid, cachedIcons = it.cachedIcons - invalid) }
        AppLauncher.syncDynamicShortcuts(getApplication(), next.apps)
        return true
    }

    fun setThemePreference(preference: ThemePreference) { store(_uiState.value.config.copy(theme = preference)) }
    fun saveServer(server: HubServer): Boolean {
        val config = _uiState.value.config
        return store(config.copy(servers = config.servers.filterNot { it.id == server.id } + server))
    }

    fun removeEmptyServer(id: String): Boolean {
        val config = _uiState.value.config
        if (config.apps.any { it.serverId == id }) return false
        return store(config.copy(servers = config.servers.filterNot { it.id == id }))
    }

    fun saveApp(app: HubApp): Boolean {
        val config = _uiState.value.config
        val entries = if (config.apps.any { it.id == app.id }) config.apps.map { if (it.id == app.id) app else it }
            else config.apps + app
        if (!store(config.copy(apps = entries))) return false
        refresh(listOf(app))
        if (network != null) fetchIconsInBackground(listOf(app), false)
        return true
    }

    fun toggleFavorite(app: HubApp) {
        val config = _uiState.value.config
        store(config.copy(apps = config.apps.map { if (it.id == app.id) it.copy(favorite = !it.favorite) else it }))
    }

    fun deleteApp(id: String) {
        val config = _uiState.value.config
        store(config.copy(apps = config.apps.filterNot { it.id == id }))
    }

    fun moveAppWithinGroup(id: String, delta: Int) {
        val config = _uiState.value.config
        val apps = config.apps.toMutableList()
        val item = apps.firstOrNull { it.id == id } ?: return
        val indices = apps.indices.filter { apps[it].environment == item.environment && apps[it].favorite == item.favorite }
        val current = apps.indexOf(item)
        val other = indices.getOrNull(indices.indexOf(current) + delta) ?: return
        java.util.Collections.swap(apps, current, other)
        store(config.copy(apps = apps))
    }

    fun preview(raw: String, source: String? = null) = HubRepository.prepare(raw, _uiState.value.config, source)
    suspend fun download(url: String) = repository.download(url)
    fun previous() = CatalogImport(repository.previous(), replace = true)
    fun starter() = CatalogImport(_uiState.value.config.copy(apps = StarterApps.defaults(), servers = emptyList()).withServers(), replace = true)
    fun applyImport(plan: CatalogImport): Boolean {
        if (!store(plan.result(_uiState.value.config), bulk = true)) return false
        if (foreground) onResume()
        return true
    }

    fun exportConfigJson() = repository.exportJson(_uiState.value.config)
    fun refreshAllIcons() { fetchIconsInBackground(_uiState.value.apps, true, notifyOnDone = true) }
    fun notifyMessage(msg: String) { _uiState.update { it.copy(statusMessage = msg) } }
    fun clearMessage() { _uiState.update { it.copy(statusMessage = null) } }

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
                        val icon = iconSlots.withPermit {
                            lastIconAttempt[app.id] = app.url to System.currentTimeMillis()
                            iconFetcher.fetchAndCacheIcon(app, forceRefresh = forceRefresh)
                        }
                        if (icon != null && _uiState.value.apps.any { it.id == app.id && it.url == app.url }) {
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

}
