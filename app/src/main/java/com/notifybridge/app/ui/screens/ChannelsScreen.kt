package com.notifybridge.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Http
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.FilterMode
import com.notifybridge.app.ui.theme.BentoCard
import com.notifybridge.app.ui.theme.BentoDivider
import com.notifybridge.app.ui.theme.FloatingNavBottomPadding
import com.notifybridge.app.ui.theme.StatusPill
import com.notifybridge.app.ui.theme.bentoSwitchColors
import com.notifybridge.app.ui.theme.bridgeColors

@Composable
fun ChannelsScreen(
    channels: List<ChannelConfig>,
    testingChannelId: String?,
    onAddBark: () -> Unit,
    onScanPairAndroid: () -> Unit,
    onAddWebhook: () -> Unit,
    onEditChannel: (ChannelConfig) -> Unit,
    onDeleteChannel: (ChannelConfig) -> Unit,
    onToggleChannel: (String, Boolean) -> Unit,
    onTestChannel: (ChannelConfig) -> Unit,
) {
    val c = bridgeColors
    var pendingDelete by remember { mutableStateOf<ChannelConfig?>(null) }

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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "推送通道",
                    style = MaterialTheme.typography.headlineMedium,
                    color = c.textPrimary,
                )
                Text(
                    text = "支持 Bark、安卓跨网互传与飞书/钉钉/企业微信 Webhook，可多通道并行推送",
                    style = MaterialTheme.typography.bodyMedium,
                    color = c.textSecondary,
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onAddBark,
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
                            imageVector = Icons.Rounded.PhoneIphone,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("新增 Bark", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(46.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onScanPairAndroid),
                        shape = RoundedCornerShape(999.dp),
                        color = c.cardSurface,
                        shadowElevation = if (c.isDark) 0.dp else 2.dp,
                        border = if (c.isDark) androidx.compose.foundation.BorderStroke(1.dp, c.cardBorder) else null,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = c.successText,
                                modifier = Modifier.size(17.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "扫码配对安卓",
                                style = MaterialTheme.typography.labelLarge,
                                color = c.textPrimary,
                                maxLines = 1,
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onAddWebhook),
                    shape = RoundedCornerShape(999.dp),
                    color = c.cardSurface,
                    shadowElevation = if (c.isDark) 0.dp else 1.5.dp,
                    border = if (c.isDark) androidx.compose.foundation.BorderStroke(1.dp, c.cardBorder) else null,
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (c.isDark) c.accentCyan else c.primary,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "新增 Webhook（内置飞书 / 钉钉 / 企业微信 / ntfy 模板）",
                            style = MaterialTheme.typography.labelLarge,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        if (channels.isEmpty()) {
            item {
                BentoCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    shape = RoundedCornerShape(24.dp),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = c.primaryContainer,
                            modifier = Modifier.size(64.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Hub,
                                    contentDescription = null,
                                    tint = c.onPrimaryContainer,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                        }
                        Text(
                            text = "还没有配置推送通道",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary,
                        )
                        Text(
                            text = "发往 iPhone 推荐用 Bark；发往另一台安卓机直接点「扫码配对安卓」扫对方二维码即可自动连上，或在 Webhook 里一键套用飞书 / 钉钉 / 企业微信机器人模板。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp),
                        ) {
                            Button(
                                onClick = onAddBark,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.primary,
                                    contentColor = c.onPrimary,
                                ),
                            ) {
                                Text("添加 Bark")
                            }
                            TextButton(onClick = onScanPairAndroid) {
                                Text("扫码配对", color = c.successText)
                            }
                            TextButton(onClick = onAddWebhook) {
                                Text("机器人模板", color = c.textSecondary)
                            }
                        }
                    }
                }
            }
        } else {
            items(channels, key = { it.id }) { channel ->
                ChannelBentoCard(
                    channel = channel,
                    isTesting = testingChannelId == channel.id,
                    testDisabled = testingChannelId != null,
                    onToggle = { enabled -> onToggleChannel(channel.id, enabled) },
                    onTest = { onTestChannel(channel) },
                    onEdit = { onEditChannel(channel) },
                    onDelete = { pendingDelete = channel },
                )
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = c.dialogSurface,
            shape = RoundedCornerShape(26.dp),
            title = { Text("删除通道", color = c.textPrimary) },
            text = { Text("确定删除推送通道「${target.name}」吗？该操作不可撤销。", color = c.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteChannel(target)
                        pendingDelete = null
                    },
                ) {
                    Text("删除", color = c.errorText)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("取消", color = c.textSecondary)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChannelBentoCard(
    channel: ChannelConfig,
    isTesting: Boolean,
    testDisabled: Boolean,
    onToggle: (Boolean) -> Unit,
    onTest: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val c = bridgeColors
    val isBark = channel.type == ChannelType.BARK
    val isRelay = channel.type == ChannelType.ANDROID_RELAY

    val badgeBg = when (channel.type) {
        ChannelType.BARK -> c.primaryContainer
        ChannelType.ANDROID_RELAY -> c.successContainer
        ChannelType.WEBHOOK -> c.accentCyanContainer
    }
    val badgeFg = when (channel.type) {
        ChannelType.BARK -> c.onPrimaryContainer
        ChannelType.ANDROID_RELAY -> c.successText
        ChannelType.WEBHOOK -> c.accentCyan
    }
    val badgeIcon = when (channel.type) {
        ChannelType.BARK -> Icons.Rounded.PhoneIphone
        ChannelType.ANDROID_RELAY -> Icons.Rounded.PhoneAndroid
        ChannelType.WEBHOOK -> Icons.Rounded.Http
    }

    val targetPreview = remember(channel) {
        when (channel.type) {
            ChannelType.BARK -> {
                val cfg = channel.bark
                if (cfg == null) {
                    "未配置 Bark 参数"
                } else {
                    val server = cfg.serverUrl.trim().removeSuffix("/")
                    val keyPreview = cfg.deviceKey.trim().let { key ->
                        when {
                            key.isEmpty() -> "未填写 Key"
                            key.length <= 8 -> key
                            else -> "${key.take(4)}…${key.takeLast(4)}"
                        }
                    }
                    "$server · $keyPreview"
                }
            }
            ChannelType.ANDROID_RELAY -> {
                val cfg = channel.relay
                if (cfg == null) {
                    "未配置安卓互传配对码"
                } else {
                    val server = cfg.serverUrl.trim().removeSuffix("/")
                    val topicPreview = cfg.topic.trim().let { t ->
                        when {
                            t.isEmpty() -> "未填写 Topic"
                            t.length <= 12 -> t
                            else -> "${t.take(7)}…${t.takeLast(4)}"
                        }
                    }
                    "$server · $topicPreview"
                }
            }
            ChannelType.WEBHOOK -> {
                val cfg = channel.webhook
                if (cfg == null || cfg.url.isBlank()) {
                    "未配置 Webhook URL"
                } else {
                    "${cfg.method.uppercase()} ${cfg.url.trim()}"
                }
            }
        }
    }

    val filterChipText = when (channel.packageFilterMode) {
        FilterMode.ALL -> "全部应用"
        FilterMode.ALLOWLIST -> "仅允许 ${channel.filteredPackages.size} 个"
        FilterMode.BLOCKLIST -> "排除 ${channel.filteredPackages.size} 个"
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    StatusPill(
                        text = channel.type.displayName,
                        containerColor = badgeBg,
                        contentColor = badgeFg,
                        icon = badgeIcon,
                    )
                    Text(
                        text = channel.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Switch(
                    checked = channel.enabled,
                    onCheckedChange = onToggle,
                    colors = bentoSwitchColors(),
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = c.innerSurface,
            ) {
                Text(
                    text = targetPreview,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = c.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusPill(
                    text = filterChipText,
                    containerColor = c.innerSurface,
                    contentColor = c.textSecondary,
                )

                if (isBark) {
                    val bark = channel.bark
                    if (bark != null) {
                        if (bark.encryptionEnabled) {
                            StatusPill(
                                text = "端到端加密 · ${bark.encryptionAlgorithm}",
                                containerColor = if (c.isDark) Color(0xFF1F2747) else c.primaryContainer,
                                contentColor = if (c.isDark) c.accentCyan else c.onPrimaryContainer,
                                icon = Icons.Rounded.Lock,
                            )
                        }
                        bark.level.takeIf { it.isNotBlank() && it != "active" }?.let { level ->
                            StatusPill(
                                text = level,
                                containerColor = c.warningContainer,
                                contentColor = c.warningText,
                            )
                        }
                    }
                } else if (isRelay) {
                    StatusPill(
                        text = "端到端加密 · AES-256-GCM",
                        containerColor = if (c.isDark) Color(0xFF132E24) else c.successContainer,
                        contentColor = c.successText,
                        icon = Icons.Rounded.Lock,
                    )
                }
            }

            BentoDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ChannelActionPill(
                    label = if (isTesting) "测试中" else "测试",
                    icon = Icons.AutoMirrored.Rounded.Send,
                    contentColor = if (c.isDark) c.accentCyan else c.primary,
                    containerColor = if (c.isDark) c.accentCyanContainer else c.primaryContainer,
                    loading = isTesting,
                    enabled = !testDisabled,
                    onClick = onTest,
                )

                ChannelActionPill(
                    label = "编辑",
                    icon = Icons.Rounded.Edit,
                    contentColor = c.textPrimary,
                    containerColor = c.innerSurface,
                    enabled = true,
                    onClick = onEdit,
                )

                Spacer(modifier = Modifier.weight(1f))

                ChannelActionPill(
                    label = "删除",
                    icon = Icons.Rounded.Delete,
                    contentColor = c.errorText,
                    containerColor = c.errorContainer,
                    enabled = true,
                    onClick = onDelete,
                )
            }
        }
    }
}

@Composable
private fun ChannelActionPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentColor: Color,
    containerColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    loading: Boolean = false,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(enabled = enabled, onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = containerColor.copy(alpha = if (enabled) 1f else 0.5f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = contentColor,
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
            )
        }
    }
}
