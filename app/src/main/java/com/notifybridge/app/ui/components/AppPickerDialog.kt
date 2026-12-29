package com.notifybridge.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.notifybridge.app.ui.theme.BentoDivider
import com.notifybridge.app.ui.theme.LiquidDialogSurface
import com.notifybridge.app.ui.theme.bentoDialogTextFieldColors
import com.notifybridge.app.ui.theme.bridgeColors
import com.notifybridge.app.util.InstalledAppInfo
import com.notifybridge.app.util.InstalledAppsHelper
import kotlin.math.abs

private val LightBadgePalette = listOf(
    Color(0xFFEEF2FF) to Color(0xFF3B5BDB),
    Color(0xFFE0F2FE) to Color(0xFF0284C7),
    Color(0xFFECFDF5) to Color(0xFF059669),
    Color(0xFFF3E8FF) to Color(0xFF7C3AED),
    Color(0xFFFFFBEB) to Color(0xFFD97706),
    Color(0xFFFFF1F2) to Color(0xFFE11D48),
)

private val DarkBadgePalette = listOf(
    Color(0xFF232B4D) to Color(0xFF93A5FF),
    Color(0xFF10324A) to Color(0xFF7DD3FC),
    Color(0xFF10362B) to Color(0xFF6EE7B7),
    Color(0xFF2D2047) to Color(0xFFC4B5FD),
    Color(0xFF3B2C12) to Color(0xFFFCD34D),
    Color(0xFF3E1926) to Color(0xFFFDA4AF),
)

