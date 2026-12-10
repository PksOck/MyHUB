package si.jan.apphub.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material3.TextButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import si.jan.apphub.launcher.AppLauncher
import si.jan.apphub.model.HubServer
import si.jan.apphub.model.AppEnvironment
import si.jan.apphub.model.HubApp
import si.jan.apphub.model.HubLogic
import si.jan.apphub.model.ProbeStatus
import si.jan.apphub.model.ThemePreference
import si.jan.apphub.network.CachedAppIcon
import si.jan.apphub.network.TailscaleMonitor
import si.jan.apphub.ui.theme.DmSansFontFamily
import si.jan.apphub.ui.theme.IbmPlexMonoFontFamily
import si.jan.apphub.ui.theme.LocalMyHubPalette
import si.jan.apphub.ui.theme.NewsreaderFontFamily

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubScreen(viewModel: HubViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = LocalMyHubPalette.current
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedAppForSheet by remember { mutableStateOf<HubApp?>(null) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<HubApp?>(null) }
    var editingApp by remember { mutableStateOf<HubApp?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showJsonDialog by remember { mutableStateOf(false) }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    var serversTab by rememberSaveable { mutableStateOf(false) }
    var serverId by rememberSaveable { mutableStateOf<String?>(null) }
    var search by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var editServer by remember { mutableStateOf<HubServer?>(null) }
    val server = state.config.servers.find { it.id == serverId }
    val visible = remember(state.config, query) {
        val named = state.config.servers.filter { it.name.contains(query.trim(), true) }.map { it.id }.toSet()
        val matching = HubLogic.filterApps(state.apps, null, null, query).mapTo(hashSetOf()) { it.id }
        state.apps.filter { it.id in matching || it.serverId in named }.sortedByDescending { it.favorite }
    }
    BackHandler(enabled = search || serversTab) {
        when {
            search -> { search = false; query = "" }
            serverId != null -> serverId = null
            else -> serversTab = false
        }
    }

    Scaffold(
        containerColor = palette.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            MyHubTopBar(
                isVpnActive = state.isVpnActive,
                isRefreshing = state.isRefreshing,
                onVpnClick = { TailscaleMonitor.openTailscaleOrVpnSettings(context) },
                onRefreshClick = { viewModel.refresh(if (serversTab && server != null) state.apps.filter { it.serverId == server.id } else state.apps) },
                onSettingsClick = { showSettingsSheet = true }
            )
        }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                CatalogTab("Aplikacije", !serversTab) { serversTab = false; serverId = null }
                CatalogTab("Strežniki", serversTab) { serversTab = true; serverId = null; search = false; query = "" }
                Spacer(Modifier.weight(1f))
                if (!serversTab) IconButton(onClick = { search = !search; query = "" }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Iskanje")
                }
            }
            if (!state.hasNetwork) Text("Telefon je brez povezave", Modifier.padding(16.dp), color = palette.inkMuted)
            if (serversTab) {
                ServerList(state, server, onSelect = { serverId = it?.id }, onEdit = { editServer = it },
                    onOpen = { AppLauncher.openApp(context, it) }, onDetails = { selectedAppForSheet = it },
                    onRemoveEmpty = { if (viewModel.removeEmptyServer(it)) serverId = null })
            } else {
                if (search) OutlinedTextField(query, { query = it }, singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), label = { Text("Poišči aplikacijo ali strežnik") })
                if (visible.isEmpty()) {
                    Text(if (state.apps.isEmpty()) "Katalog je prazen" else "Ni zadetkov", Modifier.padding(16.dp))
                    if (state.apps.isEmpty()) TextButton(onClick = { showAddDialog = true }) { Text("Dodaj prvo aplikacijo") }
                }
                val minWidth = (74 * LocalDensity.current.fontScale.coerceAtLeast(1f)).dp
                LazyVerticalGrid(columns = GridCells.Adaptive(minWidth), contentPadding = PaddingValues(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    AppEnvironment.entries.forEach { environment ->
                        val group = visible.filter { it.environment == environment }
                        if (group.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "section:${environment.name}") {
                                SectionHeader(environment.label)
                            }
                            items(group, key = { "app:${it.id}" }) { app ->
                                AppGridTile(app, state.cachedIcons[app.id], state.probeStatuses[app.id] ?: ProbeStatus.Idle,
                                    onTap = { AppLauncher.openApp(context, app) }, onLongPress = { selectedAppForSheet = app })
                            }
                        }
                    }
                }
            }
        }
    }

    editServer?.let { target ->
        ServerEditor(target, onDismiss = { editServer = null }, onSave = {
            if (viewModel.saveServer(it)) { editServer = null; serverId = it.id }
        })
    }

    // Long-press app detail & actions Bottom Sheet
    selectedAppForSheet?.let { app ->
        val liveApp = state.apps.firstOrNull { it.id == app.id } ?: app
        val status = state.probeStatuses[liveApp.id] ?: ProbeStatus.Idle
        val cachedIcon = state.cachedIcons[liveApp.id]
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

        ModalBottomSheet(
            onDismissRequest = { selectedAppForSheet = null },
            sheetState = sheetState,
            containerColor = palette.surface,
            contentColor = palette.ink
        ) {
            AppActionSheetContent(
                app = liveApp,
                cachedIcon = cachedIcon,
                status = status,
                previous = state.readings[liveApp.id],
                onRetry = { viewModel.refresh(listOf(liveApp)) },
                onFavorite = { viewModel.toggleFavorite(liveApp) },
                isVpnActive = state.isVpnActive,
                onOpen = {
                    selectedAppForSheet = null
                    AppLauncher.openApp(context, liveApp)
                },
                onPin = {
                    selectedAppForSheet = null
                    val ok = AppLauncher.pinShortcutToHomeScreen(context, liveApp)
                    viewModel.notifyMessage(
                        if (ok) "Bližnjica za ${liveApp.name} pripravljena"
                        else "Ta zaganjalnik ne podpira pripenjanja bližnjic"
                    )
                },
                onEdit = {
                    selectedAppForSheet = null
                    editingApp = liveApp
                },
                onCopyUrl = {
                    copyToClipboard(context, liveApp.url)
                    selectedAppForSheet = null
                    viewModel.notifyMessage("URL kopiran")
                },
                onMoveLeft = { viewModel.moveAppWithinGroup(liveApp.id, -1) },
                onMoveRight = { viewModel.moveAppWithinGroup(liveApp.id, 1) },
                onDelete = {
                    selectedAppForSheet = null
                    deleteTarget = liveApp
                }
            )
        }
    }

    deleteTarget?.let { app ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Odstrani aplikacijo?") },
            text = { Text("${app.name} · ${app.url}") },
            confirmButton = { TextButton(onClick = { viewModel.deleteApp(app.id); deleteTarget = null }) { Text("Odstrani") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Prekliči") } }
        )
    }

    // Top Settings Bottom Sheet (Add app, Theme, JSON sync, Refresh PWA icons)
    if (showSettingsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSettingsSheet = false },
            sheetState = sheetState,
            containerColor = palette.surface,
            contentColor = palette.ink
        ) {
            SettingsSheetContent(
                currentTheme = state.themePreference,
                onAddApp = {
                    showSettingsSheet = false
                    showAddDialog = true
                },
                onSelectTheme = { pref ->
                    viewModel.setThemePreference(pref)
                },
                onOpenJson = {
                    showSettingsSheet = false
                    showJsonDialog = true
                },
                onRefreshIcons = {
                    showSettingsSheet = false
                    viewModel.refreshAllIcons()
                }
            )
        }
    }

    if (showAddDialog) {
        AppEditorDialog(
            servers = state.config.servers,
            initialApp = null,
            defaultServer = server,
            onDismiss = { showAddDialog = false },
            onSave = {
                if (viewModel.saveApp(it)) showAddDialog = false
            }
        )
    }

    editingApp?.let { target ->
        AppEditorDialog(
            servers = state.config.servers,
            initialApp = target,
            onDismiss = { editingApp = null },
            onSave = {
                if (viewModel.saveApp(it)) editingApp = null
            }
        )
    }

    if (showJsonDialog) {
        JsonSyncDialog(viewModel, state.config, onDismiss = { showJsonDialog = false })
    }
}

