package com.notifybridge.app.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.notifybridge.app.BuildConfig
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.util.ReleaseInfo
import com.notifybridge.app.core.util.UpdateChecker
import com.notifybridge.app.ui.liquid.LiquidBottomTab
import com.notifybridge.app.ui.liquid.LiquidBottomTabs
import com.notifybridge.app.ui.liquid.dockProgressToPage
import com.notifybridge.app.ui.screens.ChannelEditDialog
import com.notifybridge.app.ui.screens.ChannelsScreen
import com.notifybridge.app.ui.screens.DashboardScreen
import com.notifybridge.app.ui.screens.LogsScreen
import com.notifybridge.app.ui.screens.SettingsScreen
import com.notifybridge.app.ui.theme.LiquidDialogSurface
import com.notifybridge.app.ui.theme.StatusPill
import com.notifybridge.app.ui.theme.bridgeColors
import kotlinx.coroutines.launch

enum class AppTab(val label: String, val icon: ImageVector) {
    DASHBOARD("概览", Icons.Rounded.Dashboard),
    CHANNELS("通道", Icons.Rounded.Hub),
    LOGS("记录", Icons.Rounded.History),
    SETTINGS("设置", Icons.Rounded.Settings),
}

private data class ChannelEditorState(
    val initialType: ChannelType,
    val editingChannel: ChannelConfig? = null,
)

