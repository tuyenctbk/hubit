package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.bridge.LocalWebDashboardServer
import com.example.bridge.NetworkUtils
import com.example.data.AppSettingsManager
import com.example.data.BackupManager
import com.example.data.BackupPayload
import com.example.data.BookmarkBackupItem
import com.example.data.IptvBackupItem
import com.example.data.db.AppDatabase
import com.example.data.db.BrowserHistoryEntity
import com.example.data.db.ClipboardEntity
import com.example.data.db.HubItemEntity
import com.example.data.model.AppSettings
import com.example.data.model.InstalledAppInfo
import com.example.data.model.SystemMemoryInfo
import com.example.fetcher.DownloadService
import com.example.hub.M3uParser
import com.example.hub.SideloadAppManager
import com.example.network.NetworkFileItem
import com.example.network.NetworkShareConfig
import com.example.network.NetworkShareManager
import com.example.network.NetworkTransferState
import com.example.optimizer.DiskAnalysisResult
import com.example.optimizer.DiskUsageAnalyzer
import com.example.optimizer.OptimizationProgress
import com.example.optimizer.SystemOptimizer
import com.example.ui.screens.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.security.SecureRandom

class HubitViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val dao = db.hubDao()

    // Eagerly kept active so The Bridge web API always returns fresh Hub & clipboard lists.
    val allHubItems: StateFlow<List<HubItemEntity>> = dao.getAllItems()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeDownloads: StateFlow<List<HubItemEntity>> = dao.getActiveDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latestItem: StateFlow<HubItemEntity?> = dao.getLatestItem()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val clipboardHistory: StateFlow<List<ClipboardEntity>> = dao.getAllClipboardItems()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val browserBookmarks: StateFlow<List<BrowserHistoryEntity>> = dao.getBookmarks()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val browserHistory: StateFlow<List<BrowserHistoryEntity>> = dao.getRecentHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _fetcherSubTab = MutableStateFlow(0)
    val fetcherSubTab: StateFlow<Int> = _fetcherSubTab.asStateFlow()

    private val _hubSubTab = MutableStateFlow(0)
    val hubSubTab: StateFlow<Int> = _hubSubTab.asStateFlow()

    private val _pendingBrowserUrl = MutableStateFlow<String?>(null)
    val pendingBrowserUrl: StateFlow<String?> = _pendingBrowserUrl.asStateFlow()

    private val _localIpAddress = MutableStateFlow(NetworkUtils.getLocalIpAddress(application))
    val localIpAddress: StateFlow<String> = _localIpAddress.asStateFlow()

    private val _isLanConnected = MutableStateFlow(NetworkUtils.isWifiConnected(application))
    val isLanConnected: StateFlow<Boolean> = _isLanConnected.asStateFlow()

    private val _isServerRunning = MutableStateFlow(false)
    val isServerRunning: StateFlow<Boolean> = _isServerRunning.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _systemMemoryInfo = MutableStateFlow<SystemMemoryInfo?>(null)
    val systemMemoryInfo: StateFlow<SystemMemoryInfo?> = _systemMemoryInfo.asStateFlow()

    private val _activeVideoToPlay = MutableStateFlow<Pair<String, String>?>(null)
    val activeVideoToPlay: StateFlow<Pair<String, String>?> = _activeVideoToPlay.asStateFlow()

    private val _remoteCommand = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val remoteCommand = _remoteCommand.asSharedFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val settingsManager = AppSettingsManager(application)
    val appSettings: StateFlow<AppSettings> = settingsManager.settings

    private val appManager = SideloadAppManager(application)
    private val optimizer = SystemOptimizer(application)
    val optimizationProgress: StateFlow<OptimizationProgress> = optimizer.optimizationProgress

    private val _diskAnalysis = MutableStateFlow(DiskAnalysisResult())
    val diskAnalysis: StateFlow<DiskAnalysisResult> = _diskAnalysis.asStateFlow()

    private val _networkShares = MutableStateFlow<List<NetworkShareConfig>>(settingsManager.loadNetworkShares())
    val networkShares: StateFlow<List<NetworkShareConfig>> = _networkShares.asStateFlow()

    private val _activeShareFiles = MutableStateFlow<List<NetworkFileItem>>(emptyList())
    val activeShareFiles: StateFlow<List<NetworkFileItem>> = _activeShareFiles.asStateFlow()

    private val _isNetworkLoading = MutableStateFlow(false)
    val isNetworkLoading: StateFlow<Boolean> = _isNetworkLoading.asStateFlow()

    private val _networkTransferState = MutableStateFlow<NetworkTransferState?>(null)
    val networkTransferState: StateFlow<NetworkTransferState?> = _networkTransferState.asStateFlow()

    private val _currentConnectedShare = MutableStateFlow<NetworkShareConfig?>(null)
    val currentConnectedShare: StateFlow<NetworkShareConfig?> = _currentConnectedShare.asStateFlow()

    private val _currentSharePath = MutableStateFlow("/")
    val currentSharePath: StateFlow<String> = _currentSharePath.asStateFlow()

    private val _showInstallPermissionDialog = MutableStateFlow(false)
    val showInstallPermissionDialog: StateFlow<Boolean> = _showInstallPermissionDialog.asStateFlow()

    private val _favoriteChannelUrls = MutableStateFlow(settingsManager.loadFavoriteChannels())
    val favoriteChannelUrls: StateFlow<Set<String>> = _favoriteChannelUrls.asStateFlow()

    private val _audioQueue = MutableStateFlow<List<HubItemEntity>>(emptyList())
    val audioQueue: StateFlow<List<HubItemEntity>> = _audioQueue.asStateFlow()

    private val _audioQueueIndex = MutableStateFlow(-1)
    val audioQueueIndex: StateFlow<Int> = _audioQueueIndex.asStateFlow()

    private val secureRandom = SecureRandom()
    private var pendingInstallApkFile: File? = null
    private var pendingInstallPackageName: String? = null
    private var pendingInstallTimestamp: Long = 0L
    private var lastAutoRamOptAt: Long = 0L
    private var schedulerJob: Job? = null
    private var webServer: LocalWebDashboardServer? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    init {
        registerNetworkMonitor(application)
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { refreshNetworkInfo() }
            runCatching { refreshSystemMemory() }
            runCatching { loadInstalledApps() }
            if (appSettings.value.bridgePinEnabled && appSettings.value.bridgePin.length != 4) {
                val pin = generateFourDigitPin()
                settingsManager.updateSettings(appSettings.value.copy(bridgePin = pin))
            }
            if (appSettings.value.autoStartWebServer) {
                runCatching { startServer() }
            }
            if (appSettings.value.autoOptimizeEnabled && appSettings.value.autoOptimizeSchedule == "STARTUP") {
                runCatching {
                    optimizer.runBackgroundOptimization()
                    markOptimizedNow()
                }
            }
        }
        startOptimizationScheduler()
    }

    private fun registerNetworkMonitor(app: Application) {
        runCatching {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = refreshNetworkInfo()
                override fun onLost(network: Network) = refreshNetworkInfo()
                override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) = refreshNetworkInfo()
            }
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .addTransportType(NetworkCapabilities.TRANSPORT_ETHERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            networkCallback = callback
        }
    }

    private fun localizedContext(): Context {
        return AppSettingsManager.wrapContextWithLocale(getApplication())
    }

    private fun str(resId: Int, vararg args: Any): String {
        val ctx = localizedContext()
        return if (args.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *args)
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
    }

    fun setFetcherSubTab(index: Int) {
        _fetcherSubTab.value = index
    }

    fun setHubSubTab(index: Int) {
        _hubSubTab.value = index
    }

    fun openHubSubTab(subTab: Int) {
        _hubSubTab.value = subTab
        _selectedTab.value = 3
    }

    fun openUrlInFetcherBrowser(url: String) {
        if (url.isBlank()) return
        val normalized = if (url.startsWith("http://") || url.startsWith("https://")) url else "https://$url"
        _pendingBrowserUrl.value = normalized
        _fetcherSubTab.value = 1
        _selectedTab.value = 2
    }

    fun consumePendingBrowserUrl(): String? {
        val url = _pendingBrowserUrl.value
        _pendingBrowserUrl.value = null
        return url
    }

    fun refreshNetworkInfo() {
        val app = getApplication<Application>()
        _localIpAddress.value = NetworkUtils.getLocalIpAddress(app)
        _isLanConnected.value = NetworkUtils.isWifiConnected(app)
    }

    fun refreshSystemMemory() {
        viewModelScope.launch(Dispatchers.IO) {
            val info = optimizer.getMemoryInfo()
            _systemMemoryInfo.value = info
        }
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val apps = appManager.getInstalledApps(includeSystem = false)
            _installedApps.value = apps
        }
    }

    fun startServer() {
        val desiredPort = appSettings.value.webServerPort.takeIf { it in 1024..65535 } ?: 8080
        if (webServer?.isRunning == true && webServer?.port == desiredPort) return
        if (webServer != null) {
            webServer?.stop()
            webServer = null
        }

        val server = LocalWebDashboardServer(
            context = getApplication(),
            port = desiredPort,
            downloadDirProvider = { settingsManager.getDownloadDirectory() },
            autoCategorizeProvider = { appSettings.value.autoCategorizeDownloads },
            hubItemsProvider = { allHubItems.value },
            clipboardProvider = { clipboardHistory.value },
            pinProvider = {
                val current = appSettings.value
                if (current.bridgePinEnabled && current.bridgePin.length == 4) current.bridgePin else null
            },
            onFileReceived = { fileName, filePath, fileSize ->
                viewModelScope.launch(Dispatchers.IO) {
                    val fileType = classifyFileType(fileName)
                    dao.insertItem(
                        HubItemEntity(
                            title = fileName,
                            type = fileType,
                            pathOrUrl = filePath,
                            fileSize = fileSize,
                            receivedSource = "WEB_DASHBOARD",
                            status = "COMPLETED"
                        )
                    )
                    showToast(str(R.string.bridge_file_received_toast, fileName))
                }
            },
            onUrlReceived = { url ->
                viewModelScope.launch {
                    downloadUrl(url = url)
                }
            },
            onClipboardReceived = { text ->
                viewModelScope.launch(Dispatchers.IO) {
                    dao.insertClipboard(ClipboardEntity(content = text, senderName = str(R.string.bridge_sender_phone_web)))
                    showToast(str(R.string.bridge_clipboard_received_toast, text.take(40)))
                }
            },
            onRemoteKey = { key ->
                handleRemoteKey(key)
            },
            onDeleteFile = { id ->
                val exists = allHubItems.value.any { it.id == id }
                if (exists) {
                    deleteHubItem(id, deleteLocalFile = true)
                }
                exists
            },
            onDeleteClipboard = { id ->
                deleteClipboardItem(id)
            },
            onClearClipboard = {
                clearAllClipboard()
            }
        )
        webServer = server
        server.start()
        _isServerRunning.value = true
    }

    private fun classifyFileType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "apk" -> "APK"
            "mp4", "mkv", "avi", "mov", "webm", "ts" -> "VIDEO"
            "mp3", "m4a", "flac", "wav", "aac", "ogg" -> "AUDIO"
            "jpg", "jpeg", "png", "webp", "gif" -> "IMAGE"
            else -> "FILE"
        }
    }

    private fun handleRemoteKey(key: String) {
        val audioManager = getApplication<Application>().getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        when (key) {
            "VOL_UP" -> {
                audioManager?.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_RAISE,
                    AudioManager.FLAG_SHOW_UI
                )
                showToast(str(R.string.bridge_remote_volume_up))
            }
            "VOL_DOWN" -> {
                audioManager?.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
                )
                showToast(str(R.string.bridge_remote_volume_down))
            }
            "MUTE" -> {
                if (audioManager != null) {
                    val wasMuted = audioManager.isStreamMute(AudioManager.STREAM_MUSIC)
                    audioManager.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        AudioManager.ADJUST_TOGGLE_MUTE,
                        AudioManager.FLAG_SHOW_UI
                    )
                    showToast(
                        if (wasMuted) str(R.string.bridge_remote_unmuted)
                        else str(R.string.bridge_remote_muted)
                    )
                }
            }
            else -> {
                viewModelScope.launch {
                    _remoteCommand.emit(key)
                }
                showToast(str(R.string.bridge_remote_key_toast, key))
            }
        }
    }

    fun stopServer() {
        webServer?.stop()
        webServer = null
        _isServerRunning.value = false
    }

    private fun generateFourDigitPin(): String {
        return String.format("%04d", secureRandom.nextInt(10000))
    }

    fun getBridgeDashboardUrl(ip: String = _localIpAddress.value, settings: AppSettings = appSettings.value): String {
        if (ip.isBlank()) return ""
        val port = settings.webServerPort.takeIf { it in 1024..65535 } ?: 8080
        val base = "http://$ip:$port"
        return if (settings.bridgePinEnabled && settings.bridgePin.length == 4) {
            "$base/?pin=${settings.bridgePin}"
        } else {
            base
        }
    }

    fun toggleBridgePin(enabled: Boolean) {
        val current = appSettings.value
        val pin = if (enabled) {
            current.bridgePin.takeIf { it.length == 4 } ?: generateFourDigitPin()
        } else {
            current.bridgePin
        }
        settingsManager.updateSettings(current.copy(bridgePinEnabled = enabled, bridgePin = pin))
        if (enabled) {
            showToast(str(R.string.bridge_pin_enabled_toast, pin))
        } else {
            showToast(str(R.string.bridge_pin_disabled_toast))
        }
    }

    fun regenerateBridgePin() {
        val current = appSettings.value
        val newPin = generateFourDigitPin()
        settingsManager.updateSettings(current.copy(bridgePinEnabled = true, bridgePin = newPin))
        showToast(str(R.string.bridge_pin_regenerated_toast, newPin))
    }

    private fun markOptimizedNow() {
        val current = appSettings.value
        settingsManager.updateSettings(current.copy(lastOptimizedAt = System.currentTimeMillis()))
    }

    private fun startOptimizationScheduler() {
        schedulerJob?.cancel()
        schedulerJob = viewModelScope.launch(Dispatchers.IO) {
            while (isActive) {
                delay(60_000L)
                val settings = appSettings.value
                if (!settings.autoOptimizeEnabled) continue
                if (optimizer.optimizationProgress.value.isRunning) continue

                val now = System.currentTimeMillis()
                val elapsed = now - settings.lastOptimizedAt
                val shouldRun = when (settings.autoOptimizeSchedule) {
                    "HOURS_6" -> settings.lastOptimizedAt == 0L || elapsed >= 6L * 3600_000L
                    "HOURS_12" -> settings.lastOptimizedAt == 0L || elapsed >= 12L * 3600_000L
                    "DAILY" -> settings.lastOptimizedAt == 0L || elapsed >= 24L * 3600_000L
                    "RAM_85" -> {
                        val info = runCatching { optimizer.getMemoryInfo() }.getOrNull()
                        val cooldownOk = now - lastAutoRamOptAt >= 15L * 60_000L
                        if (info != null && info.ramUsagePercent >= 85 && cooldownOk) {
                            lastAutoRamOptAt = now
                            showToast(str(R.string.opt_toast_scheduled_ram))
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
                if (shouldRun) {
                    runCatching {
                        optimizer.runBackgroundOptimization()
                        markOptimizedNow()
                        refreshSystemMemory()
                    }
                }
            }
        }
    }

    fun updateSettings(newSettings: AppSettings) {
        val portChanged = newSettings.webServerPort != appSettings.value.webServerPort
        settingsManager.updateSettings(newSettings)
        showToast(str(R.string.settings_saved_toast))
        if (portChanged && _isServerRunning.value) {
            startServer()
        }
    }

    fun setWebServerPort(port: Int) {
        if (port !in 1024..65535) return
        updateSettings(appSettings.value.copy(webServerPort = port))
    }

    fun setAppLanguage(langCode: String) {
        val normalized = AppSettingsManager.normalizeLanguageCode(langCode) ?: "SYSTEM"
        if (appSettings.value.appLanguage == normalized) return
        settingsManager.updateSettings(appSettings.value.copy(appLanguage = normalized))
    }

    fun performExitCleanupIfEnabled(onDone: () -> Unit) {
        if (!appSettings.value.autoCleanCacheOnExit) {
            onDone()
            return
        }
        viewModelScope.launch {
            val freedMb = withContext(Dispatchers.IO) {
                runCatching { optimizer.cleanDeepCache() }.getOrDefault(0L)
            }
            if (freedMb > 0L) {
                showToast(str(R.string.opt_toast_exit_cleaned, freedMb))
            }
            onDone()
        }
    }

    fun startBackgroundOptimization() {
        viewModelScope.launch(Dispatchers.IO) {
            showToast(str(R.string.opt_toast_started))
            val activePaths = allHubItems.value
                .filter { it.status == "DOWNLOADING" || it.status == "PAUSED" }
                .map { it.pathOrUrl }
                .toSet()
            optimizer.runBackgroundOptimization(activePaths)
            markOptimizedNow()
            refreshSystemMemory()
            showToast(str(R.string.opt_toast_done))
        }
    }

    fun dismissOptimizationProgress() {
        optimizer.dismissProgress()
    }

    fun downloadUrl(url: String, customTitle: String? = null) {
        if (url.isBlank()) return
        val baseDir = settingsManager.getDownloadDirectory()
        val targetDir = if (appSettings.value.autoCategorizeDownloads) {
            val ext = url.substringAfterLast(".").substringBefore("?").lowercase()
            when {
                ext == "apk" -> File(baseDir, "APK")
                listOf("mp4", "mkv", "avi", "mov", "webm", "ts").contains(ext) -> File(baseDir, "Video")
                listOf("mp3", "m4a", "flac", "wav", "aac", "ogg").contains(ext) -> File(baseDir, "Music")
                listOf("jpg", "jpeg", "png", "webp", "gif").contains(ext) -> File(baseDir, "Images")
                else -> baseDir
            }.also { if (!it.exists()) it.mkdirs() }
        } else {
            baseDir
        }

        DownloadService.startDownload(
            context = getApplication(),
            url = url,
            title = customTitle,
            targetDir = targetDir.absolutePath,
            maxThreads = appSettings.value.maxDownloadThreads
        )
        showToast(str(R.string.fetcher_added_toast, appSettings.value.maxDownloadThreads))
    }

    fun pauseDownload(itemId: Int) {
        DownloadService.pauseDownload(getApplication(), itemId)
        showToast(str(R.string.fetcher_paused_toast))
    }

    fun resumeDownload(itemId: Int) {
        DownloadService.resumeDownload(getApplication(), itemId)
        showToast(str(R.string.fetcher_resumed_toast))
    }

    fun retryDownload(itemId: Int) {
        DownloadService.retryDownload(getApplication(), itemId)
        showToast(str(R.string.fetcher_retrying_toast))
    }

    fun cancelDownload(itemId: Int) {
        DownloadService.cancelDownload(getApplication(), itemId)
        showToast(str(R.string.fetcher_cancelled_toast))
    }

    fun setAdBlockerEnabled(enabled: Boolean) {
        if (appSettings.value.adBlockerEnabled == enabled) return
        settingsManager.updateSettings(appSettings.value.copy(adBlockerEnabled = enabled))
    }

    fun clearFinishedDownloads() {
        viewModelScope.launch(Dispatchers.IO) {
            val failedPaths = dao.getFailedDownloadPaths()
            failedPaths.forEach { path ->
                if (path.isNotBlank() && !path.startsWith("http://", ignoreCase = true) && !path.startsWith("https://", ignoreCase = true)) {
                    val file = File(path)
                    file.parentFile?.listFiles { child ->
                        child.isFile && child.name.startsWith("${file.name}.part")
                    }?.forEach { part -> runCatching { part.delete() } }
                }
            }
            dao.deleteFailedDownloads()
            dao.archiveCompletedDownloads()
            showToast(str(R.string.fetcher_cleared_finished_toast))
        }
    }

    fun playAudioQueue(items: List<HubItemEntity>, startIndex: Int) {
        val valid = items.filter { it.type == "AUDIO" }
        if (valid.isEmpty() || startIndex !in valid.indices) return
        _audioQueue.value = valid
        _audioQueueIndex.value = startIndex
    }

    fun nextAudioTrack() {
        val queue = _audioQueue.value
        val current = _audioQueueIndex.value
        if (queue.isEmpty() || current < 0) return
        if (current + 1 < queue.size) {
            _audioQueueIndex.value = current + 1
        }
    }

    fun previousAudioTrack() {
        val queue = _audioQueue.value
        val current = _audioQueueIndex.value
        if (queue.isEmpty() || current <= 0) return
        _audioQueueIndex.value = current - 1
    }

    fun stopAudioQueue() {
        _audioQueue.value = emptyList()
        _audioQueueIndex.value = -1
    }

    fun playVideo(title: String, pathOrUrl: String) {
        _activeVideoToPlay.value = Pair(title, pathOrUrl)
    }

    fun dismissVideoPlayer() {
        _activeVideoToPlay.value = null
    }

    fun launchInstalledApp(packageName: String) {
        val success = appManager.launchApp(packageName)
        if (!success) {
            showToast(str(R.string.hub_app_launch_error))
        }
    }

    fun installApkFile(filePath: String) {
        val file = File(filePath)
        when (val result = appManager.installApk(file)) {
            is SideloadAppManager.InstallResult.Started -> {
                pendingInstallApkFile = file
                pendingInstallPackageName = result.packageName
                pendingInstallTimestamp = System.currentTimeMillis()
            }
            SideloadAppManager.InstallResult.PermissionRequired -> {
                _showInstallPermissionDialog.value = true
            }
            SideloadAppManager.InstallResult.FileMissing -> {
                showToast(str(R.string.hub_apk_missing_error))
            }
            SideloadAppManager.InstallResult.Failed -> {
                showToast(str(R.string.hub_install_failed_error))
            }
        }
    }

    fun dismissInstallPermissionDialog() {
        _showInstallPermissionDialog.value = false
    }

    fun openInstallPermissionSettings() {
        _showInstallPermissionDialog.value = false
        appManager.openInstallPermissionSettings()
    }

    fun onAppResumed() {
        val pendingFile = pendingInstallApkFile ?: return
        val pkgName = pendingInstallPackageName
        val startedAt = pendingInstallTimestamp
        // Only evaluate after returning from the system installer (at least 1 second elapsed)
        if (System.currentTimeMillis() - startedAt < 1000L) return

        pendingInstallApkFile = null
        pendingInstallPackageName = null
        pendingInstallTimestamp = 0L

        if (!appSettings.value.autoCleanApkAfterInstall) return
        viewModelScope.launch(Dispatchers.IO) {
            val installed = pkgName != null && appManager.isPackageInstalled(pkgName)
            if (installed && pendingFile.exists()) {
                val fileName = pendingFile.name
                val filePath = pendingFile.absolutePath
                val deleted = runCatching { pendingFile.delete() }.getOrDefault(false)
                if (deleted) {
                    runCatching { dao.deleteItemsByPath(filePath) }
                    loadInstalledApps()
                    refreshSystemMemory()
                    showToast(str(R.string.hub_auto_apk_cleaned_toast, fileName))
                }
            }
        }
    }

    fun boostRam() {
        viewModelScope.launch(Dispatchers.IO) {
            val freedMb = optimizer.releaseRam()
            refreshSystemMemory()
            showToast(str(R.string.opt_toast_ram_freed, freedMb))
        }
    }

    fun cleanCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freedMb = optimizer.cleanDeepCache()
            refreshSystemMemory()
            showToast(str(R.string.opt_toast_cache_freed, freedMb))
        }
    }

    fun addClipboardText(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertClipboard(ClipboardEntity(content = text, senderName = str(R.string.bridge_sender_this_device)))
            showToast(str(R.string.hub_clipboard_saved))
        }
    }

    fun deleteClipboardItem(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteClipboardById(id)
            showToast(str(R.string.bridge_clipboard_deleted_toast))
        }
    }

    fun clearAllClipboard() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearClipboard()
            showToast(str(R.string.bridge_clipboard_cleared_toast))
        }
    }

    fun recordBrowserVisit(title: String, url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank() || (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://"))) return
        val latest = browserHistory.value.firstOrNull()
        if (latest != null && latest.url == cleanUrl) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertHistory(
                BrowserHistoryEntity(
                    title = title.trim().ifBlank { cleanUrl },
                    url = cleanUrl,
                    isBookmark = false
                )
            )
        }
    }

    fun toggleBrowserBookmark(title: String, url: String) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank() || (!cleanUrl.startsWith("http://") && !cleanUrl.startsWith("https://"))) return
        viewModelScope.launch(Dispatchers.IO) {
            val exists = browserBookmarks.value.any { it.url == cleanUrl }
            if (exists) {
                dao.deleteBookmarkByUrl(cleanUrl)
                showToast(str(R.string.fetcher_bookmark_removed_toast))
            } else {
                dao.insertHistory(
                    BrowserHistoryEntity(
                        title = title.trim().ifBlank { cleanUrl.removePrefix("https://").removePrefix("http://").substringBefore("/") },
                        url = cleanUrl,
                        isBookmark = true
                    )
                )
                showToast(str(R.string.fetcher_bookmark_added_toast))
            }
        }
    }

    fun deleteBrowserHistoryItem(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteHistoryById(id)
        }
    }

    fun clearBrowserHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.clearNonBookmarkHistory()
            showToast(str(R.string.fetcher_history_cleared_toast))
        }
    }

    fun addLocalFileToHub(file: File) {
        if (!file.exists() || !file.isFile) return
        viewModelScope.launch(Dispatchers.IO) {
            val exists = allHubItems.value.any { it.pathOrUrl == file.absolutePath }
            if (exists) {
                showToast(str(R.string.file_already_in_hub_toast))
                return@launch
            }
            val type = classifyFileType(file.name)
            dao.insertItem(
                HubItemEntity(
                    title = file.name,
                    type = type,
                    pathOrUrl = file.absolutePath,
                    fileSize = file.length(),
                    receivedSource = "LOCAL_FILE",
                    status = "COMPLETED"
                )
            )
            showToast(str(R.string.file_added_to_hub_toast, file.name))
        }
    }

    fun renameLocalFile(file: File, newName: String, onRenamed: (File) -> Unit = {}) {
        val cleanName = newName.trim()
        if (cleanName.isEmpty() || cleanName.contains('/') || cleanName.contains('\\')) {
            showToast(str(R.string.file_rename_error_toast))
            return
        }
        val parent = file.parentFile ?: run {
            showToast(str(R.string.file_rename_error_toast))
            return
        }
        val target = File(parent, cleanName)
        if (target.exists()) {
            showToast(str(R.string.file_rename_error_toast))
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val oldPath = file.absolutePath
            val ok = runCatching { file.renameTo(target) }.getOrDefault(false)
            if (ok) {
                runCatching { dao.updateItemPathAndTitle(oldPath, target.absolutePath, target.name) }
                showToast(str(R.string.file_renamed_toast, target.name))
                withContext(Dispatchers.Main) { onRenamed(target) }
            } else {
                showToast(str(R.string.file_rename_error_toast))
            }
        }
    }

    fun deleteLocalFileFromBrowser(file: File, onDeleted: () -> Unit = {}) {
        viewModelScope.launch(Dispatchers.IO) {
            val path = file.absolutePath
            val name = file.name
            val deleted = runCatching {
                if (file.isDirectory) file.deleteRecursively() else file.delete()
            }.getOrDefault(false)
            if (deleted) {
                runCatching { dao.deleteItemsByPath(path) }
                settingsManager.clearPlaybackPosition(path)
                refreshSystemMemory()
                showToast(str(R.string.file_deleted_toast, name))
                withContext(Dispatchers.Main) { onDeleted() }
            } else {
                showToast(str(R.string.file_delete_error_toast))
            }
        }
    }

    fun createLocalFolder(parentDir: File, folderName: String, onCreated: (File) -> Unit = {}) {
        val cleanName = folderName.trim()
        if (cleanName.isEmpty() || cleanName == "." || cleanName == ".." ||
            cleanName.contains('/') || cleanName.contains('\\')
        ) {
            showToast(str(R.string.file_folder_error_toast))
            return
        }
        val target = File(parentDir, cleanName)
        if (target.exists()) {
            showToast(str(R.string.file_folder_error_toast))
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = runCatching { target.mkdir() }.getOrDefault(false)
            if (ok) {
                showToast(str(R.string.file_folder_created_toast, cleanName))
                withContext(Dispatchers.Main) { onCreated(target) }
            } else {
                showToast(str(R.string.file_folder_error_toast))
            }
        }
    }

    fun handleSharedIntent(intent: Intent?): Boolean {
        if (intent == null || intent.action != Intent.ACTION_SEND) return false
        val mimeType = intent.type ?: return false

        val sharedStream: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }

        if (sharedStream != null && mimeType != "text/plain") {
            importSharedUri(sharedStream)
            return true
        }

        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
        if (!sharedText.isNullOrBlank()) {
            val urlRegex = """https?://\S+""".toRegex()
            val matchedUrl = urlRegex.find(sharedText)?.value
            if (matchedUrl != null) {
                viewModelScope.launch(Dispatchers.IO) {
                    dao.insertClipboard(ClipboardEntity(content = matchedUrl, senderName = str(R.string.bridge_sender_shared)))
                }
                val ext = matchedUrl.substringAfterLast('.').substringBefore('?').lowercase()
                val directDownloadExts = setOf("apk", "mp4", "mkv", "avi", "mov", "webm", "ts", "mp3", "m4a", "flac", "wav", "zip", "rar")
                if (ext in directDownloadExts) {
                    downloadUrl(matchedUrl)
                    _fetcherSubTab.value = 0
                    _selectedTab.value = 2
                } else {
                    openUrlInFetcherBrowser(matchedUrl)
                }
                showToast(str(R.string.share_received_url_toast))
            } else {
                viewModelScope.launch(Dispatchers.IO) {
                    dao.insertClipboard(ClipboardEntity(content = sharedText, senderName = str(R.string.bridge_sender_shared)))
                }
                _selectedTab.value = 1
                showToast(str(R.string.share_received_text_toast))
            }
            return true
        }
        return false
    }

    private fun importSharedUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val resolver = app.contentResolver
            val resolvedName = runCatching {
                resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "shared_${System.currentTimeMillis()}"

            val safeName = resolvedName.replace(Regex("""[\\/:*?"<>|]"""), "_")
            val baseDir = settingsManager.getDownloadDirectory()
            val fileType = classifyFileType(safeName)
            val targetDir = if (appSettings.value.autoCategorizeDownloads) {
                when (fileType) {
                    "APK" -> File(baseDir, "APK")
                    "VIDEO" -> File(baseDir, "Video")
                    "AUDIO" -> File(baseDir, "Music")
                    "IMAGE" -> File(baseDir, "Images")
                    else -> baseDir
                }.also { if (!it.exists()) it.mkdirs() }
            } else baseDir

            val outFile = File(targetDir, safeName)
            val copied = runCatching {
                resolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                } ?: return@runCatching false
                true
            }.getOrDefault(false)

            if (copied && outFile.exists()) {
                dao.insertItem(
                    HubItemEntity(
                        title = safeName,
                        type = fileType,
                        pathOrUrl = outFile.absolutePath,
                        fileSize = outFile.length(),
                        receivedSource = "SHARE_INTENT",
                        status = "COMPLETED"
                    )
                )
                refreshSystemMemory()
                _selectedTab.value = 3
                showToast(str(R.string.share_received_file_toast, safeName))
            } else {
                showToast(str(R.string.share_received_file_error_toast))
            }
        }
    }

    fun deleteHubItem(id: Int, deleteLocalFile: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val item = dao.getItemById(id)
            var deletedLocalFile = false
            if (item != null) {
                val pathOrUrl = item.pathOrUrl
                val isRemote = pathOrUrl.startsWith("http://", ignoreCase = true) ||
                    pathOrUrl.startsWith("https://", ignoreCase = true)
                if (deleteLocalFile && pathOrUrl.isNotBlank() && !isRemote) {
                    val file = File(pathOrUrl)
                    if (file.exists() && file.isFile) {
                        deletedLocalFile = runCatching { file.delete() }.getOrDefault(false)
                    }
                    // Clean up any partial chunk fragments belonging to this file
                    val parent = file.parentFile
                    if (parent != null && parent.exists()) {
                        val partPrefix = "${file.name}.part"
                        parent.listFiles { child -> child.isFile && child.name.startsWith(partPrefix) }
                            ?.forEach { partFile -> runCatching { partFile.delete() } }
                    }
                }
                if (pathOrUrl.isNotBlank()) {
                    settingsManager.clearPlaybackPosition(pathOrUrl)
                }
                if (item.type == "IPTV" && pathOrUrl in _favoriteChannelUrls.value) {
                    val updated = _favoriteChannelUrls.value - pathOrUrl
                    _favoriteChannelUrls.value = updated
                    settingsManager.saveFavoriteChannels(updated)
                }
            }
            dao.deleteItemById(id)
            val currentQueue = _audioQueue.value
            val removedIdx = currentQueue.indexOfFirst { it.id == id }
            if (removedIdx >= 0) {
                val updatedQueue = currentQueue.filterNot { it.id == id }
                _audioQueue.value = updatedQueue
                if (updatedQueue.isEmpty()) {
                    _audioQueueIndex.value = -1
                } else {
                    val curIdx = _audioQueueIndex.value
                    _audioQueueIndex.value = when {
                        curIdx > removedIdx -> curIdx - 1
                        curIdx >= updatedQueue.size -> updatedQueue.lastIndex
                        else -> curIdx
                    }
                }
            }
            refreshSystemMemory()
            showToast(
                if (deletedLocalFile) str(R.string.hub_item_file_deleted)
                else str(R.string.hub_item_deleted)
            )
        }
    }

    fun toggleFavoriteChannel(url: String) {
        if (url.isBlank()) return
        val current = _favoriteChannelUrls.value
        val added = url !in current
        val updated = if (added) current + url else current - url
        _favoriteChannelUrls.value = updated
        settingsManager.saveFavoriteChannels(updated)
        showToast(
            if (added) str(R.string.hub_iptv_fav_added_toast)
            else str(R.string.hub_iptv_fav_removed_toast)
        )
    }

    fun getPlaybackPosition(mediaKey: String): Long {
        return settingsManager.getPlaybackPosition(mediaKey)
    }

    fun savePlaybackPosition(mediaKey: String, positionMs: Long, durationMs: Long) {
        settingsManager.savePlaybackPosition(mediaKey, positionMs, durationMs)
    }

    fun clearPlaybackPosition(mediaKey: String) {
        settingsManager.clearPlaybackPosition(mediaKey)
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun importIptvPlaylist(m3uUrl: String) {
        if (m3uUrl.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val urlObj = URL(m3uUrl.trim())
                val connection = urlObj.openConnection()
                connection.connectTimeout = 8000
                connection.readTimeout = 8000
                val content = connection.getInputStream().bufferedReader(Charsets.UTF_8).use { it.readText() }
                importIptvContent(content)
            } catch (e: Exception) {
                showToast(str(R.string.hub_iptv_import_error, e.localizedMessage ?: ""))
            }
        }
    }

    fun importIptvPlaylistFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                val content = resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                importIptvContent(content)
            } catch (e: Exception) {
                showToast(str(R.string.hub_iptv_import_error, e.localizedMessage ?: ""))
            }
        }
    }

    private suspend fun importIptvContent(content: String) {
        if (content.isBlank()) {
            showToast(str(R.string.hub_iptv_load_error))
            return
        }
        val parsed = M3uParser.parse(content, defaultGroup = str(R.string.hub_iptv_group_default))
        if (parsed.isEmpty()) {
            showToast(str(R.string.hub_iptv_empty_error))
            return
        }
        val existingUrls = dao.getItemsByTypeOnce("IPTV").map { it.pathOrUrl.trim() }.toMutableSet()
        var inserted = 0
        parsed.forEach { channel ->
            if (existingUrls.add(channel.pathOrUrl.trim())) {
                dao.insertItem(channel)
                inserted++
            }
        }
        showToast(str(R.string.hub_iptv_imported_toast, inserted))
    }

    fun addIptvChannel(title: String, streamUrl: String, group: String) {
        val cleanUrl = streamUrl.trim()
        if (!(cleanUrl.startsWith("http://", ignoreCase = true) || cleanUrl.startsWith("https://", ignoreCase = true))) {
            showToast(str(R.string.hub_iptv_channel_validation_error))
            return
        }
        val cleanTitle = title.trim().ifBlank { cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { cleanUrl } }
        val cleanGroup = group.trim().ifBlank { str(R.string.hub_iptv_group_default) }
        viewModelScope.launch(Dispatchers.IO) {
            val existingUrls = dao.getItemsByTypeOnce("IPTV").map { it.pathOrUrl.trim() }
            if (cleanUrl in existingUrls) {
                showToast(str(R.string.hub_iptv_channel_exists_toast))
                return@launch
            }
            dao.insertItem(
                HubItemEntity(
                    title = cleanTitle,
                    type = "IPTV",
                    pathOrUrl = cleanUrl,
                    fileSize = 0L,
                    receivedSource = "IPTV|$cleanGroup|",
                    status = "COMPLETED",
                    progress = 100
                )
            )
            showToast(str(R.string.hub_iptv_channel_added_toast, cleanTitle))
        }
    }

    fun updateIptvChannel(channelId: Int, title: String, streamUrl: String, group: String) {
        val cleanUrl = streamUrl.trim()
        if (!(cleanUrl.startsWith("http://", ignoreCase = true) || cleanUrl.startsWith("https://", ignoreCase = true))) {
            showToast(str(R.string.hub_iptv_channel_validation_error))
            return
        }
        val cleanTitle = title.trim().ifBlank { cleanUrl.substringAfterLast('/').substringBefore('?').ifBlank { cleanUrl } }
        val cleanGroup = group.trim().ifBlank { str(R.string.hub_iptv_group_default) }
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.getItemById(channelId) ?: return@launch
            val oldUrl = existing.pathOrUrl
            val logo = existing.receivedSource.split("|").getOrNull(2).orEmpty()
            dao.updateItem(
                existing.copy(
                    title = cleanTitle,
                    pathOrUrl = cleanUrl,
                    receivedSource = "IPTV|$cleanGroup|$logo"
                )
            )
            if (oldUrl != cleanUrl && oldUrl in _favoriteChannelUrls.value) {
                val updatedFavs = (_favoriteChannelUrls.value - oldUrl) + cleanUrl
                _favoriteChannelUrls.value = updatedFavs
                settingsManager.saveFavoriteChannels(updatedFavs)
            }
            showToast(str(R.string.hub_iptv_channel_updated_toast, cleanTitle))
        }
    }

    fun exportIptvPlaylistToUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val channels = dao.getItemsByTypeOnce("IPTV")
            if (channels.isEmpty()) {
                showToast(str(R.string.hub_iptv_no_channels))
                return@launch
            }
            runCatching {
                val m3uText = M3uParser.export(channels)
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(uri)?.use { stream ->
                    stream.write(m3uText.toByteArray(Charsets.UTF_8))
                } ?: error(str(R.string.error_stream_unavailable))
            }.onSuccess {
                showToast(str(R.string.hub_iptv_export_success, channels.size))
            }.onFailure {
                showToast(str(R.string.hub_iptv_export_error))
            }
        }
    }

    fun clearIptvChannels() {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteItemsByType("IPTV")
            if (_favoriteChannelUrls.value.isNotEmpty()) {
                _favoriteChannelUrls.value = emptySet()
                settingsManager.saveFavoriteChannels(emptySet())
            }
            showToast(str(R.string.hub_iptv_cleared_toast))
        }
    }

    fun runDiskAnalysis() {
        viewModelScope.launch {
            _diskAnalysis.value = _diskAnalysis.value.copy(isScanning = true)
            val result = DiskUsageAnalyzer(localizedContext()).analyzeDisk(
                extraRoots = listOf(settingsManager.getDownloadDirectory())
            )
            _diskAnalysis.value = result
            showToast(str(R.string.disk_analyzer_scan_toast, formatFileSize(result.totalJunkBytes)))
        }
    }

    fun deleteLargeFiles(paths: Set<String>) {
        if (paths.isEmpty()) return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                val bulk = DiskUsageAnalyzer.deleteFiles(paths)
                bulk.deletedPaths.forEach { deletedPath ->
                    runCatching { dao.deleteItemsByPath(deletedPath) }
                    settingsManager.clearPlaybackPosition(deletedPath)
                }
                bulk
            }
            if (res.deletedCount > 0) {
                val remaining = _diskAnalysis.value.largeFiles.filterNot { it.path in res.deletedPaths }
                _diskAnalysis.value = _diskAnalysis.value.copy(largeFiles = remaining)
                refreshSystemMemory()
                showToast(str(R.string.disk_analyzer_bulk_deleted_toast, res.deletedCount, formatFileSize(res.freedBytes)))
            }
        }
    }

    fun clearTvJunk() {
        viewModelScope.launch {
            val freedBytes = DiskUsageAnalyzer(localizedContext()).clearJunkFiles()
            _diskAnalysis.value = _diskAnalysis.value.copy(
                totalJunkBytes = 0L,
                totalJunkFiles = 0,
                categories = emptyList(),
                isCleaned = true
            )
            refreshSystemMemory()
            showToast(str(R.string.disk_analyzer_cleaned_toast, formatFileSize(freedBytes)))
        }
    }

    fun connectNetworkShare(config: NetworkShareConfig, targetPath: String = "") {
        val resolvedPath = targetPath.ifBlank { config.basePath.ifBlank { "/" } }
        viewModelScope.launch {
            _isNetworkLoading.value = true
            _currentConnectedShare.value = config
            _currentSharePath.value = resolvedPath
            val res = NetworkShareManager(localizedContext()).listFtpFiles(config, resolvedPath)
            _isNetworkLoading.value = false
            res.onSuccess { files ->
                _activeShareFiles.value = files
                showToast(str(R.string.network_connected_toast, config.name, files.size))
            }.onFailure { err ->
                _activeShareFiles.value = emptyList()
                showToast(str(R.string.network_connect_error, err.message ?: ""))
            }
        }
    }

    fun navigateShareUp() {
        val config = _currentConnectedShare.value ?: return
        val current = _currentSharePath.value.trimEnd('/')
        if (current.isEmpty() || current == "/") return
        val parent = current.substringBeforeLast('/').ifBlank { "/" }
        connectNetworkShare(config, parent)
    }

    fun openShareFolder(item: NetworkFileItem) {
        val config = _currentConnectedShare.value ?: return
        if (!item.isDirectory) return
        connectNetworkShare(config, item.path)
    }

    fun streamNetworkMedia(config: NetworkShareConfig, item: NetworkFileItem) {
        if (_networkTransferState.value != null) return
        viewModelScope.launch {
            showToast(str(R.string.network_stream_start, item.name))
            _networkTransferState.value = NetworkTransferState(
                fileName = item.name,
                progressPercent = if (item.size > 0L) 0 else -1,
                isStreaming = true
            )
            try {
                val cacheDir = getApplication<Application>().cacheDir
                val res = NetworkShareManager(localizedContext()).prepareMediaForStreaming(
                    config = config,
                    item = item,
                    cacheDir = cacheDir,
                    onProgress = { pct ->
                        _networkTransferState.value = NetworkTransferState(
                            fileName = item.name,
                            progressPercent = pct,
                            isStreaming = true
                        )
                    }
                )
                res.onSuccess { localPath ->
                    playVideo(item.name, localPath)
                }.onFailure { err ->
                    showToast(str(R.string.network_stream_error, err.message ?: ""))
                }
            } finally {
                _networkTransferState.value = null
            }
        }
    }

    fun downloadNetworkFile(config: NetworkShareConfig, item: NetworkFileItem) {
        if (item.isDirectory || _networkTransferState.value != null) return
        viewModelScope.launch {
            _networkTransferState.value = NetworkTransferState(
                fileName = item.name,
                progressPercent = if (item.size > 0L) 0 else -1,
                isStreaming = false
            )
            try {
                val baseDir = settingsManager.getDownloadDirectory()
                val fileType = classifyFileType(item.name)
                val destDir = if (appSettings.value.autoCategorizeDownloads) {
                    when (fileType) {
                        "APK" -> File(baseDir, "APK")
                        "VIDEO" -> File(baseDir, "Video")
                        "AUDIO" -> File(baseDir, "Music")
                        "IMAGE" -> File(baseDir, "Images")
                        else -> baseDir
                    }.also { if (!it.exists()) it.mkdirs() }
                } else {
                    baseDir
                }

                val res = NetworkShareManager(localizedContext()).downloadFtpFile(
                    config = config,
                    item = item,
                    destDir = destDir,
                    onProgress = { pct ->
                        _networkTransferState.value = NetworkTransferState(
                            fileName = item.name,
                            progressPercent = pct,
                            isStreaming = false
                        )
                    }
                )
                res.onSuccess { savedFile ->
                    withContext(Dispatchers.IO) {
                        dao.insertItem(
                            HubItemEntity(
                                title = savedFile.name,
                                type = fileType,
                                pathOrUrl = savedFile.absolutePath,
                                fileSize = savedFile.length(),
                                receivedSource = "FTP:${config.name}",
                                status = "COMPLETED",
                                progress = 100
                            )
                        )
                    }
                    refreshSystemMemory()
                    showToast(str(R.string.network_download_saved_toast, savedFile.name))
                }.onFailure { err ->
                    showToast(str(R.string.network_download_error_toast, err.message ?: ""))
                }
            } finally {
                _networkTransferState.value = null
            }
        }
    }

    fun disconnectNetworkShare() {
        _currentConnectedShare.value = null
        _currentSharePath.value = "/"
        _activeShareFiles.value = emptyList()
        showToast(str(R.string.network_disconnected_toast))
    }

    fun addNetworkShare(config: NetworkShareConfig) {
        val updated = _networkShares.value + config
        _networkShares.value = updated
        settingsManager.saveNetworkShares(updated)
        showToast(str(R.string.network_share_saved_toast, config.name))
    }

    fun updateNetworkShare(config: NetworkShareConfig) {
        val updated = _networkShares.value.map { if (it.id == config.id) config else it }
        _networkShares.value = updated
        settingsManager.saveNetworkShares(updated)
        if (_currentConnectedShare.value?.id == config.id) {
            _currentConnectedShare.value = config
        }
        showToast(str(R.string.network_share_saved_toast, config.name))
    }

    fun deleteNetworkShare(share: NetworkShareConfig) {
        val updated = _networkShares.value.filterNot { it.id == share.id }
        _networkShares.value = updated
        settingsManager.saveNetworkShares(updated)
        if (_currentConnectedShare.value?.id == share.id) {
            disconnectNetworkShare()
        }
        showToast(str(R.string.network_share_deleted_toast, share.name))
    }

    fun exportBackupToUri(uri: android.net.Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val favs = _favoriteChannelUrls.value
                val channels = dao.getItemsByTypeOnce("IPTV").map { item ->
                    IptvBackupItem(
                        title = item.title,
                        url = item.pathOrUrl,
                        isFavorite = item.pathOrUrl in favs
                    )
                }
                val bookmarks = dao.getBookmarksOnce().map { bm ->
                    BookmarkBackupItem(title = bm.title, url = bm.url)
                }
                val payload = BackupPayload(
                    settings = appSettings.value,
                    networkShares = _networkShares.value,
                    iptvChannels = channels,
                    bookmarks = bookmarks
                )
                val json = BackupManager.encode(payload)
                val resolver = getApplication<Application>().contentResolver
                resolver.openOutputStream(uri)?.use { stream ->
                    stream.write(json.toByteArray(Charsets.UTF_8))
                } ?: error(str(R.string.error_stream_unavailable))
            }.onSuccess {
                showToast(str(R.string.settings_backup_export_success))
            }.onFailure { err ->
                showToast(str(R.string.settings_backup_export_error, err.localizedMessage ?: ""))
            }
        }
    }

    fun importBackupFromUri(uri: android.net.Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val raw = runCatching {
                val resolver = getApplication<Application>().contentResolver
                resolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: error(str(R.string.error_stream_unavailable))
            }.getOrNull()

            if (raw.isNullOrBlank()) {
                showToast(str(R.string.settings_backup_import_error))
                return@launch
            }

            val payload = BackupManager.decode(raw, appSettings.value).getOrNull()
            if (payload == null) {
                showToast(str(R.string.settings_backup_import_error))
                return@launch
            }

            payload.settings?.let { restoredSettings ->
                val portChanged = restoredSettings.webServerPort != appSettings.value.webServerPort
                settingsManager.updateSettings(restoredSettings)
                if (portChanged && _isServerRunning.value) {
                    withContext(Dispatchers.Main) { startServer() }
                }
            }

            // Merge network shares (deduplicate by host + port + basePath)
            val existingShares = _networkShares.value.toMutableList()
            val shareKeys = existingShares.map { "${it.host.lowercase()}:${it.port}:${it.basePath}" }.toMutableSet()
            var addedShares = 0
            payload.networkShares.forEach { share ->
                val key = "${share.host.lowercase()}:${share.port}:${share.basePath}"
                if (shareKeys.add(key)) {
                    existingShares.add(share)
                    addedShares++
                }
            }
            if (addedShares > 0) {
                _networkShares.value = existingShares
                settingsManager.saveNetworkShares(existingShares)
            }

            // Merge IPTV channels (deduplicate by URL) & favorites
            val existingChannelUrls = dao.getItemsByTypeOnce("IPTV").map { it.pathOrUrl.trim() }.toMutableSet()
            val updatedFavs = _favoriteChannelUrls.value.toMutableSet()
            var addedChannels = 0
            payload.iptvChannels.forEach { ch ->
                if (existingChannelUrls.add(ch.url)) {
                    dao.insertItem(
                        HubItemEntity(
                            title = ch.title,
                            type = "IPTV",
                            pathOrUrl = ch.url,
                            fileSize = 0L,
                            receivedSource = "IPTV_PLAYLIST",
                            status = "COMPLETED",
                            progress = 100
                        )
                    )
                    addedChannels++
                }
                if (ch.isFavorite) {
                    updatedFavs.add(ch.url)
                }
            }
            if (updatedFavs != _favoriteChannelUrls.value) {
                _favoriteChannelUrls.value = updatedFavs
                settingsManager.saveFavoriteChannels(updatedFavs)
            }

            // Merge browser bookmarks (deduplicate by URL)
            val existingBookmarkUrls = dao.getBookmarksOnce()
                .map { it.url.trimEnd('/').lowercase() }
                .toMutableSet()
            var addedBookmarks = 0
            payload.bookmarks.forEach { bm ->
                val key = bm.url.trimEnd('/').lowercase()
                if (existingBookmarkUrls.add(key)) {
                    dao.insertHistory(
                        BrowserHistoryEntity(
                            title = bm.title,
                            url = bm.url,
                            isBookmark = true
                        )
                    )
                    addedBookmarks++
                }
            }

            showToast(str(R.string.settings_backup_import_success, addedChannels, addedBookmarks, addedShares))
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkCallback?.let { callback ->
            runCatching {
                val cm = getApplication<Application>().getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                cm?.unregisterNetworkCallback(callback)
            }
        }
        networkCallback = null
        schedulerJob?.cancel()
        stopServer()
    }
}