@Composable
private fun MyHubTopBar(
    isVpnActive: Boolean,
    isRefreshing: Boolean,
    onVpnClick: () -> Unit,
    onRefreshClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val palette = LocalMyHubPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.background)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = buildAnnotatedString {
                        withStyle(
                            SpanStyle(
                                fontFamily = NewsreaderFontFamily,
                                fontWeight = FontWeight.Medium,
                                color = palette.ink
                            )
                        ) {
                            append("My")
                        }
                        withStyle(
                            SpanStyle(
                                fontFamily = NewsreaderFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontStyle = FontStyle.Italic,
                                color = palette.accent
                            )
                        ) {
                            append("Hub")
                        }
                    },
                    fontSize = 22.sp,
                    letterSpacing = (-0.4).sp
                )

                // Quiet VPN pill with full 48dp minimum touch height via Box wrapper
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable(onClick = onVpnClick),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.border, RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isVpnActive) palette.statusOnline else palette.statusOffline
                                )
                        )
                        Text(
                            text = if (isVpnActive) "VPN" else "Brez VPN",
                            color = palette.inkMuted,
                            fontFamily = DmSansFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onRefreshClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = palette.inkMuted
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Osveži stanje",
                            tint = palette.inkMuted,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onSettingsClick,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Nastavitve",
                        tint = palette.inkMuted,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = palette.border)
    }
}