@Composable
fun NotifyBridgeRoot(
    viewModel: MainViewModel,
    onRequestPostNotifications: () -> Unit,
    onRequestReceiveSms: () -> Unit,
) {
    val c = bridgeColors
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    val channels by viewModel.channels.collectAsState()
    val logs by viewModel.logs.collectAsState()
    val listenerConnected by viewModel.listenerConnected.collectAsState()
    val receiveSnapshot by viewModel.receiveSnapshot.collectAsState()
    val permissionStatus by viewModel.permissionStatus.collectAsState()
    val romTip by viewModel.romTip.collectAsState()
    val installedApps by viewModel.installedApps.collectAsState()
    val isLoadingApps by viewModel.isLoadingApps.collectAsState()
    val testingChannelId by viewModel.testingChannelId.collectAsState()
    val isSendingTest by viewModel.isSendingTest.collectAsState()
    val bannerMessage by viewModel.bannerMessage.collectAsState()
    val availableUpdate by viewModel.availableUpdate.collectAsState()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsState()
    val updateDownloadProgress by viewModel.updateDownloadProgress.collectAsState()

    val pagerState = rememberPagerState(initialPage = 0) { AppTab.entries.size }
    val pagerScope = rememberCoroutineScope()
    var editorState by remember { mutableStateOf<ChannelEditorState?>(null) }

    val quickScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanned = result.data?.getStringExtra(QrScanActivity.EXTRA_QR_CONTENT).orEmpty()
            if (scanned.isNotBlank()) {
                viewModel.pairAndroidRelayFromCode(scanned)
            }
        }
    }

    fun navigateToTab(index: Int) {
        val target = index.coerceIn(0, AppTab.entries.lastIndex)
        pagerScope.launch {
            pagerState.animateScrollToPage(
                page = target,
                animationSpec = spring(dampingRatio = 0.86f, stiffness = 520f),
            )
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    // Single LayerBackdrop reserved exclusively for the official LiquidBottomTabs dock so scrolling
    // and tab switches stay locked at 120fps with zero redundant backdrop double-recording.
    val contentBackdrop = rememberLayerBackdrop()

    LaunchedEffect(bannerMessage) {
        val message = bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(
            message = message,
            duration = SnackbarDuration.Short,
        )
        viewModel.consumeBannerMessage()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.canvas),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(contentBackdrop),
        ) {
            LiquidGlassBackdrop(
                isDark = c.isDark,
                modifier = Modifier.fillMaxSize(),
            )

            // Keep all 4 lightweight tabs warm (beyondViewportPageCount = 3) so switching and
            // dragging the Dock droplet track your finger instantaneously with zero cold-compose lag.
            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = AppTab.entries.size - 1,
                userScrollEnabled = true,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .imePadding(),
            ) { page ->
                when (AppTab.entries[page]) {
                    AppTab.DASHBOARD -> DashboardScreen(
                        settings = settings,
                        channels = channels,
                        logs = logs,
                        listenerConnected = listenerConnected,
                        receiveSnapshot = receiveSnapshot,
                        permissionStatus = permissionStatus,
                        isSendingTest = isSendingTest,
                        onToggleMasterForwarding = viewModel::toggleMasterForwarding,
                        onRequestPostNotifications = onRequestPostNotifications,
                        onSendTestNotification = viewModel::sendTestNotification,
                        onRebindListener = viewModel::rebindListenerService,
                        onNavigateToChannels = { navigateToTab(AppTab.CHANNELS.ordinal) },
                        onNavigateToLogs = { navigateToTab(AppTab.LOGS.ordinal) },
                        onNavigateToSettings = { navigateToTab(AppTab.SETTINGS.ordinal) },
                    )

                    AppTab.CHANNELS -> ChannelsScreen(
                        channels = channels,
                        testingChannelId = testingChannelId,
                        onAddBark = {
                            editorState = ChannelEditorState(initialType = ChannelType.BARK)
                        },
                        onScanPairAndroid = {
                            quickScanLauncher.launch(Intent(context, QrScanActivity::class.java))
                        },
                        onAddWebhook = {
                            editorState = ChannelEditorState(initialType = ChannelType.WEBHOOK)
                        },
                        onEditChannel = { channel ->
                            editorState = ChannelEditorState(
                                initialType = channel.type,
                                editingChannel = channel,
                            )
                        },
                        onDeleteChannel = { channel ->
                            viewModel.deleteChannel(channel.id, channel.name)
                        },
                        onToggleChannel = viewModel::toggleChannel,
                        onTestChannel = viewModel::testChannel,
                    )

                    AppTab.LOGS -> LogsScreen(
                        logs = logs,
                        onClearLogs = viewModel::clearLogs,
                    )

                    AppTab.SETTINGS -> SettingsScreen(
                        settings = settings,
                        permissionStatus = permissionStatus,
                        receiveSnapshot = receiveSnapshot,
                        romTip = romTip,
                        installedApps = installedApps,
                        isLoadingApps = isLoadingApps,
                        isCheckingUpdate = isCheckingUpdate,
                        onLoadInstalledApps = viewModel::loadInstalledApps,
                        onUpdateThemeMode = viewModel::setThemeMode,
                        onUpdateSettings = viewModel::updateFilterSettings,
                        onUpdateGlobalPackageFilter = viewModel::updateGlobalPackageFilter,
                        onToggleKeepAlive = viewModel::toggleKeepAlive,
                        onToggleHideKeepAliveNotification = viewModel::toggleHideKeepAliveNotification,
                        onToggleReceiveEnabled = viewModel::toggleReceiveEnabled,
                        onRegenerateReceivePairing = viewModel::regenerateReceivePairing,
                        onUpdateReceiveServerUrl = viewModel::updateReceiveServerUrl,
                        onReconnectReceiver = viewModel::reconnectReceiver,
                        onToggleSmsDirectForward = viewModel::setSmsDirectForwardEnabled,
                        onRequestReceiveSms = onRequestReceiveSms,
                        onToggleAutoCheckUpdate = viewModel::setAutoCheckUpdate,
                        onCheckUpdateNow = { viewModel.checkForUpdates(manual = true) },
                        onExportConfigJson = viewModel::exportConfigJson,
                        onImportConfigJson = viewModel::importConfigJson,
                        onShowMessage = viewModel::showMessage,
                    )
                }
            }
        }

        // Snackbar floats cleanly above the capsule bottom navigation bar.
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 92.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = if (c.isDark) Color(0xE01F2740) else Color(0xE00F172A),
                contentColor = Color.White,
            )
        }

        LiquidBottomTabs(
            // targetPage, not currentPage: a 0 -> 3 jump must not drag the droplet back through 1 and 2.
            selectedTabIndex = { pagerState.targetPage },
            onTabSelected = { idx -> navigateToTab(idx) },
            onDragProgress = { rawProgress ->
                val (page, offset) = dockProgressToPage(rawProgress, AppTab.entries.lastIndex)
                pagerScope.launch {
                    pagerState.scrollToPage(page, offset)
                }
            },
            backdrop = contentBackdrop,
            tabsCount = AppTab.entries.size,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            AppTab.entries.forEach { tab ->
                val tint = if (c.isDark) Color.White.copy(alpha = 0.88f) else Color(0xFF0F172A).copy(alpha = 0.86f)
                LiquidBottomTab(onClick = { navigateToTab(tab.ordinal) }) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = tint,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = tint,
                        maxLines = 1,
                    )
                }
            }
        }
    }

    editorState?.let { state ->
        ChannelEditDialog(
            initialType = state.initialType,
            existingChannel = state.editingChannel,
            installedApps = installedApps,
            isLoadingApps = isLoadingApps,
            onLoadInstalledApps = viewModel::loadInstalledApps,
            onDismiss = { editorState = null },
            onSave = { config ->
                viewModel.saveChannel(config)
                editorState = null
            },
        )
    }

    availableUpdate?.let { release ->
        UpdateAvailableDialog(
            release = release,
            downloadProgress = updateDownloadProgress,
            onDownloadAndInstall = { viewModel.downloadAndInstallUpdate(release) },
            onOpenInBrowser = {
                val url = release.apkDownloadUrl ?: release.htmlUrl
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            },
            onIgnoreVersion = { viewModel.ignoreUpdateVersion(release.tagName) },
            onDismiss = { viewModel.dismissUpdateDialog() },
        )
    }
}

