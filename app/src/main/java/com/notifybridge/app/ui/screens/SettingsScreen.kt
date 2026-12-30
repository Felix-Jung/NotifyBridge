package com.notifybridge.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.notifybridge.app.BuildConfig
import com.notifybridge.app.core.model.AppSettings
import com.notifybridge.app.core.model.ExportConfig
import com.notifybridge.app.core.model.FilterMode
import com.notifybridge.app.core.model.ThemeMode
import com.notifybridge.app.core.util.DEFAULT_RELAY_SERVER_URL
import com.notifybridge.app.core.util.RelayCrypto
import com.notifybridge.app.core.util.UpdateChecker
import com.notifybridge.app.service.KeepAliveService
import com.notifybridge.app.service.ReceiveSnapshot
import com.notifybridge.app.service.ReceiveStatus
import com.notifybridge.app.ui.components.AppPickerDialog
import com.notifybridge.app.ui.theme.BentoCard
import com.notifybridge.app.ui.theme.BentoDivider
import com.notifybridge.app.ui.theme.FloatingNavBottomPadding
import com.notifybridge.app.ui.theme.LiquidDialogSurface
import com.notifybridge.app.ui.theme.StatusPill
import com.notifybridge.app.ui.theme.bentoDialogTextFieldColors
import com.notifybridge.app.ui.theme.bentoSwitchColors
import com.notifybridge.app.ui.theme.bentoTextFieldColors
import com.notifybridge.app.ui.theme.bridgeColors
import com.notifybridge.app.util.DeviceInfoHelper
import com.notifybridge.app.util.InstalledAppInfo
import com.notifybridge.app.util.PermissionHelper
import com.notifybridge.app.util.PermissionStatus
import com.notifybridge.app.util.QrCodeHelper
import com.notifybridge.app.util.RomKeepAliveTip

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    permissionStatus: PermissionStatus,
    receiveSnapshot: ReceiveSnapshot,
    romTip: RomKeepAliveTip,
    installedApps: List<InstalledAppInfo>,
    isLoadingApps: Boolean,
    isCheckingUpdate: Boolean,
    onLoadInstalledApps: (Boolean) -> Unit,
    onUpdateThemeMode: (ThemeMode) -> Unit,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onUpdateGlobalPackageFilter: (FilterMode, Set<String>) -> Unit,
    onToggleKeepAlive: (Boolean) -> Unit,
    onToggleHideKeepAliveNotification: (Boolean) -> Unit,
    onToggleReceiveEnabled: (Boolean) -> Unit,
    onRegenerateReceivePairing: () -> Unit,
    onUpdateReceiveServerUrl: (String) -> Unit,
    onReconnectReceiver: () -> Unit,
    onToggleSmsDirectForward: (Boolean) -> Unit,
    onRequestReceiveSms: () -> Unit,
    onToggleAutoCheckUpdate: (Boolean) -> Unit,
    onCheckUpdateNow: () -> Unit,
    onExportConfigJson: () -> String,
    onImportConfigJson: (String) -> Result<ExportConfig>,
    onShowMessage: (String) -> Unit,
) {
    val c = bridgeColors
    val context = LocalContext.current
    val defaultDeviceName = remember(context) { DeviceInfoHelper.defaultDeviceName(context) }

    var deviceNameText by remember(settings.deviceName) {
        mutableStateOf(settings.deviceName)
    }
    val effectiveDeviceName = deviceNameText.trim().ifEmpty { defaultDeviceName }

    var receiveServerText by remember(settings.receiveServerUrl) {
        mutableStateOf(settings.receiveServerUrl.ifBlank { DEFAULT_RELAY_SERVER_URL })
    }
    val pairingCode = remember(
        settings.receiveServerUrl,
        settings.receiveTopic,
        settings.receiveSecretKey,
        effectiveDeviceName,
    ) {
        if (settings.receiveTopic.isNotBlank() && settings.receiveSecretKey.isNotBlank()) {
            RelayCrypto.encodePairingCode(
                serverUrl = settings.receiveServerUrl.ifBlank { DEFAULT_RELAY_SERVER_URL },
                topic = settings.receiveTopic,
                secretKey = settings.receiveSecretKey,
                deviceName = effectiveDeviceName,
            ).getOrNull()
        } else {
            null
        }
    }
    val pairingQrBitmap = remember(pairingCode) {
        pairingCode?.let { QrCodeHelper.generateQrBitmap(it, sizePx = 640)?.asImageBitmap() }
    }
    var showQrZoomDialog by remember { mutableStateOf(false) }
    var showResetPairingConfirm by remember { mutableStateOf(false) }

    var dedupeText by remember(settings.dedupeWindowSeconds) {
        mutableStateOf(settings.dedupeWindowSeconds.toString())
    }
    var retryText by remember(settings.maxRetryCount) {
        mutableStateOf(settings.maxRetryCount.toString())
    }
    var maxAgeText by remember(settings.maxEventAgeSeconds) {
        mutableStateOf(settings.maxEventAgeSeconds.toString())
    }
    var keywordText by remember(settings.keywordBlacklist) {
        mutableStateOf(settings.keywordBlacklist.joinToString("\n"))
    }

    var showGlobalAppPicker by remember { mutableStateOf(false) }
    var exportedJson by remember { mutableStateOf<String?>(null) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importError by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 14.dp,
            bottom = FloatingNavBottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "设置",
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.textPrimary,
                )
                Text(
                    text = "外观主题、本机标识、转发规则、后台保活与配置备份",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                )
            }
        }

        // Section 0: 外观主题
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("外观主题", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        Text(
                            text = "浅色极简瓷白 / 深色曜石暗夜玻璃，即时切换",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(999.dp),
                        color = c.innerSurface,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            ThemeMode.entries.forEach { mode ->
                                val selected = settings.themeMode == mode
                                val icon = when (mode) {
                                    ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto
                                    ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                    ThemeMode.DARK -> Icons.Rounded.DarkMode
                                }
                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(if (selected) c.cardSurface else Color.Transparent)
                                        .clickable { onUpdateThemeMode(mode) }
                                        .padding(vertical = 9.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = null,
                                        tint = if (selected) {
                                            if (c.isDark) c.accentCyan else c.primary
                                        } else {
                                            c.mutedText
                                        },
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = mode.displayName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) c.textPrimary else c.textSecondary,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 0.5: 本机标识
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("本机标识", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        Text(
                            text = "多台设备绑定同一个 Bark 时，用于标题区分来源并按设备名分组",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                    }

                    OutlinedTextField(
                        value = deviceNameText,
                        onValueChange = { deviceNameText = it },
                        label = { Text("本机名称") },
                        placeholder = { Text("留空默认：$defaultDeviceName") },
                        supportingText = {
                            Text(
                                text = "推送预览：[$effectiveDeviceName] 微信 · 张三（分组：$effectiveDeviceName）",
                                color = c.mutedText,
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = bentoTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (deviceNameText.isNotBlank() || settings.deviceName.isNotBlank()) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        deviceNameText = ""
                                        onUpdateSettings { it.copy(deviceName = "") }
                                        onShowMessage("已恢复默认设备名「$defaultDeviceName」")
                                    },
                                shape = RoundedCornerShape(999.dp),
                                color = c.innerSurface,
                            ) {
                                Text(
                                    text = "恢复默认",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.textSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    val trimmed = deviceNameText.trim()
                                    deviceNameText = trimmed
                                    onUpdateSettings { it.copy(deviceName = trimmed) }
                                    val shown = trimmed.ifEmpty { defaultDeviceName }
                                    onShowMessage("已保存本机名称「$shown」")
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = c.primaryContainer,
                        ) {
                            Text(
                                text = "保存名称",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                            )
                        }
                    }
                }
            }
        }

        // Section 0.6: 本机接收（收发一体）
        item {
            val (rxPillBg, rxPillFg, rxDotColor) = when (receiveSnapshot.status) {
                ReceiveStatus.CONNECTED -> Triple(c.successContainer, c.successText, c.success)
                ReceiveStatus.CONNECTING, ReceiveStatus.RECONNECTING -> Triple(c.warningContainer, c.warningText, c.warning)
                ReceiveStatus.STOPPED -> Triple(c.innerSurface, c.textSecondary, c.mutedText)
            }
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("本机接收（收发一体）", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        StatusPill(
                            text = receiveSnapshot.status.displayName,
                            containerColor = rxPillBg,
                            contentColor = rxPillFg,
                            dotColor = rxDotColor,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("开启跨网接收通知", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                            Text(
                                "让这台安卓直接弹出其他安卓机发来的加密通知，验证码支持通知栏一键复制",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.receiveEnabled,
                            onCheckedChange = onToggleReceiveEnabled,
                            colors = bentoSwitchColors(),
                        )
                    }

                    AnimatedVisibility(
                        visible = settings.receiveEnabled,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoDivider()

                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                color = c.innerSurface,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = receiveSnapshot.detail,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.textPrimary,
                                        )
                                        if (receiveSnapshot.receivedCount > 0) {
                                            Text(
                                                text = "本次运行已接收 ${receiveSnapshot.receivedCount} 条" +
                                                    (receiveSnapshot.lastReceivedTitle?.let { " · 最近：$it" }.orEmpty()),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.textSecondary,
                                            )
                                        }
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable(onClick = onReconnectReceiver),
                                        shape = RoundedCornerShape(999.dp),
                                        color = c.cardSurface,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Refresh,
                                                contentDescription = null,
                                                tint = if (c.isDark) c.accentCyan else c.primary,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "重连",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (c.isDark) c.accentCyan else c.primary,
                                            )
                                        }
                                    }
                                }
                            }

                            pairingCode?.let { code ->
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    pairingQrBitmap?.let { qrImg ->
                                        Surface(
                                            modifier = Modifier
                                                .size(204.dp)
                                                .clip(RoundedCornerShape(22.dp))
                                                .clickable { showQrZoomDialog = true },
                                            shape = RoundedCornerShape(22.dp),
                                            color = Color.White,
                                            shadowElevation = if (c.isDark) 0.dp else 3.dp,
                                            border = BorderStroke(1.dp, c.cardBorder),
                                        ) {
                                            Image(
                                                bitmap = qrImg,
                                                contentDescription = "本机配对二维码",
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .padding(12.dp),
                                            )
                                        }
                                        Text(
                                            text = "另一台安卓打开「通道 → 扫码配对安卓」扫一下即连上（点击二维码可放大）",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.textSecondary,
                                            textAlign = TextAlign.Center,
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Button(
                                            onClick = {
                                                copyToClipboard(context, "NotifyBridge 配对码", code)
                                                onShowMessage("配对码已复制，也可直接让对方扫码绑定")
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(42.dp),
                                            shape = RoundedCornerShape(999.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = c.heroActionContainer,
                                                contentColor = c.heroActionContent,
                                            ),
                                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text("复制配对码", style = MaterialTheme.typography.labelLarge)
                                        }

                                        Surface(
                                            modifier = Modifier
                                                .height(42.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable { showResetPairingConfirm = true },
                                            shape = RoundedCornerShape(999.dp),
                                            color = c.innerSurface,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 16.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(
                                                    text = "重置配对码",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = c.textSecondary,
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = receiveServerText,
                                onValueChange = { receiveServerText = it },
                                label = { Text("云中继地址（默认 ntfy.sh）") },
                                placeholder = { Text(DEFAULT_RELAY_SERVER_URL) },
                                supportingText = {
                                    Text(
                                        "全程本地 AES-256-GCM 加密，中继只看得到密文；国内遇网络波动可换填自建/镜像地址，或在通道页改用飞书/钉钉/企微机器人",
                                        color = c.mutedText,
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = bentoTextFieldColors(),
                                modifier = Modifier.fillMaxWidth(),
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { onUpdateReceiveServerUrl(receiveServerText) },
                                    shape = RoundedCornerShape(999.dp),
                                    color = c.primaryContainer,
                                ) {
                                    Text(
                                        text = "保存中继地址",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = c.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 1: 转发规则
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("转发规则", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("忽略常驻通知", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                            Text(
                                "过滤音乐播放器、下载进度、前台服务等持续性通知",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                        }
                        Switch(
                            checked = settings.ignoreOngoing,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(ignoreOngoing = checked) }
                            },
                            colors = bentoSwitchColors(),
                        )
                    }

                    BentoDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("仅息屏时流转", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                            Text(
                                "亮屏使用手机时不转发，息屏后才推送到目标设备",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                        }
                        Switch(
                            checked = settings.onlyWhenScreenOff,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(onlyWhenScreenOff = checked) }
                                onShowMessage(
                                    if (checked) "已开启「仅息屏时流转」，亮屏使用手机时不再推送"
                                    else "已关闭「仅息屏时流转」，亮屏息屏都会实时转发",
                                )
                            },
                            colors = bentoSwitchColors(),
                        )
                    }

                    BentoDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = dedupeText,
                            onValueChange = { value -> dedupeText = value.filter { it.isDigit() } },
                            label = { Text("去重(秒)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = bentoTextFieldColors(),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = retryText,
                            onValueChange = { value -> retryText = value.filter { it.isDigit() } },
                            label = { Text("重试次数") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = bentoTextFieldColors(),
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = maxAgeText,
                            onValueChange = { value -> maxAgeText = value.filter { it.isDigit() } },
                            label = { Text("过期(秒)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            colors = bentoTextFieldColors(),
                            modifier = Modifier.weight(1f),
                        )
                    }

                    OutlinedTextField(
                        value = keywordText,
                        onValueChange = { keywordText = it },
                        label = { Text("关键词黑名单") },
                        placeholder = { Text("用逗号或换行分隔，命中标题或正文时跳过转发") },
                        minLines = 2,
                        maxLines = 4,
                        shape = RoundedCornerShape(16.dp),
                        colors = bentoTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    val dedupe = dedupeText.toIntOrNull()?.coerceIn(0, 600) ?: settings.dedupeWindowSeconds
                                    val retry = retryText.toIntOrNull()?.coerceIn(0, 10) ?: settings.maxRetryCount
                                    val maxAge = maxAgeText.toIntOrNull()?.coerceIn(10, 3600) ?: settings.maxEventAgeSeconds
                                    val keywords = keywordText
                                        .split('\n', ',', '，')
                                        .map { it.trim() }
                                        .filter { it.isNotEmpty() }
                                        .distinct()
                                    onUpdateSettings {
                                        it.copy(
                                            dedupeWindowSeconds = dedupe,
                                            maxRetryCount = retry,
                                            maxEventAgeSeconds = maxAge,
                                            keywordBlacklist = keywords,
                                        )
                                    }
                                    onShowMessage("已保存转发规则")
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = c.primaryContainer,
                        ) {
                            Text(
                                text = "保存规则",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 9.dp),
                            )
                        }
                    }

                    BentoDivider()

                    Text("全局应用筛选", style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterMode.entries.forEach { mode ->
                            val selected = settings.globalFilterMode == mode
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        onUpdateGlobalPackageFilter(mode, settings.globalFilteredPackages)
                                    },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) c.primaryContainer else c.innerSurface,
                            ) {
                                Text(
                                    text = mode.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) c.onPrimaryContainer else c.textSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                )
                            }
                        }
                    }

                    if (settings.globalFilterMode != FilterMode.ALL) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showGlobalAppPicker = true },
                            shape = RoundedCornerShape(16.dp),
                            color = c.innerSurface,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = null,
                                    tint = if (c.isDark) c.accentCyan else c.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "编辑应用列表（已选 ${settings.globalFilteredPackages.size} 个）",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.textPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 1.5: 验证码防打码（国产 ROM 专治星号）
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("验证码防打码", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        StatusPill(
                            text = if (permissionStatus.receiveSmsGranted) "短信权限已授" else "未授短信权限",
                            containerColor = if (permissionStatus.receiveSmsGranted) c.successContainer else c.innerSurface,
                            contentColor = if (permissionStatus.receiveSmsGranted) c.successText else c.textSecondary,
                            icon = Icons.Rounded.Sms,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("短信直读补全（防星号）", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                            Text(
                                "绕过国产系统通知栏把验证码替换成 ******，直接读取原始短信全文并自动抑制重复打码通知",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.smsDirectForwardEnabled && permissionStatus.receiveSmsGranted,
                            onCheckedChange = { checked ->
                                if (checked && !permissionStatus.receiveSmsGranted) {
                                    onRequestReceiveSms()
                                } else {
                                    onToggleSmsDirectForward(checked)
                                }
                            },
                            colors = bentoSwitchColors(),
                        )
                    }

                    if (romTip.otpUnmaskSteps.isNotEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = c.innerSurface,
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp),
                            ) {
                                Text(
                                    text = "${romTip.brandName} 解除星号打码指南",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                )
                                romTip.otpUnmaskSteps.forEachIndexed { idx, step ->
                                    Text(
                                        text = "${idx + 1}. $step",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { PermissionHelper.openAppDetailsSettings(context) },
                                        shape = RoundedCornerShape(999.dp),
                                        color = c.cardSurface,
                                    ) {
                                        Text(
                                            text = "打开应用权限设置",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (c.isDark) c.accentCyan else c.primary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 2: 保活与系统适配
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text("保活与系统适配", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("前台保活服务", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                            Text(
                                "维持前台服务优先级，提升后台存活率",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                        }
                        Switch(
                            checked = settings.keepAliveEnabled,
                            onCheckedChange = onToggleKeepAlive,
                            colors = bentoSwitchColors(),
                        )
                    }

                    AnimatedVisibility(
                        visible = settings.keepAliveEnabled,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            BentoDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("隐藏常驻通知", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                                    Text(
                                        "隐藏状态栏图标与锁屏上的「通知流转正在运行」",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
                                    )
                                }
                                Switch(
                                    checked = settings.hideKeepAliveNotification,
                                    onCheckedChange = onToggleHideKeepAliveNotification,
                                    colors = bentoSwitchColors(),
                                )
                            }

                            AnimatedVisibility(
                                visible = settings.hideKeepAliveNotification,
                                enter = expandVertically() + fadeIn(),
                                exit = shrinkVertically() + fadeOut(),
                            ) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = c.innerSurface,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Text(
                                            text = "已切至最低优先级（无状态栏图标）。如需下拉通知栏也彻底不显示，可关闭该系统渠道，不影响后台保活。",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.textSecondary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Surface(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(999.dp))
                                                .clickable {
                                                    PermissionHelper.openNotificationChannelSettings(
                                                        context,
                                                        KeepAliveService.CHANNEL_ID_HIDDEN,
                                                    )
                                                },
                                            shape = RoundedCornerShape(999.dp),
                                            color = c.primaryContainer,
                                        ) {
                                            Text(
                                                text = "关闭渠道",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = c.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = c.innerSurface,
                    ) {
                        Column(
                            modifier = Modifier.padding(15.dp),
                            verticalArrangement = Arrangement.spacedBy(9.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(c.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = c.onPrimaryContainer,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                                Text(
                                    text = "${romTip.brandName} 保活建议",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                )
                            }

                            romTip.steps.forEachIndexed { index, step ->
                                Text(
                                    text = "${index + 1}. $step",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                            ) {
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { PermissionHelper.openAppDetailsSettings(context) },
                                    shape = RoundedCornerShape(999.dp),
                                    color = c.cardSurface,
                                ) {
                                    Text(
                                        text = "打开应用详情",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (c.isDark) c.accentCyan else c.primary,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Section 3: 配置备份
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text("配置备份", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = c.mutedText,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "导出的 JSON 含 Bark Key 与加密密钥，请妥善保管。",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                val json = onExportConfigJson()
                                exportedJson = json
                                copyToClipboard(context, "NotifyBridge 配置", json)
                                onShowMessage("配置 JSON 已复制到剪贴板")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.heroActionContainer,
                                contentColor = c.heroActionContent,
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Upload,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("导出配置 JSON", style = MaterialTheme.typography.labelLarge)
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    importText = ""
                                    importError = null
                                    showImportDialog = true
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = c.innerSurface,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Download,
                                    contentDescription = null,
                                    tint = c.textPrimary,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "导入配置 JSON",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.textPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section 4: 关于与自动更新
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("关于与更新", style = MaterialTheme.typography.titleMedium, color = c.textPrimary)
                        StatusPill(
                            text = "v${BuildConfig.VERSION_NAME}",
                            containerColor = c.primaryContainer,
                            contentColor = c.onPrimaryContainer,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("启动时自动检测更新", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                            Text(
                                "自动检查 GitHub Releases 新版本（每 12 小时静默检查一次）",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.autoCheckUpdate,
                            onCheckedChange = onToggleAutoCheckUpdate,
                            colors = bentoSwitchColors(),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onCheckUpdateNow,
                            enabled = !isCheckingUpdate,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.heroActionContainer,
                                contentColor = c.heroActionContent,
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        ) {
                            if (isCheckingUpdate) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = c.heroActionContent,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.SystemUpdate,
                                    contentDescription = null,
                                    modifier = Modifier.size(17.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isCheckingUpdate) "检查中…" else "检查更新",
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }

                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Intent.ACTION_VIEW, Uri.parse(UpdateChecker.REPO_URL)),
                                        )
                                    }
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = c.innerSurface,
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInBrowser,
                                    contentDescription = null,
                                    tint = c.textPrimary,
                                    modifier = Modifier.size(17.dp),
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "GitHub 仓库",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.textPrimary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showQrZoomDialog && pairingQrBitmap != null && pairingCode != null) {
        Dialog(onDismissRequest = { showQrZoomDialog = false }) {
            LiquidDialogSurface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = "$effectiveDeviceName · 接收配对码",
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Surface(
                        modifier = Modifier.size(264.dp),
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, c.cardBorder),
                    ) {
                        Image(
                            bitmap = pairingQrBitmap,
                            contentDescription = "本机配对二维码大图",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(14.dp),
                        )
                    }
                    Text(
                        text = "在发件安卓机点击「通道 → 扫码配对安卓」对准扫描即可一步连上",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable {
                                    copyToClipboard(context, "NotifyBridge 配对码", pairingCode)
                                    onShowMessage("配对码已复制")
                                },
                            shape = RoundedCornerShape(999.dp),
                            color = c.innerSurface,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("复制口令", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
                            }
                        }
                        Button(
                            onClick = { showQrZoomDialog = false },
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp),
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = c.heroActionContainer,
                                contentColor = c.heroActionContent,
                            ),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        ) {
                            Text("关闭", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }

    if (showResetPairingConfirm) {
        AlertDialog(
            onDismissRequest = { showResetPairingConfirm = false },
            containerColor = c.dialogSurface,
            shape = RoundedCornerShape(26.dp),
            title = { Text("重置配对码", color = c.textPrimary) },
            text = {
                Text(
                    "重置后会生成全新的频道和 AES-256-GCM 密钥，旧配对码将立即失效，发件手机需要重新粘贴新配对码。确认继续吗？",
                    color = c.textSecondary,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetPairingConfirm = false
                        onRegenerateReceivePairing()
                    },
                ) {
                    Text("确认重置", color = c.errorText)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetPairingConfirm = false }) {
                    Text("取消", color = c.textSecondary)
                }
            },
        )
    }

    if (showGlobalAppPicker) {
        AppPickerDialog(
            title = "全局应用筛选列表",
            installedApps = installedApps,
            isLoading = isLoadingApps,
            initialSelectedPackages = settings.globalFilteredPackages,
            onRequestLoad = onLoadInstalledApps,
            onDismiss = { showGlobalAppPicker = false },
            onConfirm = { picked ->
                onUpdateGlobalPackageFilter(settings.globalFilterMode, picked)
                showGlobalAppPicker = false
            },
        )
    }

    exportedJson?.let { json ->
        AlertDialog(
            onDismissRequest = { exportedJson = null },
            containerColor = c.dialogSurface,
            shape = RoundedCornerShape(26.dp),
            title = { Text("导出配置 JSON", color = c.textPrimary) },
            text = {
                OutlinedTextField(
                    value = json,
                    onValueChange = {},
                    readOnly = true,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    minLines = 6,
                    maxLines = 12,
                    shape = RoundedCornerShape(14.dp),
                    colors = bentoDialogTextFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        copyToClipboard(context, "NotifyBridge 配置", json)
                        onShowMessage("已再次复制到剪贴板")
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        tint = c.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("复制", color = c.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { exportedJson = null }) {
                    Text("关闭", color = c.textSecondary)
                }
            },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = c.dialogSurface,
            shape = RoundedCornerShape(26.dp),
            title = { Text("导入配置 JSON", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "请粘贴此前导出的配置 JSON，导入后将覆盖当前设置与通道列表。",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                    OutlinedTextField(
                        value = importText,
                        onValueChange = {
                            importText = it
                            importError = null
                        },
                        placeholder = { Text("{\"version\":1,...}") },
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        minLines = 6,
                        maxLines = 12,
                        isError = importError != null,
                        shape = RoundedCornerShape(14.dp),
                        colors = bentoDialogTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    importError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = c.errorText,
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (importText.isBlank()) {
                            importError = "请先粘贴 JSON 内容"
                            return@TextButton
                        }
                        onImportConfigJson(importText)
                            .onSuccess {
                                showImportDialog = false
                                importError = null
                            }
                            .onFailure { e ->
                                importError = "导入失败：${e.message ?: "JSON 格式不正确"}"
                            }
                    },
                ) {
                    Text("确认导入", color = c.primary)
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("取消", color = c.textSecondary)
                }
            },
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    manager.setPrimaryClip(ClipData.newPlainText(label, text))
}
