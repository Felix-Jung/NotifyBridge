package com.notifybridge.app.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.notifybridge.app.R
import com.notifybridge.app.core.model.AppSettings
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.DeliveryLog
import com.notifybridge.app.service.ReceiveSnapshot
import com.notifybridge.app.service.ReceiveStatus
import com.notifybridge.app.ui.theme.BentoCard
import com.notifybridge.app.ui.theme.BentoDivider
import com.notifybridge.app.ui.theme.FloatingNavBottomPadding
import com.notifybridge.app.ui.theme.StatusPill
import com.notifybridge.app.ui.theme.bentoSwitchColors
import com.notifybridge.app.ui.theme.bridgeColors
import com.notifybridge.app.ui.theme.liquidScaleOnPress
import com.notifybridge.app.util.PermissionHelper
import com.notifybridge.app.util.PermissionStatus
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val feedTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

@Composable
fun DashboardScreen(
    settings: AppSettings,
    channels: List<ChannelConfig>,
    logs: List<DeliveryLog>,
    listenerConnected: Boolean,
    receiveSnapshot: ReceiveSnapshot,
    permissionStatus: PermissionStatus,
    isSendingTest: Boolean,
    onToggleMasterForwarding: (Boolean) -> Unit,
    onRequestPostNotifications: () -> Unit,
    onSendTestNotification: () -> Unit,
    onRebindListener: () -> Unit,
    onNavigateToChannels: () -> Unit,
    onNavigateToLogs: () -> Unit,
    onNavigateToSettings: () -> Unit,
) {
    val c = bridgeColors
    val context = LocalContext.current
    val enabledChannelCount = remember(channels) { channels.count { it.enabled } }
    val channelTypesSummary = remember(channels) {
        val types = channels.filter { it.enabled }.map { it.type.displayName }.distinct()
        if (types.isEmpty()) "尚未启用通道" else types.joinToString(" / ")
    }

    val todayStats = remember(logs) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        var success = 0
        var failure = 0
        var latencySum = 0L
        var latencyCount = 0
        logs.forEach { log ->
            val logDate = Instant.ofEpochMilli(log.timestamp).atZone(zone).toLocalDate()
            if (logDate == today) {
                if (log.success) {
                    success++
                    if (log.latencyMs > 0L) {
                        latencySum += log.latencyMs
                        latencyCount++
                    }
                } else {
                    failure++
                }
            }
        }
        val avgLatency = if (latencyCount > 0) latencySum / latencyCount else logs.firstOrNull { it.success && it.latencyMs > 0L }?.latencyMs
        Triple(success, failure, avgLatency)
    }

    val missingPermissionsCount = remember(permissionStatus) {
        var count = 0
        if (!permissionStatus.notificationListenerEnabled) count++
        if (!permissionStatus.postNotificationsGranted) count++
        if (!permissionStatus.ignoringBatteryOptimizations) count++
        count
    }

    val recentLogs = remember(logs) { logs.take(3) }

    val (statusLabel, statusDetail, statusDotColor, statusPillBg, statusPillFg) = when {
        !permissionStatus.notificationListenerEnabled -> HeroStatus(
            label = "未授权",
            detail = "请先授予系统「通知使用权」以开启实时转发",
            dotColor = c.error,
            pillBg = c.errorContainer,
            pillFg = c.errorText,
        )
        !listenerConnected -> HeroStatus(
            label = "等待重连",
            detail = "已获取授权，可点击「重连服务」恢复连接",
            dotColor = c.warning,
            pillBg = c.warningContainer,
            pillFg = c.warningText,
        )
        !settings.forwardingEnabled -> HeroStatus(
            label = "已暂停",
            detail = "监听服务正常运行，当前总开关已关闭",
            dotColor = c.mutedText,
            pillBg = c.innerSurface,
            pillFg = c.textSecondary,
        )
        else -> HeroStatus(
            label = "已连接",
            detail = "实时监听中，新通知将毫秒级流转至目标设备",
            dotColor = c.success,
            pillBg = c.successContainer,
            pillFg = c.successText,
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 14.dp,
            bottom = FloatingNavBottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Top Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = Color.Transparent,
                        border = com.notifybridge.app.ui.theme.liquidGlassBorder(c.isDark, width = 0.9.dp),
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_app_logo),
                            contentDescription = "通知流转图标",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            text = "通知流转",
                            style = MaterialTheme.typography.titleLarge,
                            color = c.textPrimary,
                        )
                        Text(
                            text = "$enabledChannelCount 个通道在线 · $channelTypesSummary",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable(onClick = onNavigateToChannels),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Live breathing pulse halo when actively forwarding.
                val pulseLive = permissionStatus.notificationListenerEnabled && listenerConnected && settings.forwardingEnabled
                if (pulseLive) {
                    val pulse = rememberInfiniteTransition(label = "liveDotPulse")
                    val haloScale by pulse.animateFloat(
                        initialValue = 1f,
                        targetValue = 2.4f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1400, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Restart,
                        ),
                        label = "haloScale",
                    )
                    val haloAlpha by pulse.animateFloat(
                        initialValue = 0.65f,
                        targetValue = 0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1400, easing = FastOutSlowInEasing),
                            repeatMode = RepeatMode.Restart,
                        ),
                        label = "haloAlpha",
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = statusPillBg,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(14.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .graphicsLayer {
                                            scaleX = haloScale
                                            scaleY = haloScale
                                            alpha = haloAlpha
                                        }
                                        .background(statusDotColor, CircleShape),
                                )
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .background(statusDotColor, CircleShape),
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = statusLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = statusPillFg,
                                maxLines = 1,
                            )
                        }
                    }
                } else {
                    StatusPill(
                        text = statusLabel,
                        containerColor = statusPillBg,
                        contentColor = statusPillFg,
                        dotColor = statusDotColor,
                    )
                }
            }
        }

        // Hero Bento Bridge Card
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(26.dp),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(c.heroGlowPrimary, c.heroGlowSecondary, Color.Transparent),
                                center = Offset(x = 80f, y = 40f),
                                radius = 780f,
                            ),
                        )
                        .padding(20.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (c.isDark) Color.White.copy(alpha = 0.08f) else c.primaryContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "Android",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (c.isDark) c.textPrimary else c.onPrimaryContainer,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.SwapHoriz,
                                            contentDescription = null,
                                            tint = if (c.isDark) c.accentCyan else c.primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = if (settings.receiveEnabled || channels.any { it.type != ChannelType.BARK }) {
                                                "多端"
                                            } else {
                                                "iPhone"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (c.isDark) c.accentCyan else c.onPrimaryContainer,
                                        )
                                    }
                                }

                                if (settings.receiveEnabled) {
                                    val (rxBg, rxFg, rxDot) = when (receiveSnapshot.status) {
                                        ReceiveStatus.CONNECTED -> Triple(c.successContainer, c.successText, c.success)
                                        ReceiveStatus.CONNECTING, ReceiveStatus.RECONNECTING -> Triple(c.warningContainer, c.warningText, c.warning)
                                        ReceiveStatus.STOPPED -> Triple(c.innerSurface, c.textSecondary, c.mutedText)
                                    }
                                    Box(modifier = Modifier.clickable(onClick = onNavigateToSettings)) {
                                        StatusPill(
                                            text = if (receiveSnapshot.receivedCount > 0) {
                                                "${receiveSnapshot.status.displayName} · ${receiveSnapshot.receivedCount}"
                                            } else {
                                                receiveSnapshot.status.displayName
                                            },
                                            containerColor = rxBg,
                                            contentColor = rxFg,
                                            dotColor = rxDot,
                                        )
                                    }
                                }

                                todayStats.third?.let { ms ->
                                    StatusPill(
                                        text = "$ms ms",
                                        containerColor = if (c.isDark) c.accentCyanContainer else c.innerSurface,
                                        contentColor = if (c.isDark) c.accentCyan else c.textSecondary,
                                        icon = Icons.Rounded.Speed,
                                    )
                                }
                            }

                            Switch(
                                checked = settings.forwardingEnabled,
                                onCheckedChange = onToggleMasterForwarding,
                                colors = bentoSwitchColors(),
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = when {
                                    !permissionStatus.notificationListenerEnabled -> "等待授予监听权限"
                                    !listenerConnected -> "监听服务待重连"
                                    !settings.forwardingEnabled -> "流转引擎已暂停"
                                    else -> "跨端通知桥已就绪"
                                },
                                style = MaterialTheme.typography.headlineMedium,
                                color = c.textPrimary,
                            )
                            Text(
                                text = statusDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.textSecondary,
                            )
                        }

                        // Dual Inner KPI Bento Tiles
                        val todayTotal = todayStats.first + todayStats.second
                        val successRateText = if (todayTotal == 0) {
                            "--"
                        } else {
                            "${(todayStats.first * 100) / todayTotal}%"
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            KpiTile(
                                label = "今日已送达",
                                value = todayStats.first.toString(),
                                subtext = if (todayStats.second > 0) "失败 ${todayStats.second}" else "零投递异常",
                                valueColor = c.textPrimary,
                                subtextColor = if (todayStats.second > 0) c.errorText else c.successText,
                                modifier = Modifier.weight(1f),
                            )
                            KpiTile(
                                label = "转发成功率",
                                value = successRateText,
                                subtext = if (todayTotal == 0) "今日暂无数据" else "共 $todayTotal 条",
                                valueColor = if (todayTotal > 0 && todayStats.second == 0) c.successText else c.primary,
                                subtextColor = c.textSecondary,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable(onClick = onNavigateToLogs),
                            )
                        }

                        // Dual Pill Quick Actions with tactile spring bounce
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            val testInteraction = remember { MutableInteractionSource() }
                            Button(
                                onClick = onSendTestNotification,
                                enabled = !isSendingTest,
                                interactionSource = testInteraction,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(46.dp)
                                    .liquidScaleOnPress(testInteraction),
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = c.heroActionContainer,
                                    contentColor = c.heroActionContent,
                                    disabledContainerColor = c.heroActionContainer.copy(alpha = 0.5f),
                                    disabledContentColor = c.heroActionContent.copy(alpha = 0.7f),
                                ),
                                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            ) {
                                if (isSendingTest) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = c.heroActionContent,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = null,
                                        modifier = Modifier.size(17.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("发送测试通知", style = MaterialTheme.typography.labelLarge)
                            }

                            Surface(
                                modifier = Modifier
                                    .weight(0.85f)
                                    .height(46.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onRebindListener),
                                shape = RoundedCornerShape(999.dp),
                                color = if (c.isDark) Color.White.copy(alpha = 0.08f) else c.innerSurface,
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = c.textPrimary,
                                        modifier = Modifier.size(17.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "重连服务",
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

        // System Permissions & Keep-Alive Bento Card
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "系统保活与权限",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary,
                        )
                        if (missingPermissionsCount > 0) {
                            StatusPill(
                                text = "${missingPermissionsCount}项待优化",
                                containerColor = c.warningContainer,
                                contentColor = c.warningText,
                            )
                        } else {
                            StatusPill(
                                text = "全部就绪",
                                containerColor = c.successContainer,
                                contentColor = c.successText,
                                icon = Icons.Rounded.CheckCircle,
                            )
                        }
                    }

                    PermissionRow(
                        icon = Icons.Rounded.NotificationsActive,
                        title = "通知使用权",
                        subtitle = "读取系统通知并推送至 iPhone",
                        granted = permissionStatus.notificationListenerEnabled,
                        actionLabel = "去开启",
                        onAction = { PermissionHelper.openNotificationListenerSettings(context) },
                    )

                    BentoDivider(modifier = Modifier.padding(start = 52.dp))

                    PermissionRow(
                        icon = Icons.Rounded.Notifications,
                        title = "通知展示权限",
                        subtitle = "Android 13+ 显示后台保活状态栏",
                        granted = permissionStatus.postNotificationsGranted,
                        actionLabel = "去开启",
                        onAction = onRequestPostNotifications,
                    )

                    BentoDivider(modifier = Modifier.padding(start = 52.dp))

                    PermissionRow(
                        icon = Icons.Rounded.BatteryAlert,
                        title = "忽略电池优化",
                        subtitle = "防止系统休眠或误杀后台监听进程",
                        granted = permissionStatus.ignoringBatteryOptimizations,
                        actionLabel = "去设置",
                        onAction = { PermissionHelper.openBatteryOptimizationSettings(context) },
                    )
                }
            }
        }

        // Recent Deliveries Bento Card
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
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
                        Text(
                            text = "最近转发",
                            style = MaterialTheme.typography.titleMedium,
                            color = c.textPrimary,
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onNavigateToLogs)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "全部记录",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (c.isDark) c.accentCyan else c.primary,
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = if (c.isDark) c.accentCyan else c.primary,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }

                    if (recentLogs.isEmpty()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = c.innerSurface,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 22.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = null,
                                    tint = c.mutedText,
                                    modifier = Modifier.size(26.dp),
                                )
                                Text(
                                    text = "暂无转发记录",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                )
                                Text(
                                    text = "添加 Bark 或 Webhook 通道后点击「发送测试通知」即可验证。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                        }
                    } else {
                        recentLogs.forEachIndexed { idx, log ->
                            RecentFeedRow(log = log, onClick = onNavigateToLogs)
                            if (idx < recentLogs.lastIndex) {
                                BentoDivider(modifier = Modifier.padding(start = 52.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class HeroStatus(
    val label: String,
    val detail: String,
    val dotColor: Color,
    val pillBg: Color,
    val pillFg: Color,
)

@Composable
private fun KpiTile(
    label: String,
    value: String,
    subtext: String,
    valueColor: Color,
    subtextColor: Color,
    modifier: Modifier = Modifier,
) {
    val c = bridgeColors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = c.innerSurface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = c.textSecondary,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                color = valueColor,
                maxLines = 1,
            )
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall,
                color = subtextColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    val c = bridgeColors
    val badgeBg = if (granted) c.successContainer else c.warningContainer
    val badgeFg = if (granted) c.successText else c.warningText

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(badgeBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = badgeFg,
                modifier = Modifier.size(20.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = c.textPrimary,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (granted) {
            StatusPill(
                text = "已授权",
                containerColor = c.successContainer,
                contentColor = c.successText,
            )
        } else {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onAction),
                shape = RoundedCornerShape(999.dp),
                color = c.primaryContainer,
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = c.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun RecentFeedRow(
    log: DeliveryLog,
    onClick: () -> Unit,
) {
    val c = bridgeColors
    val timeText = remember(log.timestamp) {
        Instant.ofEpochMilli(log.timestamp)
            .atZone(ZoneId.systemDefault())
            .format(feedTimeFormatter)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(if (log.success) c.successContainer else c.errorContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (log.success) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                contentDescription = null,
                tint = if (log.success) c.successText else c.errorText,
                modifier = Modifier.size(19.dp),
            )
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = log.appName,
                    style = MaterialTheme.typography.titleSmall,
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$timeText · ${log.latencyMs} ms",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = c.mutedText,
                    maxLines = 1,
                )
            }
            Text(
                text = listOf(log.title, log.bodyPreview).filter { it.isNotBlank() }.joinToString(" · ")
                    .ifBlank { log.channelName },
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
