package com.notifybridge.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.notifybridge.app.core.model.DeliveryLog
import com.notifybridge.app.ui.theme.BentoCard
import com.notifybridge.app.ui.theme.FloatingNavBottomPadding
import com.notifybridge.app.ui.theme.StatusPill
import com.notifybridge.app.ui.theme.bridgeColors
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class LogFilter(val label: String) {
    ALL("全部"),
    SUCCESS("成功"),
    FAILURE("失败"),
}

private val logTimeFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd HH:mm:ss")

@Composable
fun LogsScreen(
    logs: List<DeliveryLog>,
    onClearLogs: () -> Unit,
) {
    val c = bridgeColors
    var filter by remember { mutableStateOf(LogFilter.ALL) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val successCount = remember(logs) { logs.count { it.success } }
    val failureCount = remember(logs) { logs.size - successCount }

    val filteredLogs = remember(logs, filter) {
        when (filter) {
            LogFilter.ALL -> logs
            LogFilter.SUCCESS -> logs.filter { it.success }
            LogFilter.FAILURE -> logs.filter { !it.success }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 14.dp,
            bottom = FloatingNavBottomPadding,
        ),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "投递记录",
                        style = MaterialTheme.typography.headlineMedium,
                        color = c.textPrimary,
                    )
                    Text(
                        text = "共 ${logs.size} 条 · 成功 $successCount · 失败 $failureCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = c.textSecondary,
                    )
                }

                if (logs.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showClearConfirm = true },
                        shape = RoundedCornerShape(999.dp),
                        color = c.errorContainer,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                tint = c.errorText,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "清空",
                                style = MaterialTheme.typography.labelMedium,
                                color = c.errorText,
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LogFilter.entries.forEach { option ->
                    val selected = filter == option
                    val count = when (option) {
                        LogFilter.ALL -> logs.size
                        LogFilter.SUCCESS -> successCount
                        LogFilter.FAILURE -> failureCount
                    }
                    Surface(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { filter = option },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) c.heroActionContainer else c.cardSurface,
                        shadowElevation = if (!selected && !c.isDark) 2.dp else 0.dp,
                    ) {
                        Text(
                            text = "${option.label} $count",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) c.heroActionContent else c.textSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        if (filteredLogs.isEmpty()) {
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
                            .padding(30.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = c.mutedText,
                            modifier = Modifier.size(34.dp),
                        )
                        Text(
                            text = if (logs.isEmpty()) "暂无投递记录" else "当前筛选下没有记录",
                            style = MaterialTheme.typography.titleSmall,
                            color = c.textPrimary,
                        )
                        Text(
                            text = "通知转发后将在这里显示状态码、耗时与错误原因。",
                            style = MaterialTheme.typography.bodySmall,
                            color = c.textSecondary,
                        )
                    }
                }
            }
        } else {
            items(filteredLogs, key = { it.id }) { log ->
                DeliveryLogBentoCard(log = log)
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = c.dialogSurface,
            shape = RoundedCornerShape(26.dp),
            title = { Text("清空投递记录", color = c.textPrimary) },
            text = { Text("确定清空全部 ${logs.size} 条投递记录吗？", color = c.textSecondary) },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearLogs()
                        showClearConfirm = false
                    },
                ) {
                    Text("清空", color = c.errorText)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("取消", color = c.textSecondary)
                }
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeliveryLogBentoCard(log: DeliveryLog) {
    val c = bridgeColors
    val timeText = remember(log.timestamp) {
        Instant.ofEpochMilli(log.timestamp)
            .atZone(ZoneId.systemDefault())
            .format(logTimeFormatter)
    }

    BentoCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (log.success) c.successContainer else c.errorContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (log.success) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                        contentDescription = null,
                        tint = if (log.success) c.successText else c.errorText,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = log.appName,
                        style = MaterialTheme.typography.titleSmall,
                        color = c.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${log.channelName} · ${log.channelType.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Text(
                    text = timeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = c.mutedText,
                )
            }

            if (log.title.isNotBlank() || log.bodyPreview.isNotBlank()) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (log.title.isNotBlank()) {
                        Text(
                            text = log.title,
                            style = MaterialTheme.typography.bodyLarge,
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (log.bodyPreview.isNotBlank()) {
                        Text(
                            text = log.bodyPreview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                log.statusCode?.let { code ->
                    MonoMetaPill(
                        text = "HTTP $code",
                        containerColor = if (log.success) c.successContainer else c.errorContainer,
                        contentColor = if (log.success) c.successText else c.errorText,
                    )
                } ?: StatusPill(
                    text = if (log.success) "成功" else "失败",
                    containerColor = if (log.success) c.successContainer else c.errorContainer,
                    contentColor = if (log.success) c.successText else c.errorText,
                )

                MonoMetaPill(
                    text = "${log.latencyMs} ms",
                    containerColor = c.innerSurface,
                    contentColor = c.textSecondary,
                )

                if (log.attempt > 1) {
                    StatusPill(
                        text = "重试 ${log.attempt - 1} 次",
                        containerColor = c.warningContainer,
                        contentColor = c.warningText,
                        icon = Icons.Rounded.Schedule,
                    )
                }
            }

            if (!log.success && !log.errorMessage.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = c.errorContainer,
                ) {
                    Text(
                        text = log.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = c.errorText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun MonoMetaPill(
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = containerColor,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = contentColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}
