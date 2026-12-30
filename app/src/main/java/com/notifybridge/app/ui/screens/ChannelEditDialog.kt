package com.notifybridge.app.ui.screens

import android.app.Activity
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.notifybridge.app.core.model.AndroidRelayConfig
import com.notifybridge.app.core.model.BarkConfig
import com.notifybridge.app.core.model.BarkGroupMode
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.FilterMode
import com.notifybridge.app.core.model.WebhookConfig
import com.notifybridge.app.core.util.BarkCrypto
import com.notifybridge.app.core.util.DEFAULT_RELAY_SERVER_URL
import com.notifybridge.app.core.util.RelayCrypto
import com.notifybridge.app.core.util.WebhookPreset
import com.notifybridge.app.core.util.WebhookPresets
import com.notifybridge.app.ui.QrScanActivity
import com.notifybridge.app.ui.components.AppPickerDialog
import com.notifybridge.app.ui.theme.BentoDivider
import com.notifybridge.app.ui.theme.LiquidDialogSurface
import com.notifybridge.app.ui.theme.StatusPill
import com.notifybridge.app.ui.theme.bentoDialogTextFieldColors
import com.notifybridge.app.ui.theme.bentoSwitchColors
import com.notifybridge.app.ui.theme.bridgeColors
import com.notifybridge.app.util.InstalledAppInfo
import java.util.UUID

private val BarkLevels = listOf(
    "active" to "默认亮屏",
    "timeSensitive" to "时效性通知",
    "passive" to "静默收进通知中心",
    "critical" to "重要警告",
)

private val BarkEncryptionAlgorithms = listOf(
    "AES-128-CBC",
    "AES-192-CBC",
    "AES-256-CBC",
    "AES-128-GCM",
    "AES-256-GCM",
)