@Composable
fun AppPickerDialog(
    title: String,
    installedApps: List<InstalledAppInfo>,
    isLoading: Boolean,
    initialSelectedPackages: Set<String>,
    onRequestLoad: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    val c = bridgeColors
    var searchQuery by remember { mutableStateOf("") }
    var selected by remember(initialSelectedPackages) { mutableStateOf(initialSelectedPackages) }
    var showSelectedOnly by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (installedApps.isEmpty()) {
            onRequestLoad(false)
        }
    }

    val trimmedQuery = searchQuery.trim()
    val canAddManualPackage = trimmedQuery.isNotEmpty() &&
        trimmedQuery.contains('.') &&
        !trimmedQuery.contains(' ') &&
        trimmedQuery !in selected

    val filteredApps = remember(installedApps, searchQuery, selected, showSelectedOnly) {
        val q = searchQuery.trim().lowercase()
        val combined = buildList {
            addAll(installedApps)
            val knownPackages = installedApps.mapTo(HashSet()) { it.packageName }
            selected.filter { it !in knownPackages }.sorted().forEach { pkg ->
                add(InstalledAppInfo(packageName = pkg, appName = pkg))
            }
        }
        combined.filter { app ->
            val matchesQuery = q.isEmpty() ||
                app.appName.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            val matchesSelection = !showSelectedOnly || app.packageName in selected
            matchesQuery && matchesSelection
        }.sortedWith(
            compareByDescending<InstalledAppInfo> { it.packageName in selected }
                .thenBy { it.appName.lowercase() },
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LiquidDialogSurface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .fillMaxHeight(0.88f)
                .imePadding(),
        ) {
            Column(modifier = Modifier.fillMaxHeight()) {
                // Header aligned with main screen branding + Liquid Glass pill controls
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(13.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = if (c.isDark) {
                                        listOf(Color(0xFF6366F1), Color(0xFF38BDF8))
                                    } else {
                                        listOf(Color(0xFF4353E8), Color(0xFF0EA5E9))
                                    },
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Apps,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(1.dp),
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = c.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = if (selected.isNotEmpty()) "已选择 ${selected.size} 个应用" else "搜索或点击勾选要筛选的应用",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.textSecondary,
                            maxLines = 1,
                        )
                    }
                    Surface(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !isLoading) { onRequestLoad(true) },
                        shape = CircleShape,
                        color = if (c.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.78f),
                        border = BorderStroke(
                            0.75.dp,
                            if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.92f),
                        ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "刷新应用列表",
                                tint = if (isLoading) c.mutedText else c.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    Surface(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss),
                        shape = CircleShape,
                        color = if (c.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.78f),
                        border = BorderStroke(
                            0.75.dp,
                            if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.92f),
                        ),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "关闭",
                                tint = c.textSecondary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                BentoDivider()

                // Search & Pill filters
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("搜索应用名称或包名") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = c.mutedText,
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "清除搜索",
                                        tint = c.mutedText,
                                    )
                                }
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = bentoDialogTextFieldColors(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterPill(
                                label = "全部",
                                selected = !showSelectedOnly,
                                onClick = { showSelectedOnly = false },
                            )
                            FilterPill(
                                label = "仅已选 ${selected.size}",
                                selected = showSelectedOnly,
                                onClick = { showSelectedOnly = true },
                            )
                        }

                        if (canAddManualPackage) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selected = selected + trimmedQuery },
                                shape = RoundedCornerShape(999.dp),
                                color = c.accentCyanContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = c.accentCyan,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "添加包名",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.accentCyan,
                                    )
                                }
                            }
                        } else if (selected.isNotEmpty()) {
                            Surface(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { selected = emptySet() },
                                shape = RoundedCornerShape(999.dp),
                                color = c.errorContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = c.errorText,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = "清空",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = c.errorText,
                                    )
                                }
                            }
                        }
                    }
                }

                BentoDivider()

                // App list
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    when {
                        isLoading && installedApps.isEmpty() -> {
                            Column(
                                modifier = Modifier.align(Alignment.Center),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(30.dp),
                                    color = c.primary,
                                    strokeWidth = 2.5.dp,
                                )
                                Text(
                                    text = "正在读取已安装应用…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = c.textSecondary,
                                )
                            }
                        }

                        filteredApps.isEmpty() -> {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(c.dialogInputSurface),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Apps,
                                        contentDescription = null,
                                        tint = c.mutedText,
                                        modifier = Modifier.size(24.dp),
                                    )
                                }
                                Text(
                                    text = if (showSelectedOnly && selected.isEmpty()) {
                                        "尚未勾选任何应用"
                                    } else if (searchQuery.isBlank()) {
                                        "未找到可启动应用"
                                    } else {
                                        "无匹配应用"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = c.textPrimary,
                                )
                                Text(
                                    text = "可在上方输入完整包名（如 com.tencent.mm）后点「添加包名」手动加入。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = c.textSecondary,
                                )
                            }
                        }

                        else -> {
                            LazyColumn(
                                modifier = Modifier.fillMaxHeight(),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(filteredApps, key = { it.packageName }) { app ->
                                    val checked = app.packageName in selected
                                    AppPickerRow(
                                        app = app,
                                        checked = checked,
                                        onToggle = {
                                            selected = if (checked) {
                                                selected - app.packageName
                                            } else {
                                                selected + app.packageName
                                            }
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                BentoDivider()

                // Footer aligned with ChannelEditDialog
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
                        onClick = { onConfirm(selected) },
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = c.heroActionContainer,
                            contentColor = c.heroActionContent,
                        ),
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        modifier = Modifier.height(42.dp),
                    ) {
                        Text(
                            text = "确定（${selected.size}）",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val c = bridgeColors
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = if (selected) {
            if (c.isDark) Color(0x884353E8) else c.primary
        } else {
            if (c.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.78f)
        },
        border = BorderStroke(
            width = 0.85.dp,
            color = if (selected) {
                if (c.isDark) Color(0xFF7DD3FC).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.35f)
            } else {
                if (c.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.92f)
            },
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (selected) Color.White else c.textSecondary,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun AppPickerRow(
    app: InstalledAppInfo,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    val c = bridgeColors
    val context = LocalContext.current
    val iconSizePx = with(LocalDensity.current) { 40.dp.roundToPx() }
    val appIcon by produceState<ImageBitmap?>(
        initialValue = InstalledAppsHelper.getCachedIcon(app.packageName),
        key1 = app.packageName,
        key2 = iconSizePx,
    ) {
        val cached = InstalledAppsHelper.getCachedIcon(app.packageName)
        if (cached != null) {
            value = cached
        } else {
            value = null
            value = InstalledAppsHelper.loadAppIcon(context, app.packageName, iconSizePx)
        }
    }
    val palette = if (c.isDark) DarkBadgePalette else LightBadgePalette
    val (badgeBg, badgeFg) = remember(app.packageName, c.isDark) {
        palette[abs(app.packageName.hashCode()) % palette.size]
    }
    val initial = remember(app.appName) {
        app.appName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    }

    val cardBrush = Brush.horizontalGradient(
        colors = if (checked) {
            if (c.isDark) {
                listOf(Color(0x704353E8), Color(0x450EA5E9))
            } else {
                listOf(Color(0xE8E6ECFF), Color(0xDCE0F4FF))
            }
        } else {
            if (c.isDark) {
                listOf(Color(0x991C2540), Color(0x88172038))
            } else {
                listOf(Color(0xCCFFFFFF), Color(0xB8FFFFFF))
            }
        },
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onToggle),
        shape = RoundedCornerShape(18.dp),
        color = Color.Transparent,
        border = if (checked) {
            BorderStroke(
                width = 1.15.dp,
                color = if (c.isDark) c.accentCyan.copy(alpha = 0.55f) else c.primary.copy(alpha = 0.45f),
            )
        } else {
            BorderStroke(
                width = 0.85.dp,
                color = if (c.isDark) Color.White.copy(alpha = 0.12f) else Color.White.copy(alpha = 0.92f),
            )
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(cardBrush)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val currentIcon = appIcon
            if (currentIcon != null) {
                Image(
                    bitmap = currentIcon,
                    contentDescription = app.appName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp)),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = badgeFg,
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp),
            ) {
                Text(
                    text = app.appName,
                    style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                    color = c.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = c.mutedText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (checked) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "已选中",
                    tint = if (c.isDark) c.accentCyan else c.primary,
                    modifier = Modifier.size(22.dp),
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .border(
                            width = 1.6.dp,
                            color = c.mutedText.copy(alpha = 0.55f),
                            shape = CircleShape,
                        ),
                )
            }
        }
    }
}
