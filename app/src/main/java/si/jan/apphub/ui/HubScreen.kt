package si.jan.apphub.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import si.jan.apphub.launcher.AppLauncher
import si.jan.apphub.model.AppEnvironment
import si.jan.apphub.model.HostType
import si.jan.apphub.model.HubApp
import si.jan.apphub.model.HubLogic
import si.jan.apphub.model.ProbeStatus
import si.jan.apphub.network.TailscaleMonitor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubScreen(viewModel: HubViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }

    var editingApp by remember { mutableStateOf<HubApp?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showJsonDialog by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "AppHub",
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleLarge
                        )
                        TailscalePill(
                            isVpnActive = state.isVpnActive,
                            onClick = { TailscaleMonitor.openTailscaleOrVpnSettings(context) }
                        )
                    }
                },
                actions = {
                    IconButton(onClick = {
                        showSearch = !showSearch
                        if (!showSearch) viewModel.setSearchQuery("")
                    }) {
                        Icon(
                            imageVector = if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = "Iskanje"
                        )
                    }
                    IconButton(onClick = { viewModel.refreshAll() }) {
                        if (state.isRefreshing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Osveži stanje"
                            )
                        }
                    }
                    IconButton(onClick = { showJsonDialog = true }) {
                        Icon(
                            imageVector = Icons.Rounded.DataObject,
                            contentDescription = "JSON konfiguracija"
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Dodaj aplikacijo")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (showSearch) {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = viewModel::setSearchQuery,
                    placeholder = { Text("Išči aplikacijo, port ali URL...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            // Host & Environment filter strip
            FilterStrip(
                apps = state.apps,
                statuses = state.probeStatuses,
                selectedHost = state.hostFilter,
                selectedEnv = state.envFilter,
                onSelectHost = viewModel::setHostFilter,
                onSelectEnv = viewModel::setEnvFilter
            )

            val visible = state.visibleApps
            if (visible.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Ni aplikacij za izbran filter.\nTapni + za dodajanje nove povezave.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visible, key = { it.id }) { app ->
                        AppCard(
                            app = app,
                            status = state.probeStatuses[app.id] ?: ProbeStatus.Idle,
                            isVpnActive = state.isVpnActive,
                            onLaunch = { AppLauncher.openApp(context, app) },
                            onLaunchExternal = {
                                AppLauncher.openApp(context, app, forceExternalBrowser = true)
                            },
                            onPinShortcut = {
                                val ok = AppLauncher.pinShortcutToHomeScreen(context, app)
                                viewModel.notifyMessage(
                                    if (ok) "Bližnjica za ${app.name} pripravljena"
                                    else "Ta zaganjalnik ne podpira pripenjanja bližnjic"
                                )
                            },
                            onToggleFavorite = { viewModel.toggleFavorite(app.id) },
                            onEdit = { editingApp = app },
                            onCopyUrl = {
                                clipboard.setText(AnnotatedString(app.url))
                                viewModel.notifyMessage("URL kopiran")
                            },
                            onMoveUp = { viewModel.moveApp(app.id, -1) },
                            onMoveDown = { viewModel.moveApp(app.id, 1) },
                            onDelete = { viewModel.deleteApp(app.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AppEditorDialog(
            initialApp = null,
            onDismiss = { showAddDialog = false },
            onSave = {
                viewModel.saveApp(it)
                showAddDialog = false
            }
        )
    }

    editingApp?.let { target ->
        AppEditorDialog(
            initialApp = target,
            onDismiss = { editingApp = null },
            onSave = {
                viewModel.saveApp(it)
                editingApp = null
            }
        )
    }

    if (showJsonDialog) {
        JsonSyncDialog(
            initialSyncUrl = state.syncUrl,
            currentJson = viewModel.exportConfigJson(),
            isSyncing = state.isSyncing,
            onSyncFromUrl = viewModel::syncFromRemoteUrl,
            onImportJson = viewModel::importConfigJson,
            onResetStarter = viewModel::resetToStarterApps,
            onCopied = { viewModel.notifyMessage("JSON kopiran v odložišče") },
            onDismiss = { showJsonDialog = false }
        )
    }
}

@Composable
private fun TailscalePill(
    isVpnActive: Boolean,
    onClick: () -> Unit
) {
    val bgColor = if (isVpnActive) Color(0xFF065F46) else Color(0xFF78350F)
    val fgColor = if (isVpnActive) Color(0xFFA7F3D0) else Color(0xFFFDE68A)
    val dotColor = if (isVpnActive) Color(0xFF34D399) else Color(0xFFFBBF24)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = bgColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Icon(
                imageVector = Icons.Rounded.VpnKey,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = if (isVpnActive) "Tailscale" else "Tailscale OFF",
                color = fgColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun FilterStrip(
    apps: List<HubApp>,
    statuses: Map<String, ProbeStatus>,
    selectedHost: HostType?,
    selectedEnv: AppEnvironment?,
    onSelectHost: (HostType?) -> Unit,
    onSelectEnv: (AppEnvironment?) -> Unit
) {
    fun countLabel(host: HostType?): String {
        val subset = if (host == null) apps else apps.filter { it.hostType == host }
        val online = subset.count { statuses[it.id] is ProbeStatus.Online }
        val base = host?.label ?: "Vse"
        return if (subset.isEmpty()) base else "$base $online/${subset.size}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilterChip(
            selected = selectedHost == null,
            onClick = { onSelectHost(null) },
            label = { Text(countLabel(null)) }
        )
        HostType.entries.forEach { host ->
            FilterChip(
                selected = selectedHost == host,
                onClick = { onSelectHost(if (selectedHost == host) null else host) },
                label = { Text(countLabel(host)) }
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        FilterChip(
            selected = selectedEnv == AppEnvironment.PROD,
            onClick = { onSelectEnv(AppEnvironment.PROD) },
            label = { Text("PROD") }
        )
        FilterChip(
            selected = selectedEnv == AppEnvironment.DEV,
            onClick = { onSelectEnv(AppEnvironment.DEV) },
            label = { Text("DEV") }
        )
    }
}

@Composable
private fun AppCard(
    app: HubApp,
    status: ProbeStatus,
    isVpnActive: Boolean,
    onLaunch: () -> Unit,
    onLaunchExternal: () -> Unit,
    onPinShortcut: () -> Unit,
    onToggleFavorite: () -> Unit,
    onEdit: () -> Unit,
    onCopyUrl: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val accent = HubIcons.parseComposeColor(app.colorHex)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onLaunch)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // App icon badge
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = HubIcons.resolve(app.iconKey),
                    contentDescription = app.name,
                    tint = accent,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = app.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (app.favorite) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = "Priljubljena",
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                    if (app.environment != AppEnvironment.NONE) {
                        EnvBadge(app.environment)
                    }
                    HostBadge(app.hostType)
                }

                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = HubLogic.extractDisplayHost(app.url),
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(5.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusIndicator(
                        status = status,
                        needsTailscaleHint = app.hostType.requiresTailscale && !isVpnActive
                    )
                    if (app.note.isNotBlank()) {
                        Text(
                            text = "• ${app.note}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Možnosti",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Pripni na domači zaslon") },
                        leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onPinShortcut()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (app.favorite) "Odstrani iz priljubljenih" else "Dodaj med priljubljene") },
                        leadingIcon = {
                            Icon(
                                if (app.favorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onToggleFavorite()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Uredi") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onEdit()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Odpri v brskalniku") },
                        leadingIcon = { Icon(Icons.Rounded.OpenInBrowser, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onLaunchExternal()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Kopiraj URL") },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onCopyUrl()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Premakni gor") },
                        leadingIcon = { Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onMoveUp()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Premakni dol") },
                        leadingIcon = { Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onMoveDown()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Izbriši", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun EnvBadge(env: AppEnvironment) {
    val (bg, fg) = when (env) {
        AppEnvironment.PROD -> Color(0xFF065F46) to Color(0xFF6EE7B7)
        AppEnvironment.DEV -> Color(0xFF78350F) to Color(0xFFFCD34D)
        AppEnvironment.NONE -> return
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = env.label,
            color = fg,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 12.sp
        )
    }
}

@Composable
private fun HostBadge(hostType: HostType) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = hostType.shortLabel,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 12.sp
        )
    }
}

@Composable
private fun StatusIndicator(
    status: ProbeStatus,
    needsTailscaleHint: Boolean
) {
    val (dotColor, label) = when (status) {
        ProbeStatus.Idle -> Color(0xFF64748B) to "Pripravljeno"
        ProbeStatus.Checking -> Color(0xFF38BDF8) to "Preverjam..."
        is ProbeStatus.Online -> {
            val suffix = if (status.selfSigned) " (HTTPS)" else ""
            Color(0xFF10B981) to "${status.latencyMs} ms$suffix"
        }
        is ProbeStatus.Offline -> {
            val msg = if (needsTailscaleHint) "Vklopi Tailscale" else status.reason
            Color(0xFFEF4444) to msg
        }
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = dotColor,
            fontWeight = FontWeight.Medium
        )
    }
}