@Composable
private fun SectionHeader(
    title: String,
    topSpacing: Dp = 0.dp
) {
    val palette = LocalMyHubPalette.current
    Text(
        text = title,
        color = palette.inkMuted,
        fontFamily = DmSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.2.sp,
        modifier = Modifier.padding(top = topSpacing, bottom = 2.dp, start = 2.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppGridTile(
    app: HubApp,
    cachedIcon: CachedAppIcon?,
    status: ProbeStatus,
    onTap: () -> Unit,
    onLongPress: () -> Unit
) {
    val palette = LocalMyHubPalette.current
    val accessibilityStatus = when (status) {
        is ProbeStatus.Online -> "dosegljivo"
        is ProbeStatus.Offline -> "nedosegljivo"
        ProbeStatus.Checking, ProbeStatus.Idle -> "nepreverjeno"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onTap,
                onLongClick = onLongPress
            )
            .semantics(mergeDescendants = true) {
                contentDescription = "${app.name}, ${app.environment.label}, $accessibilityStatus"
            }
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(58.dp),
            contentAlignment = Alignment.Center
        ) {
            AppIconTile(
                app = app,
                cachedIcon = cachedIcon,
                size = 56.dp,
                cornerRadius = 16.dp
            )

            // Crisp flat 10dp status dot with opaque 2.5dp cutout ring in screen background color
            val dotColor = when (status) {
                is ProbeStatus.Online -> palette.statusOnline
                is ProbeStatus.Offline -> palette.statusOffline
                ProbeStatus.Idle, ProbeStatus.Checking -> null
            }
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(15.dp)
                        .clip(CircleShape)
                        .background(palette.background)
                        .padding(2.5.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
            }
        }

        Spacer(modifier = Modifier.height(7.dp))

        Text(
            text = app.name,
            color = palette.ink,
            fontFamily = DmSansFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 12.5.sp,
            lineHeight = 15.5.sp,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun AppIconTile(
    app: HubApp,
    cachedIcon: CachedAppIcon?,
    size: Dp,
    cornerRadius: Dp
) {
    val palette = LocalMyHubPalette.current
    val shape = RoundedCornerShape(cornerRadius)

    if (cachedIcon != null) {
        val imageBitmap = remember(cachedIcon.bitmap) { cachedIcon.bitmap.asImageBitmap() }
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(palette.surface)
                .border(1.dp, palette.border, shape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = if (cachedIcon.isMaskable) ContentScale.Crop else ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (cachedIcon.isMaskable) Modifier else Modifier.padding(8.dp))
            )
        }
    } else {
        val (first, second) = remember(app.name) { HubLogic.monogramFor(app.name) }
        Box(
            modifier = Modifier
                .size(size)
                .clip(shape)
                .background(palette.monogramBg)
                .border(1.dp, palette.border, shape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(
                        SpanStyle(
                            fontFamily = NewsreaderFontFamily,
                            fontWeight = FontWeight.Medium,
                            color = palette.monogramFg
                        )
                    ) {
                        append(first)
                    }
                    if (second.isNotEmpty()) {
                        withStyle(
                            SpanStyle(
                                fontFamily = NewsreaderFontFamily,
                                fontWeight = FontWeight.Normal,
                                fontStyle = FontStyle.Italic,
                                color = palette.monogramFg
                            )
                        ) {
                            append(second)
                        }
                    }
                },
                fontSize = if (size >= 52.dp) 22.sp else 18.sp,
                letterSpacing = (-0.5).sp
            )
        }
    }
}

@Composable
private fun AppActionSheetContent(
    app: HubApp,
    cachedIcon: CachedAppIcon?,
    status: ProbeStatus,
    previous: si.jan.apphub.network.ProbeReading?,
    onRetry: () -> Unit,
    onFavorite: () -> Unit,
    isVpnActive: Boolean,
    onOpen: () -> Unit,
    onPin: () -> Unit,
    onEdit: () -> Unit,
    onCopyUrl: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = LocalMyHubPalette.current
    val (statusText, statusColor) = when (status) {
        is ProbeStatus.Online -> "Dosegljivo · HTTP ${status.httpCode}" to palette.statusOnline
        is ProbeStatus.Offline -> {
            val label = if (app.hostType.requiresTailscale && !isVpnActive && !status.isTlsError) {
                "VPN ni aktiven (${status.reason})"
            } else {
                status.reason
            }
            label to palette.statusOffline
        }
        ProbeStatus.Checking -> "Preverjam..." to palette.inkMuted
        ProbeStatus.Idle -> "Nepreverjeno" to palette.inkMuted
    }

    val iconSourceText = cachedIcon?.sourceLabel ?: "Generični monogram"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            AppIconTile(app = app, cachedIcon = cachedIcon, size = 48.dp, cornerRadius = 14.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = app.name,
                    color = palette.ink,
                    fontFamily = DmSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = app.url,
                    color = palette.inkMuted,
                    fontFamily = IbmPlexMonoFontFamily,
                    fontSize = 11.5.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Status & Icon source card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(palette.background)
                .border(1.dp, palette.border, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${app.environment.label} · ${app.hostType.label} · $iconSourceText",
                color = palette.inkMuted,
                fontSize = 11.5.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Text(
                    text = statusText,
                    color = statusColor,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.5.sp
                )
            }
        }

        if (previous != null) {
            val suffix = if (status == ProbeStatus.Idle) " · prejšnji rezultat: " +
                (previous.code?.let { "HTTP $it" } ?: previous.error.orEmpty()) else ""
            Text("Zadnja meritev · ${readingTime(previous)}$suffix", color = palette.inkMuted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onRetry) { Text("Preveri naslov") }
            TextButton(onClick = onFavorite) { Text(if (app.favorite) "Odstrani iz priljubljenih" else "Med priljubljene") }
        }
        // Primary actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onPin,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                    brush = SolidColor(palette.border)
                ),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.ink)
            ) {
                Text("Pripni na zaslon", fontWeight = FontWeight.Medium)
            }
            Button(
                onClick = onOpen,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.primaryButtonBg,
                    contentColor = palette.primaryButtonFg
                )
            ) {
                Text("Odpri", fontWeight = FontWeight.SemiBold)
            }
        }

        // Secondary actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onEdit,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(10.dp),
                border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                    brush = SolidColor(palette.border)
                ),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.ink)
            ) {
                Text("Uredi", fontSize = 12.5.sp)
            }
            OutlinedButton(
                onClick = onCopyUrl,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(10.dp),
                border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                    brush = SolidColor(palette.border)
                ),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.ink)
            ) {
                Text("Kopiraj URL", fontSize = 12.5.sp)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onMoveLeft,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(10.dp),
                border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                    brush = SolidColor(palette.border)
                ),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.inkMuted)
            ) {
                Text("← Premakni", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onMoveRight,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(10.dp),
                border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                    brush = SolidColor(palette.border)
                ),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.inkMuted)
            ) {
                Text("Premakni →", fontSize = 12.sp)
            }
            OutlinedButton(
                onClick = onDelete,
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp),
                shape = RoundedCornerShape(10.dp),
                border = ButtonDefaults.outlinedButtonBorder(enabled = true).copy(
                    brush = SolidColor(palette.border)
                ),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = palette.statusOffline)
            ) {
                Text("Izbriši", fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
    }
}