@Composable
private fun UpdateAvailableDialog(
    release: ReleaseInfo,
    downloadProgress: Float?,
    onDownloadAndInstall: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onIgnoreVersion: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = bridgeColors
    val isDownloading = downloadProgress != null
    val sizeText = UpdateChecker.formatFileSize(release.apkSizeBytes)

    Dialog(onDismissRequest = { if (!isDownloading) onDismiss() }) {
        LiquidDialogSurface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = c.primaryContainer,
                        modifier = Modifier.size(40.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = c.onPrimaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "发现新版本 ${release.tagName}",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            StatusPill(
                                text = "当前 v${BuildConfig.VERSION_NAME}",
                                containerColor = c.innerSurface,
                                contentColor = c.textSecondary,
                            )
                            if (sizeText.isNotEmpty()) {
                                StatusPill(
                                    text = sizeText,
                                    containerColor = c.successContainer,
                                    contentColor = c.successText,
                                )
                            }
                        }
                    }
                }

                if (release.releaseNotes.isNotBlank()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 220.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = c.innerSurface,
                    ) {
                        Text(
                            text = release.releaseNotes,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            modifier = Modifier
                                .verticalScroll(rememberScrollState())
                                .padding(14.dp),
                        )
                    }
                }

                if (downloadProgress != null) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "正在下载安装包…",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.textPrimary,
                            )
                            Text(
                                text = "${(downloadProgress * 100).toInt()}%",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (c.isDark) c.accentCyan else c.primary,
                            )
                        }
                        LinearProgressIndicator(
                            progress = { downloadProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = if (c.isDark) c.accentCyan else c.primary,
                            trackColor = c.innerSurface,
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onDownloadAndInstall,
                        enabled = !isDownloading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.heroActionContainer,
                            contentColor = c.heroActionContent,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isDownloading) "下载中…" else "立即下载并安装",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onOpenInBrowser, enabled = !isDownloading) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInBrowser,
                                contentDescription = null,
                                tint = c.textSecondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("浏览器打开", color = c.textSecondary)
                        }
                        Row {
                            TextButton(onClick = onIgnoreVersion, enabled = !isDownloading) {
                                Text("忽略此版", color = c.mutedText)
                            }
                            TextButton(onClick = onDismiss, enabled = !isDownloading) {
                                Text("稍后", color = c.textSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiquidGlassBackdrop(
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    // Static pre-composed aurora gradient mesh: costs almost zero GPU per frame and stops
    // unnecessary infinite layerBackdrop re-recordings while still giving vivid refraction under the dock.
    Canvas(modifier = modifier.background(if (isDark) Color(0xFF070A13) else Color(0xFFEDF2FC))) {
        val w = size.width
        val h = size.height

        val c1 = Offset(w * 0.14f, h * 0.08f)
        val c2 = Offset(w * 0.90f, h * 0.26f)
        val c3 = Offset(w * 0.24f, h * 0.74f)
        val c4 = Offset(w * 0.84f, h * 0.86f)

        if (isDark) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x9E5B5EF4), Color.Transparent),
                    center = c1,
                    radius = w * 0.78f,
                ),
                radius = w * 0.78f,
                center = c1,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x880EA5E9), Color.Transparent),
                    center = c2,
                    radius = w * 0.72f,
                ),
                radius = w * 0.72f,
                center = c2,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x7A7C3AED), Color.Transparent),
                    center = c3,
                    radius = w * 0.84f,
                ),
                radius = w * 0.84f,
                center = c3,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x5C06B6D4), Color.Transparent),
                    center = c4,
                    radius = w * 0.68f,
                ),
                radius = w * 0.68f,
                center = c4,
            )
        } else {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFB3C3FF), Color.Transparent),
                    center = c1,
                    radius = w * 0.82f,
                ),
                radius = w * 0.82f,
                center = c1,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFA0E4FF), Color.Transparent),
                    center = c2,
                    radius = w * 0.76f,
                ),
                radius = w * 0.76f,
                center = c2,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFD6C4FF), Color.Transparent),
                    center = c3,
                    radius = w * 0.86f,
                ),
                radius = w * 0.86f,
                center = c3,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFA7F3E2), Color.Transparent),
                    center = c4,
                    radius = w * 0.66f,
                ),
                radius = w * 0.66f,
                center = c4,
            )
        }
    }
}
