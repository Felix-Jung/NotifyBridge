package com.notifybridge.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.notifybridge.app.BuildConfig
import com.notifybridge.app.NotifyBridgeApp
import com.notifybridge.app.core.model.AndroidRelayConfig
import com.notifybridge.app.core.model.AppSettings
import com.notifybridge.app.core.model.ChannelConfig
import com.notifybridge.app.core.model.ChannelType
import com.notifybridge.app.core.model.DeliveryLog
import com.notifybridge.app.core.model.ExportConfig
import com.notifybridge.app.core.model.FilterMode
import com.notifybridge.app.core.model.NotificationEvent
import com.notifybridge.app.core.model.ThemeMode
import com.notifybridge.app.core.util.DEFAULT_RELAY_SERVER_URL
import com.notifybridge.app.core.util.RelayCrypto
import com.notifybridge.app.core.util.ReleaseInfo
import com.notifybridge.app.core.util.UpdateChecker
import com.notifybridge.app.service.KeepAliveService
import com.notifybridge.app.service.NotifyListenerService
import com.notifybridge.app.service.ReceiveSnapshot
import com.notifybridge.app.util.InstalledAppInfo
import com.notifybridge.app.util.InstalledAppsHelper
import com.notifybridge.app.util.PermissionHelper
import com.notifybridge.app.util.PermissionStatus
import com.notifybridge.app.util.RomKeepAliveTip
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = NotifyBridgeApp.instance
    private val repository = app.repository
    private val dispatcher = app.dispatcher
    private val relayReceiver = app.relayReceiver

    val settings: StateFlow<AppSettings> = repository.settings
    val channels: StateFlow<List<ChannelConfig>> = repository.channels
    val logs: StateFlow<List<DeliveryLog>> = repository.logs
    val listenerConnected: StateFlow<Boolean> = NotifyListenerService.isConnected
    val receiveSnapshot: StateFlow<ReceiveSnapshot> = relayReceiver.snapshot

    private val _permissionStatus = MutableStateFlow(PermissionHelper.getStatus(application))
    val permissionStatus: StateFlow<PermissionStatus> = _permissionStatus.asStateFlow()

    private val _romTip = MutableStateFlow(PermissionHelper.detectRomTip())
    val romTip: StateFlow<RomKeepAliveTip> = _romTip.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _isLoadingApps = MutableStateFlow(false)
    val isLoadingApps: StateFlow<Boolean> = _isLoadingApps.asStateFlow()

    private val _testingChannelId = MutableStateFlow<String?>(null)
    val testingChannelId: StateFlow<String?> = _testingChannelId.asStateFlow()

    private val _isSendingTest = MutableStateFlow(false)
    val isSendingTest: StateFlow<Boolean> = _isSendingTest.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _availableUpdate = MutableStateFlow<ReleaseInfo?>(null)
    val availableUpdate: StateFlow<ReleaseInfo?> = _availableUpdate.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateDownloadProgress = MutableStateFlow<Float?>(null)
    val updateDownloadProgress: StateFlow<Float?> = _updateDownloadProgress.asStateFlow()

    fun consumeBannerMessage() {
        _bannerMessage.value = null
    }

    fun showMessage(message: String) {
        _bannerMessage.value = message
    }

    fun refreshPermissions() {
        _permissionStatus.value = PermissionHelper.getStatus(getApplication())
    }

    /** Restores the keep-alive service if the system killed it or blocked a background start. */
    fun ensureKeepAlive() {
        val current = settings.value
        if (current.keepAliveEnabled || current.receiveEnabled) {
            KeepAliveService.start(getApplication(), current.hideKeepAliveNotification)
        }
        relayReceiver.sync(current)
    }

    fun loadInstalledApps(force: Boolean = false) {
        if (_isLoadingApps.value) return
        if (!force && _installedApps.value.isNotEmpty()) return
        viewModelScope.launch {
            _isLoadingApps.value = true
            try {
                _installedApps.value = InstalledAppsHelper.loadInstalledApps(getApplication())
            } catch (e: Exception) {
                showMessage("读取已安装应用失败：${e.message ?: "未知错误"}")
            } finally {
                _isLoadingApps.value = false
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        repository.updateSettings { it.copy(themeMode = mode) }
    }

    fun toggleMasterForwarding(enabled: Boolean) {
        repository.updateSettings { it.copy(forwardingEnabled = enabled) }
        showMessage(if (enabled) "已开启通知流转总开关" else "已暂停通知流转")
    }

    fun toggleKeepAlive(enabled: Boolean) {
        repository.updateSettings { it.copy(keepAliveEnabled = enabled) }
        val current = settings.value
        val context = getApplication<Application>()
        if (enabled || current.receiveEnabled) {
            KeepAliveService.start(context, current.hideKeepAliveNotification)
            showMessage(
                if (enabled) "已启动前台保活服务"
                else "因跨网接收仍在运行，后台保活将继续维持连接",
            )
        } else {
            KeepAliveService.stop(context)
            showMessage("已停止前台保活服务")
        }
    }

    fun toggleHideKeepAliveNotification(hidden: Boolean) {
        repository.updateSettings { it.copy(hideKeepAliveNotification = hidden) }
        val current = settings.value
        val context = getApplication<Application>()
        if (current.keepAliveEnabled || current.receiveEnabled) {
            KeepAliveService.start(context, hidden)
        }
        showMessage(
            if (hidden) "已切换为最低优先级静默渠道，隐藏状态栏图标"
            else "已恢复显示前台保活常驻通知",
        )
    }

    fun toggleReceiveEnabled(enabled: Boolean) {
        repository.updateSettings { cur ->
            if (enabled) {
                val needGenerate = !RelayCrypto.isValidTopic(cur.receiveTopic) ||
                    RelayCrypto.validateKey(cur.receiveSecretKey) != null
                if (needGenerate) {
                    val generated = RelayCrypto.generatePairingConfig(cur.receiveServerUrl)
                    cur.copy(
                        receiveEnabled = true,
                        receiveServerUrl = generated.serverUrl,
                        receiveTopic = generated.topic,
                        receiveSecretKey = generated.secretKey,
                    )
                } else {
                    cur.copy(
                        receiveEnabled = true,
                        receiveServerUrl = RelayCrypto.normalizeServerUrl(cur.receiveServerUrl)
                            ?: DEFAULT_RELAY_SERVER_URL,
                    )
                }
            } else {
                cur.copy(receiveEnabled = false)
            }
        }
        val updated = settings.value
        val context = getApplication<Application>()
        if (updated.keepAliveEnabled || updated.receiveEnabled) {
            KeepAliveService.start(context, updated.hideKeepAliveNotification)
        } else {
            KeepAliveService.stop(context)
        }
        relayReceiver.sync(updated)
        showMessage(if (enabled) "已开启跨网接收，可复制配对码到发件手机绑定" else "已关闭本机跨网接收")
    }

    fun regenerateReceivePairing() {
        repository.updateSettings { cur ->
            val generated = RelayCrypto.generatePairingConfig(cur.receiveServerUrl)
            cur.copy(
                receiveServerUrl = generated.serverUrl,
                receiveTopic = generated.topic,
                receiveSecretKey = generated.secretKey,
            )
        }
        val updated = settings.value
        if (updated.receiveEnabled) {
            relayReceiver.reconnectNow(updated)
        }
        showMessage("已生成全新配对码，请在发件手机重新粘贴绑定")
    }

    fun updateReceiveServerUrl(rawUrl: String) {
        val normalized = RelayCrypto.normalizeServerUrl(rawUrl)
        if (normalized == null) {
            showMessage("中继地址无效，请填写以 http:// 或 https:// 开头的地址")
            return
        }
        repository.updateSettings { cur ->
            val needGenerate = !RelayCrypto.isValidTopic(cur.receiveTopic) ||
                RelayCrypto.validateKey(cur.receiveSecretKey) != null
            if (needGenerate) {
                val generated = RelayCrypto.generatePairingConfig(normalized)
                cur.copy(
                    receiveServerUrl = generated.serverUrl,
                    receiveTopic = generated.topic,
                    receiveSecretKey = generated.secretKey,
                )
            } else {
                cur.copy(receiveServerUrl = normalized)
            }
        }
        val updated = settings.value
        if (updated.receiveEnabled) {
            relayReceiver.reconnectNow(updated)
        }
        showMessage("已保存中继服务器地址：$normalized")
    }

    fun reconnectReceiver() {
        val updated = settings.value
        if (!updated.receiveEnabled) {
            showMessage("请先开启本机跨网接收")
            return
        }
        relayReceiver.reconnectNow(updated)
        showMessage("已发起重新连接")
    }

    /** 扫接收端二维码后一键创建/更新「安卓跨网互传」通道并自动发一条测试通知验证连通。 */
    fun pairAndroidRelayFromCode(rawCode: String) {
        val parsed = RelayCrypto.decodePairingCode(rawCode).getOrElse { err ->
            showMessage("配对失败：${err.message ?: "二维码格式无效"}")
            return
        }
        val existing = channels.value.firstOrNull {
            it.type == ChannelType.ANDROID_RELAY && it.relay?.topic == parsed.topic
        }
        val channelName = parsed.deviceName.ifBlank { existing?.name ?: "另一台安卓手机" }
        val config = ChannelConfig(
            id = existing?.id ?: UUID.randomUUID().toString(),
            name = channelName,
            type = ChannelType.ANDROID_RELAY,
            enabled = true,
            packageFilterMode = existing?.packageFilterMode ?: FilterMode.ALL,
            filteredPackages = existing?.filteredPackages ?: emptySet(),
            bark = null,
            relay = AndroidRelayConfig(
                serverUrl = parsed.serverUrl,
                topic = parsed.topic,
                secretKey = parsed.secretKey,
                showDeviceNameInTitle = existing?.relay?.showDeviceNameInTitle ?: true,
                showAppNameInTitle = existing?.relay?.showAppNameInTitle ?: true,
                otpAutoExtract = existing?.relay?.otpAutoExtract ?: true,
            ),
            webhook = null,
        )
        repository.saveChannel(config)
        showMessage("已配对「$channelName」，正在发送验证通知…")

        viewModelScope.launch {
            _testingChannelId.value = config.id
            try {
                val result = dispatcher.testChannel(config)
                if (result.success) {
                    showMessage("扫码配对成功！「$channelName」已连通（${result.latencyMs}ms）")
                } else {
                    val reason = result.errorMessage ?: result.statusCode?.let { "HTTP $it" } ?: "网络异常"
                    showMessage("已保存配对「$channelName」，但连通测试失败：$reason")
                }
            } catch (e: Exception) {
                showMessage("已保存配对「$channelName」，测试异常：${e.message ?: "未知错误"}")
            } finally {
                _testingChannelId.value = null
            }
        }
    }

    fun setSmsDirectForwardEnabled(enabled: Boolean) {
        repository.updateSettings { it.copy(smsDirectForwardEnabled = enabled) }
        showMessage(
            if (enabled) "已开启短信直读防打码（小米等机型请同步允许「通知类短信」）"
            else "已关闭短信直读防打码",
        )
    }

    fun setAutoCheckUpdate(enabled: Boolean) {
        repository.updateSettings { it.copy(autoCheckUpdate = enabled) }
        showMessage(if (enabled) "已开启启动时自动检测更新" else "已关闭自动检测更新")
    }

    fun checkForUpdates(manual: Boolean) {
        if (_isCheckingUpdate.value) return
        val currentSettings = settings.value
        val now = System.currentTimeMillis()
        if (!manual) {
            if (!currentSettings.autoCheckUpdate) return
            if (now - currentSettings.lastUpdateCheckMillis < UpdateChecker.AUTO_CHECK_INTERVAL_MS) return
        }
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            try {
                val result = UpdateChecker.checkLatestRelease(
                    httpClient = app.httpClient,
                    currentVersion = BuildConfig.VERSION_NAME,
                )
                repository.updateSettings { it.copy(lastUpdateCheckMillis = System.currentTimeMillis()) }
                result.onSuccess { release ->
                    if (release == null) {
                        if (manual) {
                            showMessage("当前已是最新版本（v${BuildConfig.VERSION_NAME}）")
                        }
                    } else if (!manual && release.tagName == settings.value.ignoredUpdateTag) {
                        // Silently skip version explicitly ignored by the user
                    } else {
                        _availableUpdate.value = release
                    }
                }.onFailure { err ->
                    if (manual) {
                        showMessage("检查更新失败：${err.message ?: "请检查网络连接"}")
                    }
                }
            } finally {
                _isCheckingUpdate.value = false
            }
        }
    }

    fun dismissUpdateDialog() {
        _availableUpdate.value = null
    }

    fun ignoreUpdateVersion(tagName: String) {
        repository.updateSettings { it.copy(ignoredUpdateTag = tagName) }
        _availableUpdate.value = null
        showMessage("已忽略版本 $tagName 的提醒")
    }

    fun downloadAndInstallUpdate(release: ReleaseInfo) {
        if (_updateDownloadProgress.value != null) return
        val url = release.apkDownloadUrl
        if (url.isNullOrBlank()) {
            showMessage("该版本未附带直链 APK，请点「浏览器打开」前往 Release 下载")
            return
        }
        viewModelScope.launch {
            _updateDownloadProgress.value = 0f
            try {
                val fileResult = UpdateChecker.downloadApk(
                    context = getApplication(),
                    httpClient = app.httpClient,
                    downloadUrl = url,
                    fileName = release.apkFileName ?: "NotifyBridge-${release.tagName}-release.apk",
                    onProgress = { progress -> _updateDownloadProgress.value = progress },
                )
                fileResult.onSuccess { apkFile ->
                    val launched = runCatching {
                        UpdateChecker.launchApkInstaller(getApplication(), apkFile)
                    }.getOrDefault(false)
                    if (launched) {
                        showMessage("下载完成，已打开系统安装界面")
                    } else {
                        showMessage("请先允许「安装未知应用」权限，授权后再次点击即可安装")
                    }
                }.onFailure { err ->
                    showMessage("下载失败：${err.message ?: "网络异常"}，可改点「浏览器打开」")
                }
            } finally {
                _updateDownloadProgress.value = null
            }
        }
    }

    fun updateFilterSettings(transform: (AppSettings) -> AppSettings) {
        repository.updateSettings(transform)
    }

    fun updateGlobalPackageFilter(mode: FilterMode, packages: Set<String>) {
        repository.updateSettings {
            it.copy(
                globalFilterMode = mode,
                globalFilteredPackages = packages,
            )
        }
        showMessage("已更新全局应用筛选规则")
    }

    fun saveChannel(config: ChannelConfig) {
        repository.saveChannel(config)
        showMessage("已保存通道「${config.name}」")
    }

    fun deleteChannel(channelId: String, channelName: String? = null) {
        repository.deleteChannel(channelId)
        val suffix = if (channelName.isNullOrBlank()) "" else "「$channelName」"
        showMessage("已删除通道$suffix")
    }

    fun toggleChannel(channelId: String, enabled: Boolean) {
        repository.toggleChannel(channelId, enabled)
    }

    fun testChannel(config: ChannelConfig) {
        if (_testingChannelId.value != null) return
        viewModelScope.launch {
            _testingChannelId.value = config.id
            try {
                val result = dispatcher.testChannel(config)
                if (result.success) {
                    val codePart = result.statusCode?.let { "HTTP $it" } ?: "OK"
                    showMessage("「${config.name}」测试成功（$codePart，${result.latencyMs}ms）")
                } else {
                    val reason = result.errorMessage ?: result.statusCode?.let { "HTTP $it" } ?: "未知错误"
                    showMessage("「${config.name}」测试失败：$reason")
                }
            } catch (e: Exception) {
                showMessage("「${config.name}」测试异常：${e.message ?: "未知错误"}")
            } finally {
                _testingChannelId.value = null
            }
        }
    }

    fun sendTestNotification() {
        if (_isSendingTest.value) return
        val enabledChannels = channels.value.count { it.enabled }
        if (enabledChannels == 0) {
            showMessage("请先新增并启用至少一个推送通道")
            return
        }
        viewModelScope.launch {
            _isSendingTest.value = true
            try {
                val event = NotificationEvent(
                    id = "test-${UUID.randomUUID()}",
                    packageName = getApplication<Application>().packageName,
                    appName = "通知流转测试",
                    title = "测试通知 · NotifyBridge",
                    body = "这是一条测试消息，如果你在 iPhone 上看到了它，说明流转链路已畅通。",
                    timestamp = System.currentTimeMillis(),
                    isOngoing = false,
                )
                val deliveryLogs = dispatcher.sendImmediate(event)
                if (deliveryLogs.isEmpty()) {
                    showMessage("没有匹配的启用通道可发送测试通知")
                } else {
                    val ok = deliveryLogs.count { it.success }
                    val fail = deliveryLogs.size - ok
                    showMessage("测试通知已发送：成功 $ok，失败 $fail")
                }
            } catch (e: Exception) {
                showMessage("发送测试通知失败：${e.message ?: "未知错误"}")
            } finally {
                _isSendingTest.value = false
            }
        }
    }

    fun rebindListenerService() {
        val context = getApplication<Application>()
        if (!PermissionHelper.isNotificationListenerEnabled(context)) {
            showMessage("尚未授予通知使用权，请先前往系统设置开启")
            PermissionHelper.openNotificationListenerSettings(context)
            return
        }
        NotifyListenerService.requestRebindSafe(context)
        refreshPermissions()
        showMessage("已请求重连通知监听服务")
    }

    fun clearLogs() {
        repository.clearLogs()
        showMessage("已清空投递记录")
    }

    fun exportConfigJson(): String = repository.exportConfigJson()

    fun importConfigJson(jsonText: String): Result<ExportConfig> {
        val result = repository.importConfigJson(jsonText)
        result.onSuccess { exported ->
            val context = getApplication<Application>()
            if (exported.settings.keepAliveEnabled || exported.settings.receiveEnabled) {
                KeepAliveService.start(context, exported.settings.hideKeepAliveNotification)
            } else {
                KeepAliveService.stop(context)
            }
            relayReceiver.sync(exported.settings)
            showMessage("导入成功：已恢复 ${exported.channels.size} 个通道和全局设置")
        }
        return result
    }
}