private val WebhookPlaceholders = listOf(
    "{{device}}",
    "{{app}}",
    "{{package}}",
    "{{title}}",
    "{{body}}",
    "{{code}}",
    "{{timestamp}}",
    "{{timestampIso}}",
    "{{eventId}}",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChannelEditDialog(
    initialType: ChannelType,
    existingChannel: ChannelConfig?,
    installedApps: List<InstalledAppInfo>,
    isLoadingApps: Boolean,
    onLoadInstalledApps: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSave: (ChannelConfig) -> Unit,
) {
    val c = bridgeColors
    val context = LocalContext.current
    val isEditing = existingChannel != null
    var channelType by remember(existingChannel, initialType) {
        mutableStateOf(existingChannel?.type ?: initialType)
    }

    val defaultBark = remember { BarkConfig() }
    val defaultRelay = remember { AndroidRelayConfig() }
    val defaultWebhook = remember { WebhookConfig() }

    fun defaultNameFor(type: ChannelType): String = when (type) {
        ChannelType.BARK -> "我的 iPhone"
        ChannelType.ANDROID_RELAY -> "另一台安卓手机"
        ChannelType.WEBHOOK -> "Webhook 通道"
    }

    var name by remember(existingChannel) {
        mutableStateOf(
            existingChannel?.name ?: defaultNameFor(existingChannel?.type ?: initialType),
        )
    }
    var enabled by remember(existingChannel) { mutableStateOf(existingChannel?.enabled ?: true) }
    var packageFilterMode by remember(existingChannel) {
        mutableStateOf(existingChannel?.packageFilterMode ?: FilterMode.ALL)
    }
    var filteredPackages by remember(existingChannel) {
        mutableStateOf(existingChannel?.filteredPackages ?: emptySet())
    }

    // Bark fields
    val initBark = existingChannel?.bark ?: defaultBark
    var barkServerUrl by remember(existingChannel) { mutableStateOf(initBark.serverUrl) }
    var barkDeviceKey by remember(existingChannel) { mutableStateOf(initBark.deviceKey) }
    var barkGroupMode by remember(existingChannel) { mutableStateOf(initBark.effectiveGroupMode()) }
    var barkShowDeviceNameInTitle by remember(existingChannel) { mutableStateOf(initBark.showDeviceNameInTitle) }
    var barkShowAppNameInTitle by remember(existingChannel) { mutableStateOf(initBark.showAppNameInTitle) }
    var barkSound by remember(existingChannel) { mutableStateOf(initBark.sound) }
    var barkLevel by remember(existingChannel) { mutableStateOf(initBark.level) }
    var barkIconUrl by remember(existingChannel) { mutableStateOf(initBark.iconUrl) }
    var barkIsArchive by remember(existingChannel) { mutableStateOf(initBark.isArchive) }
    var barkOtpAutoExtract by remember(existingChannel) { mutableStateOf(initBark.otpAutoExtract) }
    var barkOtpAutoCopy by remember(existingChannel) { mutableStateOf(initBark.otpAutoCopy) }
    var barkOtpElevateTimeSensitive by remember(existingChannel) { mutableStateOf(initBark.otpElevateTimeSensitive) }
    var barkEncryptionEnabled by remember(existingChannel) { mutableStateOf(initBark.encryptionEnabled) }
    var barkEncryptionAlgorithm by remember(existingChannel) { mutableStateOf(initBark.encryptionAlgorithm) }
    var barkEncryptionKey by remember(existingChannel) { mutableStateOf(initBark.encryptionKey) }
    var barkEncryptionIv by remember(existingChannel) { mutableStateOf(initBark.encryptionIv) }

    // Android Relay fields
    val initRelay = existingChannel?.relay ?: defaultRelay
    var relayPairingInput by remember(existingChannel) { mutableStateOf("") }
    var relayPairingNotice by remember(existingChannel) { mutableStateOf<String?>(null) }
    var relayServerUrl by remember(existingChannel) { mutableStateOf(initRelay.serverUrl) }
    var relayTopic by remember(existingChannel) { mutableStateOf(initRelay.topic) }
    var relaySecretKey by remember(existingChannel) { mutableStateOf(initRelay.secretKey) }
    var relayShowDeviceName by remember(existingChannel) { mutableStateOf(initRelay.showDeviceNameInTitle) }
    var relayShowAppName by remember(existingChannel) { mutableStateOf(initRelay.showAppNameInTitle) }
    var relayOtpAutoExtract by remember(existingChannel) { mutableStateOf(initRelay.otpAutoExtract) }

    // Webhook fields
    val initWebhook = existingChannel?.webhook ?: defaultWebhook
    var selectedPreset by remember(existingChannel) { mutableStateOf<WebhookPreset?>(null) }
    var webhookUrl by remember(existingChannel) { mutableStateOf(initWebhook.url) }
    var webhookMethod by remember(existingChannel) { mutableStateOf(initWebhook.method.uppercase()) }
    var webhookHeadersJson by remember(existingChannel) { mutableStateOf(initWebhook.headersJson) }
    var webhookBodyTemplate by remember(existingChannel) { mutableStateOf(initWebhook.bodyTemplate) }

    var formError by remember { mutableStateOf<String?>(null) }
    var showAppPicker by remember { mutableStateOf(false) }

    fun applyPairingCode(raw: String) {
        RelayCrypto.decodePairingCode(raw).onSuccess { parsed ->
            relayServerUrl = parsed.serverUrl
            relayTopic = parsed.topic
            relaySecretKey = parsed.secretKey
            if (parsed.deviceName.isNotBlank() && (name == "另一台安卓手机" || name.isBlank())) {
                name = parsed.deviceName
            }
            relayPairingNotice = "已解析配对码，中继地址与加密密钥已自动填入"
            formError = null
        }.onFailure { err ->
            relayPairingNotice = null
            formError = err.message ?: "配对码解析失败"
        }
    }

    val dialogScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanned = result.data?.getStringExtra(QrScanActivity.EXTRA_QR_CONTENT).orEmpty()
            if (scanned.isNotBlank()) {
                relayPairingInput = scanned
                applyPairingCode(scanned)
            }
        }
    }

    val encryptionError = remember(channelType, barkEncryptionEnabled, barkEncryptionAlgorithm, barkEncryptionKey, barkEncryptionIv) {
        if (channelType == ChannelType.BARK && barkEncryptionEnabled) {
            BarkCrypto.validateConfig(barkEncryptionAlgorithm, barkEncryptionKey, barkEncryptionIv)
        } else {
            null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LiquidDialogSurface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.92f),
        ) {
            Column(modifier = Modifier.fillMaxHeight()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 16.dp, top = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭",
                            tint = c.textSecondary,
                        )
                    }
                    Text(
                        text = if (isEditing) "编辑通道" else "新增推送通道",
                        style = MaterialTheme.typography.titleLarge,
                        color = c.textPrimary,
                        modifier = Modifier.weight(1f),
                    )
                    if (isEditing) {
                        val (pillBg, pillFg, pillIcon) = when (channelType) {
                            ChannelType.BARK -> Triple(c.primaryContainer, c.onPrimaryContainer, Icons.Rounded.PhoneIphone)
                            ChannelType.ANDROID_RELAY -> Triple(c.successContainer, c.successText, Icons.Rounded.PhoneAndroid)
                            ChannelType.WEBHOOK -> Triple(c.accentCyanContainer, c.accentCyan, Icons.Rounded.Http)
                        }
                        StatusPill(
                            text = channelType.displayName,
                            containerColor = pillBg,
                            contentColor = pillFg,
                            icon = pillIcon,
                        )
                    }
                }

                BentoDivider()

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Mode pill switcher when creating a new channel
                    if (!isEditing) {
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
                                listOf(
                                    ChannelType.BARK to "Bark",
                                    ChannelType.ANDROID_RELAY to "安卓互传",
                                    ChannelType.WEBHOOK to "Webhook",
                                ).forEach { (type, label) ->
                                    val selected = channelType == type
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(if (selected) c.cardSurface else Color.Transparent)
                                            .clickable {
                                                val prevDefault = defaultNameFor(channelType)
                                                channelType = type
                                                if (name == prevDefault || name.isBlank()) {
                                                    name = defaultNameFor(type)
                                                }
                                                formError = null
                                            }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) c.textPrimary else c.textSecondary,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            formError = null
                        },
                        label = { Text("通道名称") },
                        placeholder = {
                            Text(
                                when (channelType) {
                                    ChannelType.BARK -> "例如：主力 iPhone"
                                    ChannelType.ANDROID_RELAY -> "例如：主力安卓机"
                                    ChannelType.WEBHOOK -> "例如：飞书群机器人"
                                },
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = bentoDialogTextFieldColors(),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("启用此通道", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                            Text(
                                "关闭后将暂时跳过向此通道投递",
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                        }
                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            colors = bentoSwitchColors(),
                        )
                    }

                    BentoDivider()

                    if (channelType == ChannelType.BARK) {
                        Text(
                            text = "Bark 配置",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (c.isDark) c.accentCyan else c.primary,
                        )

                        OutlinedTextField(
                            value = barkServerUrl,
                            onValueChange = {
                                barkServerUrl = it
                                formError = null
                            },
                            label = { Text("服务器地址") },
                            placeholder = { Text("https://api.day.app") },
                            supportingText = {
                                Text(
                                    "支持官方 api.day.app 或自建 HTTP/HTTPS 地址",
                                    color = c.mutedText,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = bentoDialogTextFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = barkDeviceKey,
                            onValueChange = {
                                barkDeviceKey = it
                                formError = null
                            },
                            label = { Text("Device Key") },
                            placeholder = { Text("从 Bark App 复制的推送密钥") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = bentoDialogTextFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        // 推送级别 2x2 grid so "timeSensitive" NEVER clips
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "推送级别（level）",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.textPrimary,
                            )
                            BarkLevels.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    pair.forEach { (value, desc) ->
                                        val selected = barkLevel == value
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { barkLevel = value },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) c.primaryContainer else c.innerSurface,
                                            border = if (selected) {
                                                BorderStroke(1.5.dp, c.primary)
                                            } else {
                                                null
                                            },
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                            ) {
                                                Text(
                                                    text = value,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (selected) c.onPrimaryContainer else c.textPrimary,
                                                    maxLines = 1,
                                                )
                                                Text(
                                                    text = desc,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (selected) {
                                                        c.onPrimaryContainer.copy(alpha = 0.85f)
                                                    } else {
                                                        c.textSecondary
                                                    },
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("标题显示来源设备", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                                Text(
                                    "在标题前添加 [设备名]，多台手机同绑 Bark 一眼区分",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                            Switch(
                                checked = barkShowDeviceNameInTitle,
                                onCheckedChange = { barkShowDeviceNameInTitle = it },
                                colors = bentoSwitchColors(),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("标题显示来源应用", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                                Text(
                                    "如「[备用机] 微信 · 张三」「[备用机] 验证码 123456 · 短信」",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                            Switch(
                                checked = barkShowAppNameInTitle,
                                onCheckedChange = { barkShowAppNameInTitle = it },
                                colors = bentoSwitchColors(),
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "通知分组（group）",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.textPrimary,
                            )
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
                                    BarkGroupMode.entries.forEach { mode ->
                                        val selected = barkGroupMode == mode
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (selected) c.cardSurface else Color.Transparent)
                                                .clickable { barkGroupMode = mode }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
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
                            Text(
                                text = when (barkGroupMode) {
                                    BarkGroupMode.DEVICE -> "自动将本机名称作为 Bark group，多台手机各自归类（可在「设置」修改名称）"
                                    BarkGroupMode.APP -> "自动将来源应用名作为 Bark group"
                                    BarkGroupMode.NONE -> "不传 group 字段，按收到时间平铺展示"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("保存到历史记录", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                                Text(
                                    "在 Bark App 内保留通知（isArchive）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                            Switch(
                                checked = barkIsArchive,
                                onCheckedChange = { barkIsArchive = it },
                                colors = bentoSwitchColors(),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = barkSound,
                                onValueChange = { barkSound = it },
                                label = { Text("铃声（可选）") },
                                placeholder = { Text("minuet / bell") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = bentoDialogTextFieldColors(),
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = barkIconUrl,
                                onValueChange = { barkIconUrl = it },
                                label = { Text("图标 URL（可选）") },
                                placeholder = { Text("https://...") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                colors = bentoDialogTextFieldColors(),
                                modifier = Modifier.weight(1.2f),
                            )
                        }

                        // OTP smart enhancement Bento card
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = c.innerSurface,
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "验证码智能提取",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = c.textPrimary,
                                        )
                                        Text(
                                            text = "置顶清晰句式（适配 iOS 26 键盘建议）并附带 Bark copy",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = c.textSecondary,
                                        )
                                    }
                                    Switch(
                                        checked = barkOtpAutoExtract,
                                        onCheckedChange = { barkOtpAutoExtract = it },
                                        colors = bentoSwitchColors(),
                                    )
                                }

                                AnimatedVisibility(
                                    visible = barkOtpAutoExtract,
                                    enter = expandVertically() + fadeIn(),
                                    exit = shrinkVertically() + fadeOut(),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        BentoDivider()
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("展开推送时复制验证码", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                                Text(
                                                    "在 iPhone 上下拉或长按推送即复制（iOS 14.5+ 不允许后台自动复制）",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = c.textSecondary,
                                                )
                                            }
                                            Switch(
                                                checked = barkOtpAutoCopy,
                                                onCheckedChange = { barkOtpAutoCopy = it },
                                                colors = bentoSwitchColors(),
                                            )
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text("自动升为时效性通知", style = MaterialTheme.typography.bodyMedium, color = c.textPrimary)
                                                Text(
                                                    "验证码推送自动使用 timeSensitive 级别",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = c.textSecondary,
                                                )
                                            }
                                            Switch(
                                                checked = barkOtpElevateTimeSensitive,
                                                onCheckedChange = { barkOtpElevateTimeSensitive = it },
                                                colors = bentoSwitchColors(),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Highlighted Bento Security Card for E2EE
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            color = if (barkEncryptionEnabled) {
                                c.primaryContainer.copy(alpha = if (c.isDark) 0.55f else 0.7f)
                            } else {
                                c.innerSurface
                            },
                            border = if (barkEncryptionEnabled) {
                                BorderStroke(1.dp, c.primary.copy(alpha = 0.35f))
                            } else {
                                null
                            },
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(RoundedCornerShape(11.dp))
                                                .background(if (barkEncryptionEnabled) c.primary else c.cardSurface),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = null,
                                                tint = if (barkEncryptionEnabled) Color.White else c.textSecondary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = "端到端加密",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = c.textPrimary,
                                            )
                                            Text(
                                                text = "需与 Bark App 加密参数一致",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.textSecondary,
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = barkEncryptionEnabled,
                                        onCheckedChange = {
                                            barkEncryptionEnabled = it
                                            formError = null
                                        },
                                        colors = bentoSwitchColors(),
                                    )
                                }

                                if (barkEncryptionEnabled) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        BarkEncryptionAlgorithms.forEach { algo ->
                                            val selected = barkEncryptionAlgorithm == algo
                                            Surface(
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(999.dp))
                                                    .clickable { barkEncryptionAlgorithm = algo },
                                                shape = RoundedCornerShape(999.dp),
                                                color = if (selected) c.primary else c.cardSurface,
                                            ) {
                                                Text(
                                                    text = algo,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = FontFamily.Monospace,
                                                    ),
                                                    color = if (selected) Color.White else c.textSecondary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = barkEncryptionKey,
                                        onValueChange = { barkEncryptionKey = it },
                                        label = { Text("密钥（Key）") },
                                        placeholder = { Text("16 / 24 / 32 字节 UTF-8 字符串") },
                                        singleLine = true,
                                        isError = encryptionError != null && barkEncryptionKey.isNotEmpty(),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = bentoDialogTextFieldColors(),
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    OutlinedTextField(
                                        value = barkEncryptionIv,
                                        onValueChange = { barkEncryptionIv = it },
                                        label = { Text("偏移量（IV / Nonce）") },
                                        placeholder = { Text("CBC 需 16 字节，GCM 需 12 字节") },
                                        singleLine = true,
                                        isError = encryptionError != null && barkEncryptionIv.isNotEmpty(),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = bentoDialogTextFieldColors(),
                                        modifier = Modifier.fillMaxWidth(),
                                    )

                                    encryptionError?.let { err ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = c.errorContainer,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            Text(
                                                text = err,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = c.errorText,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (channelType == ChannelType.ANDROID_RELAY) {
                        Text(
                            text = "安卓跨网互传配置（端到端加密）",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.successText,
                        )

                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = c.innerSurface,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "对准收通知安卓机「设置 → 本机接收」里的二维码直接扫描，或粘贴 NB1 配对码自动填入。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                dialogScanLauncher.launch(Intent(context, QrScanActivity::class.java))
                                            },
                                        shape = RoundedCornerShape(999.dp),
                                        color = c.heroActionContainer,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.QrCodeScanner,
                                                contentDescription = null,
                                                tint = c.heroActionContent,
                                                modifier = Modifier.size(16.dp),
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "扫二维码",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = c.heroActionContent,
                                            )
                                        }
                                    }

                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                val clipText = cm?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                                                if (clipText.isBlank()) {
                                                    formError = "剪贴板为空，请先在接收端手机复制配对码"
                                                } else {
                                                    relayPairingInput = clipText.trim()
                                                    applyPairingCode(clipText)
                                                }
                                            },
                                        shape = RoundedCornerShape(999.dp),
                                        color = c.primaryContainer,
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentPaste,
                                                contentDescription = null,
                                                tint = c.onPrimaryContainer,
                                                modifier = Modifier.size(15.dp),
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Text(
                                                text = "粘贴配对码",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = c.onPrimaryContainer,
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = relayPairingInput,
                                    onValueChange = { value ->
                                        relayPairingInput = value
                                        if (value.trim().startsWith(RelayCrypto.PAIRING_PREFIX, ignoreCase = true)) {
                                            applyPairingCode(value)
                                        }
                                    },
                                    label = { Text("或手动粘贴配对码（NB1:...）") },
                                    placeholder = { Text("NB1:eyJzIjoiaHR0cHM6Ly9udGZ5LnNoIi...") },
                                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    colors = bentoDialogTextFieldColors(),
                                    modifier = Modifier.fillMaxWidth(),
                                )

                                relayPairingNotice?.let { notice ->
                                    Text(
                                        text = notice,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.successText,
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = relayServerUrl,
                            onValueChange = {
                                relayServerUrl = it
                                formError = null
                            },
                            label = { Text("中继服务器地址") },
                            placeholder = { Text(DEFAULT_RELAY_SERVER_URL) },
                            supportingText = {
                                Text(
                                    "默认使用免费公共中继 ntfy.sh，全程密文中转；也支持填自建/镜像地址",
                                    color = c.mutedText,
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = bentoDialogTextFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = relayTopic,
                            onValueChange = {
                                relayTopic = it
                                formError = null
                            },
                            label = { Text("接收频道 Topic") },
                            placeholder = { Text("粘贴配对码后自动填入") },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = bentoDialogTextFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = relaySecretKey,
                            onValueChange = {
                                relaySecretKey = it
                                formError = null
                            },
                            label = { Text("端到端加密密钥（AES-256-GCM）") },
                            placeholder = { Text("32 字节密钥，粘贴配对码后自动填入") },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = bentoDialogTextFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("标题显示来源设备", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                                Text(
                                    "接收端标题显示 [本机名称]，并按来源设备自动分组",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                            Switch(
                                checked = relayShowDeviceName,
                                onCheckedChange = { relayShowDeviceName = it },
                                colors = bentoSwitchColors(),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("标题显示来源应用", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                                Text(
                                    "如「[备用机] 微信 · 张三」",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                            Switch(
                                checked = relayShowAppName,
                                onCheckedChange = { relayShowAppName = it },
                                colors = bentoSwitchColors(),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("自动识别验证码", style = MaterialTheme.typography.bodyLarge, color = c.textPrimary)
                                Text(
                                    "接收端安卓通知栏直接附带「复制验证码」快捷按钮",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                            Switch(
                                checked = relayOtpAutoExtract,
                                onCheckedChange = { relayOtpAutoExtract = it },
                                colors = bentoSwitchColors(),
                            )
                        }
                    } else {
                        Text(
                            text = "Webhook / 机器人配置",
                            style = MaterialTheme.typography.titleSmall,
                            color = if (c.isDark) c.accentCyan else c.primary,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "一键套用常用模板（国内安卓推荐飞书 / 钉钉 / 企业微信）：",
                                style = MaterialTheme.typography.labelSmall,
                                color = c.textSecondary,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                WebhookPresets.all.forEach { preset ->
                                    val isSelected = selectedPreset?.id == preset.id
                                    Surface(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                val prevPresetName = selectedPreset?.defaultChannelName
                                                selectedPreset = preset
                                                webhookMethod = preset.method
                                                webhookHeadersJson = preset.headersJson
                                                webhookBodyTemplate = preset.bodyTemplate
                                                if (!isEditing && (name == "Webhook 通道" || name == prevPresetName || name.isBlank())) {
                                                    name = preset.defaultChannelName
                                                }
                                                formError = null
                                            },
                                        shape = RoundedCornerShape(999.dp),
                                        color = if (isSelected) c.primaryContainer else c.innerSurface,
                                        border = if (isSelected) BorderStroke(1.dp, c.primary) else null,
                                    ) {
                                        Text(
                                            text = preset.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) c.onPrimaryContainer else c.textPrimary,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                            selectedPreset?.let { preset ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = c.innerSurface,
                                ) {
                                    Text(
                                        text = preset.tip,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = c.textSecondary,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = webhookUrl,
                            onValueChange = {
                                webhookUrl = it
                                formError = null
                            },
                            label = { Text("目标 URL") },
                            placeholder = { Text(selectedPreset?.urlPlaceholder ?: "https://example.com/webhook") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = bentoDialogTextFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("请求方法", style = MaterialTheme.typography.labelLarge, color = c.textPrimary)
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
                                    listOf("POST", "PUT").forEach { method ->
                                        val selected = webhookMethod == method
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (selected) c.cardSurface else Color.Transparent)
                                                .clickable { webhookMethod = method }
                                                .padding(vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = method,
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    fontFamily = FontFamily.Monospace,
                                                ),
                                                color = if (selected) c.textPrimary else c.textSecondary,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = webhookHeadersJson,
                            onValueChange = { webhookHeadersJson = it },
                            label = { Text("Headers（JSON）") },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            colors = bentoDialogTextFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        OutlinedTextField(
                            value = webhookBodyTemplate,
                            onValueChange = { webhookBodyTemplate = it },
                            label = { Text("请求体模板") },
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            minLines = 4,
                            maxLines = 7,
                            shape = RoundedCornerShape(16.dp),
                            colors = bentoDialogTextFieldColors(),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Text(
                            text = "点击插入模板变量：",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            WebhookPlaceholders.forEach { token ->
                                Surface(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { webhookBodyTemplate += token },
                                    shape = RoundedCornerShape(999.dp),
                                    color = c.innerSurface,
                                ) {
                                    Text(
                                        text = token,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = FontFamily.Monospace,
                                        ),
                                        color = if (c.isDark) c.accentCyan else c.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }

                    BentoDivider()

                    Text(
                        text = "应用筛选",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (c.isDark) c.accentCyan else c.primary,
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        FilterMode.entries.forEach { mode ->
                            val selected = packageFilterMode == mode
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { packageFilterMode = mode },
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

                    if (packageFilterMode != FilterMode.ALL) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showAppPicker = true },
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
                                    text = "选择应用（已选 ${filteredPackages.size} 个）",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.textPrimary,
                                )
                            }
                        }
                    }

                    formError?.let { err ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = c.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.errorText,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))
                }

                BentoDivider()

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("取消", color = c.textSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.heroActionContainer,
                            contentColor = c.heroActionContent,
                        ),
                        onClick = {
                            val trimmedName = name.trim()
                            if (trimmedName.isEmpty()) {
                                formError = "请填写通道名称"
                                return@Button
                            }
                            val resultConfig = if (channelType == ChannelType.BARK) {
                                val trimmedUrl = barkServerUrl.trim().ifEmpty { "https://api.day.app" }
                                val trimmedKey = barkDeviceKey.trim()
                                if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
                                    formError = "Bark 服务器地址必须以 http:// 或 https:// 开头"
                                    return@Button
                                }
                                if (trimmedKey.isEmpty()) {
                                    formError = "请填写 Bark Device Key"
                                    return@Button
                                }
                                if (barkEncryptionEnabled && encryptionError != null) {
                                    formError = encryptionError
                                    return@Button
                                }
                                ChannelConfig(
                                    id = existingChannel?.id ?: UUID.randomUUID().toString(),
                                    name = trimmedName,
                                    type = ChannelType.BARK,
                                    enabled = enabled,
                                    packageFilterMode = packageFilterMode,
                                    filteredPackages = filteredPackages,
                                    bark = BarkConfig(
                                        serverUrl = trimmedUrl,
                                        deviceKey = trimmedKey,
                                        sound = barkSound.trim(),
                                        groupByApp = barkGroupMode != BarkGroupMode.NONE,
                                        groupMode = barkGroupMode,
                                        showAppNameInTitle = barkShowAppNameInTitle,
                                        showDeviceNameInTitle = barkShowDeviceNameInTitle,
                                        iconUrl = barkIconUrl.trim(),
                                        level = barkLevel,
                                        isArchive = barkIsArchive,
                                        otpAutoExtract = barkOtpAutoExtract,
                                        otpAutoCopy = barkOtpAutoCopy,
                                        otpElevateTimeSensitive = barkOtpElevateTimeSensitive,
                                        encryptionEnabled = barkEncryptionEnabled,
                                        encryptionAlgorithm = barkEncryptionAlgorithm,
                                        encryptionKey = barkEncryptionKey,
                                        encryptionIv = barkEncryptionIv,
                                    ),
                                    relay = null,
                                    webhook = null,
                                )
                            } else if (channelType == ChannelType.ANDROID_RELAY) {
                                val normalizedUrl = RelayCrypto.normalizeServerUrl(
                                    relayServerUrl.trim().ifEmpty { DEFAULT_RELAY_SERVER_URL },
                                )
                                if (normalizedUrl == null) {
                                    formError = "中继服务器地址必须以 http:// 或 https:// 开头"
                                    return@Button
                                }
                                val trimmedTopic = relayTopic.trim()
                                if (!RelayCrypto.isValidTopic(trimmedTopic)) {
                                    formError = "请粘贴有效配对码，或填写 6–64 位频道 Topic"
                                    return@Button
                                }
                                val keyErr = RelayCrypto.validateKey(relaySecretKey)
                                if (keyErr != null) {
                                    formError = keyErr
                                    return@Button
                                }
                                ChannelConfig(
                                    id = existingChannel?.id ?: UUID.randomUUID().toString(),
                                    name = trimmedName,
                                    type = ChannelType.ANDROID_RELAY,
                                    enabled = enabled,
                                    packageFilterMode = packageFilterMode,
                                    filteredPackages = filteredPackages,
                                    bark = null,
                                    relay = AndroidRelayConfig(
                                        serverUrl = normalizedUrl,
                                        topic = trimmedTopic,
                                        secretKey = relaySecretKey,
                                        showDeviceNameInTitle = relayShowDeviceName,
                                        showAppNameInTitle = relayShowAppName,
                                        otpAutoExtract = relayOtpAutoExtract,
                                    ),
                                    webhook = null,
                                )
                            } else {
                                val trimmedUrl = webhookUrl.trim()
                                if (!trimmedUrl.startsWith("http://") && !trimmedUrl.startsWith("https://")) {
                                    formError = "Webhook URL 必须以 http:// 或 https:// 开头"
                                    return@Button
                                }
                                ChannelConfig(
                                    id = existingChannel?.id ?: UUID.randomUUID().toString(),
                                    name = trimmedName,
                                    type = ChannelType.WEBHOOK,
                                    enabled = enabled,
                                    packageFilterMode = packageFilterMode,
                                    filteredPackages = filteredPackages,
                                    bark = null,
                                    relay = null,
                                    webhook = WebhookConfig(
                                        url = trimmedUrl,
                                        method = webhookMethod,
                                        headersJson = webhookHeadersJson.trim()
                                            .ifEmpty { defaultWebhook.headersJson },
                                        bodyTemplate = webhookBodyTemplate.ifBlank { defaultWebhook.bodyTemplate },
                                    ),
                                )
                            }
                            onSave(resultConfig)
                        },
                    ) {
                        Text("保存通道")
                    }
                }
            }
        }
    }

    if (showAppPicker) {
        AppPickerDialog(
            title = "选择通道筛选应用",
            installedApps = installedApps,
            isLoading = isLoadingApps,
            initialSelectedPackages = filteredPackages,
            onRequestLoad = onLoadInstalledApps,
            onDismiss = { showAppPicker = false },
            onConfirm = { picked ->
                filteredPackages = picked
                showAppPicker = false
            },
        )
    }
}