@Composable
private fun SettingsSheetContent(
    currentTheme: ThemePreference,
    onAddApp: () -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onOpenJson: () -> Unit,
    onRefreshIcons: () -> Unit
) {
    val palette = LocalMyHubPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Nastavitve",
            color = palette.ink,
            fontFamily = NewsreaderFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 22.sp
        )

        SettingsRowItem(
            title = "Dodaj novo aplikacijo",
            subtitle = "Ime, URL (MagicDNS ali Web), Produkcija / Razvoj",
            leadingIcon = Icons.Rounded.Add,
            accentLeading = true,
            onClick = onAddApp
        )

        // Theme selector
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.background)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Tema videza",
                color = palette.ink,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemePreference.entries.forEach { option ->
                    val selected = currentTheme == option
                    Surface(
                        onClick = { onSelectTheme(option) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) palette.primaryButtonBg else palette.surface,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            if (selected) palette.primaryButtonBg else palette.border
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 4.dp)) {
                            Text(
                                text = when (option) {
                                    ThemePreference.AUTO -> "Samodejno"
                                    ThemePreference.BOTANICAL_LINEN -> "Linen"
                                    ThemePreference.MIDNIGHT_SLATE -> "Midnight"
                                },
                                color = if (selected) palette.primaryButtonFg else palette.ink,
                                fontWeight = FontWeight.Medium,
                                fontSize = 12.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        SettingsRowItem(
            title = "Katalog in kopije",
            subtitle = "Uvoz, izvoz in obnova kataloga",
            leadingIcon = Icons.Rounded.DataObject,
            onClick = onOpenJson
        )

        SettingsRowItem(
            title = "Osveži vse PWA ikone",
            subtitle = "Ponovno preberi manifeste in predpomnilnik ikon",
            leadingIcon = Icons.Rounded.Image,
            onClick = onRefreshIcons
        )

        Text(
            text = "Namig: 1 tap odpre aplikacijo, dolg pritisk na ikono odpre urejanje in pripenjanje na domači zaslon.",
            color = palette.inkMuted,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun SettingsRowItem(
    title: String,
    subtitle: String,
    leadingIcon: androidx.compose.ui.graphics.vector.ImageVector,
    accentLeading: Boolean = false,
    onClick: () -> Unit
) {
    val palette = LocalMyHubPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 56.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.background)
            .border(1.dp, palette.border, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = leadingIcon,
            contentDescription = null,
            tint = if (accentLeading) palette.accent else palette.inkMuted,
            modifier = Modifier.size(21.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = palette.ink,
                fontWeight = FontWeight.Medium,
                fontSize = 14.sp
            )
            Text(
                text = subtitle,
                color = palette.inkMuted,
                fontSize = 11.5.sp
            )
        }
        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = palette.inkMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("URL", text))
}
