package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import com.example.fetcher.MultiThreadDownloader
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
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.SecureRandom
import java.util.Locale
import java.util.UUID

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

    private val _recreateActivityEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val recreateActivityEvent = _recreateActivityEvent.asSharedFlow()

    private val secureRandom = SecureRandom()
    private val serverLock = Any()
    private var networkBrowseJob: Job? = null
    private var pendingInstallApkFile: File? = null
    private var pendingInstallPackageName: String? = null
    private var pendingInstallPrevUpdateTime: Long? = null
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
                settingsManager.updateSettings { it.copy(bridgePin = pin) }
            }
            if (appSettings.value.autoStartWebServer) {
                runCatching { startServer() }
            }
            if (appSettings.value.autoOptimizeEnabled && appSettings.value.autoOptimizeSchedule == "STARTUP") {
                runCatching {
                    val activePaths = dao.getActiveDownloadPathsOnce().toSet()
                    optimizer.runBackgroundOptimization(
                        activeDownloadPaths = activePaths,
                        extraDownloadRoots = listOf(settingsManager.getDownloadDirectory())
                    )
                    markOptimizedNow()
                    refreshSystemMemory()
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
        viewModelScope.launch(Dispatchers.IO) {
            val desiredPort = appSettings.value.webServerPort.takeIf { it in 1024..65535 } ?: 8080
            val started: Boolean
            synchronized(serverLock) {
                if (webServer?.isRunning == true && webServer?.port == desiredPort) {
                    _isServerRunning.value = true
                    return@launch
                }
                webServer?.stop()
                webServer = null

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
                started = server.start()
                if (started) {
                    webServer = server
                }
                _isServerRunning.value = started
            }
            if (!started) {
                showToast("${str(R.string.bridge_server_stopped)} (port $desiredPort)")
            }
        }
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
        synchronized(serverLock) {
            webServer?.stop()
            webServer = null
            _isServerRunning.value = false
        }
    }

    private fun generateFourDigitPin(): String {
        return String.format(Locale.US, "%04d", secureRandom.nextInt(10000))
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
        val updated = settingsManager.updateSettings { current ->
            val pin = if (enabled) {
                current.bridgePin.takeIf { it.length == 4 } ?: generateFourDigitPin()
            } else {
                current.bridgePin
            }
            current.copy(bridgePinEnabled = enabled, bridgePin = pin)
        }
        if (enabled) {
            showToast(str(R.string.bridge_pin_enabled_toast, updated.bridgePin))
        } else {
            showToast(str(R.string.bridge_pin_disabled_toast))
        }
    }

    fun regenerateBridgePin() {
        val newPin = generateFourDigitPin()
        settingsManager.updateSettings { it.copy(bridgePinEnabled = true, bridgePin = newPin) }
        showToast(str(R.string.bridge_pin_regenerated_toast, newPin))
    }

    private fun markOptimizedNow() {
        settingsManager.updateSettings { it.copy(lastOptimizedAt = System.currentTimeMillis()) }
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
                        val activePaths = dao.getActiveDownloadPathsOnce().toSet()
                        optimizer.runBackgroundOptimization(
                            activeDownloadPaths = activePaths,
                            extraDownloadRoots = listOf(settingsManager.getDownloadDirectory())
                        )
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
        val portChanged = port != appSettings.value.webServerPort
        settingsManager.updateSettings { it.copy(webServerPort = port) }
        showToast(str(R.string.settings_saved_toast))
        if (portChanged && _isServerRunning.value) {
            startServer()
        }
    }

    fun setAppLanguage(langCode: String) {
        val normalized = AppSettingsManager.normalizeLanguageCode(langCode) ?: "SYSTEM"
        if (appSettings.value.appLanguage == normalized) return
        settingsManager.updateSettings { it.copy(appLanguage = normalized) }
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
            val activePaths = dao.getActiveDownloadPathsOnce().toSet()
            optimizer.runBackgroundOptimization(
                activeDownloadPaths = activePaths,
                extraDownloadRoots = listOf(settingsManager.getDownloadDirectory())
            )
            markOptimizedNow()
            refreshSystemMemory()
            showToast(str(R.string.opt_toast_done))
        }
    }

    fun dismissOptimizationProgress() {
        optimizer.dismissProgress()
    }

    private fun extractUrlExtension(url: String): String {
        val path = runCatching { Uri.parse(url).path }.getOrNull()
            ?: url.substringBefore('?').substringBefore('#')
        val leaf = path.substringAfterLast('/')
        return if ('.' in leaf) leaf.substringAfterLast('.').lowercase(Locale.US) else ""
    }

    fun downloadUrl(url: String, customTitle: String? = null) {
        val cleanUrl = url.trim()
        if (cleanUrl.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val baseDir = settingsManager.getDownloadDirectory()
            val settings = appSettings.value
            val targetDir = if (settings.autoCategorizeDownloads) {
                val ext = extractUrlExtension(cleanUrl)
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

            val started = DownloadService.startDownload(
                context = getApplication(),
                url = cleanUrl,
                title = customTitle,
                targetDir = targetDir.absolutePath,
                maxThreads = settings.maxDownloadThreads
            )
            if (started) {
                showToast(str(R.string.fetcher_added_toast, settings.maxDownloadThreads))
            } else {
                showToast(str(R.string.fetcher_status_failed))
            }
        }
    }

    fun pauseDownload(itemId: Int) {
        if (DownloadService.pauseDownload(getApplication(), itemId)) {
            showToast(str(R.string.fetcher_paused_toast))
        } else {
            MultiThreadDownloader.cancelActiveJob(itemId)
            viewModelScope.launch(Dispatchers.IO) {
                dao.getItemById(itemId)?.let { item ->
                    dao.updateItem(item.copy(status = "PAUSED", downloadSpeed = str(R.string.dl_status_paused)))
                }
            }
            showToast(str(R.string.fetcher_paused_toast))
        }
    }

    fun resumeDownload(itemId: Int) {
        if (DownloadService.resumeDownload(getApplication(), itemId)) {
            showToast(str(R.string.fetcher_resumed_toast))
        } else {
            showToast(str(R.string.fetcher_status_failed))
        }
    }

    fun retryDownload(itemId: Int) {
        if (DownloadService.retryDownload(getApplication(), itemId)) {
            showToast(str(R.string.fetcher_retrying_toast))
        } else {
            showToast(str(R.string.fetcher_status_failed))
        }
    }

    fun cancelDownload(itemId: Int) {
        MultiThreadDownloader.cancelActiveJob(itemId)
        viewModelScope.launch(Dispatchers.IO) {
            val item = dao.getItemById(itemId)
            if (item == null) {
                return@launch
            }
            val wasActive = item.status == "DOWNLOADING" || item.status == "PAUSED"
            if (wasActive && DownloadService.cancelDownload(getApplication(), itemId)) {
                showToast(str(R.string.fetcher_cancelled_toast))
                return@launch
            }
            // Directly clean up DB row and partial chunk files without starting a zombie DownloadService
            val path = item.pathOrUrl
            if (path.isNotBlank() && !path.startsWith("http://", ignoreCase = true) && !path.startsWith("https://", ignoreCase = true)) {
                val file = File(path)
                file.parentFile?.listFiles { child ->
                    child.isFile && child.name.startsWith("${file.name}.part")
                }?.forEach { part -> runCatching { part.delete() } }
                if (item.status != "COMPLETED" && file.exists()) {
                    runCatching { file.delete() }
                }
            }
            dao.deleteItemById(itemId)
            showToast(if (wasActive) str(R.string.fetcher_cancelled_toast) else str(R.string.hub_item_deleted))
        }
    }

    fun setAdBlockerEnabled(enabled: Boolean) {
        if (appSettings.value.adBlockerEnabled == enabled) return
        settingsManager.updateSettings { it.copy(adBlockerEnabled = enabled) }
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
        val targetId = items.getOrNull(startIndex)?.id
        val valid = items.filter { it.type == "AUDIO" }
        if (valid.isEmpty()) return
        val resolvedIndex = if (targetId != null) valid.indexOfFirst { it.id == targetId } else -1
        val finalIndex = if (resolvedIndex >= 0) resolvedIndex else startIndex
        if (finalIndex !in valid.indices) return
        _audioQueue.value = valid
        _audioQueueIndex.value = finalIndex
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
        if (_audioQueue.value.isNotEmpty()) {
            stopAudioQueue()
        }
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

    private fun getInstalledPackageLastUpdateTime(pkgName: String): Long? {
        return try {
            val pm = getApplication<Application>().packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(pkgName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(pkgName, 0)
            }
            info.lastUpdateTime
        } catch (_: Exception) {
            null
        }
    }

    fun installApkFile(filePath: String) {
        val file = File(filePath)
        when (val result = appManager.installApk(file)) {
            is SideloadAppManager.InstallResult.Started -> {
                pendingInstallApkFile = file
                pendingInstallPackageName = result.packageName
                pendingInstallPrevUpdateTime = result.packageName?.let { getInstalledPackageLastUpdateTime(it) }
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
        val prevUpdateTime = pendingInstallPrevUpdateTime
        val startedAt = pendingInstallTimestamp
        // Only evaluate after returning from the system installer (at least 1 second elapsed)
        if (System.currentTimeMillis() - startedAt < 1000L) return

        pendingInstallApkFile = null
        pendingInstallPackageName = null
        pendingInstallPrevUpdateTime = null
        pendingInstallTimestamp = 0L

        if (!appSettings.value.autoCleanApkAfterInstall) return
        viewModelScope.launch(Dispatchers.IO) {
            val currentUpdateTime = pkgName?.let { getInstalledPackageLastUpdateTime(it) }
            val installSucceeded = currentUpdateTime != null &&
                (prevUpdateTime == null || currentUpdateTime > prevUpdateTime)
            if (installSucceeded && pendingFile.exists()) {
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
        viewModelScope.launch(Dispatchers.IO) {
            val latest = dao.getLatestHistoryOnce()
            if (latest != null && latest.url == cleanUrl) return@launch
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
        val normalizedKey = cleanUrl.trimEnd('/').lowercase(Locale.US)
        viewModelScope.launch(Dispatchers.IO) {
            val matches = dao.getBookmarksOnce().filter {
                it.url.trim().trimEnd('/').lowercase(Locale.US) == normalizedKey
            }
            if (matches.isNotEmpty()) {
                matches.forEach { dao.deleteHistoryById(it.id) }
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
        if (cleanName.isEmpty() || cleanName == "." || cleanName == ".." ||
            cleanName.contains('/') || cleanName.contains('\\')
        ) {
            showToast(str(R.string.file_rename_error_toast))
            return
        }
        val parent = file.parentFile ?: run {
            showToast(str(R.string.file_rename_error_toast))
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val target = File(parent, cleanName)
            if (target.exists()) {
                showToast(str(R.string.file_rename_error_toast))
                return@launch
            }
            val oldPath = file.absolutePath
            val isDir = file.isDirectory
            val ok = runCatching { file.renameTo(target) }.getOrDefault(false)
            if (ok) {
                runCatching {
                    if (isDir) {
                        val oldPrefix = "$oldPath/"
                        val children = dao.getItemsByPathPrefixOnce(oldPrefix)
                        children.forEach { child ->
                            val newChildPath = target.absolutePath + child.pathOrUrl.removePrefix(oldPath)
                            dao.updateItem(child.copy(pathOrUrl = newChildPath))
                        }
                        dao.updateItemPathAndTitle(oldPath, target.absolutePath, target.name)
                    } else {
                        val newType = classifyFileType(target.name)
                        val matches = dao.getItemsByPathPrefixOnce(oldPath).filter { it.pathOrUrl == oldPath }
                        if (matches.isNotEmpty()) {
                            matches.forEach { item ->
                                dao.updateItem(
                                    item.copy(
                                        pathOrUrl = target.absolutePath,
                                        title = target.name,
                                        type = newType
                                    )
                                )
                            }
                        } else {
                            dao.updateItemPathAndTitle(oldPath, target.absolutePath, target.name)
                        }
                    }
                }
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
            val isDir = file.isDirectory
            val deleted = runCatching {
                if (isDir) file.deleteRecursively() else file.delete()
            }.getOrDefault(false)
            if (deleted) {
                runCatching {
                    if (isDir) {
                        dao.deleteItemsByPathOrPrefix(path, "$path/")
                    } else {
                        dao.deleteItemsByPath(path)
                    }
                }
                val currentQueue = _audioQueue.value
                val updatedQueue = if (isDir) {
                    currentQueue.filterNot { it.pathOrUrl == path || it.pathOrUrl.startsWith("$path/") }
                } else {
                    currentQueue.filterNot { it.pathOrUrl == path }
                }
                if (updatedQueue.size != currentQueue.size) {
                    _audioQueue.value = updatedQueue
                    if (updatedQueue.isEmpty()) {
                        _audioQueueIndex.value = -1
                    } else if (_audioQueueIndex.value >= updatedQueue.size) {
                        _audioQueueIndex.value = updatedQueue.lastIndex
                    }
                }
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

        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()

        if (sharedStream != null && (mimeType != "text/plain" || sharedText.isNullOrBlank())) {
            importSharedUri(sharedStream)
            return true
        }

        if (!sharedText.isNullOrBlank()) {
            val urlRegex = """https?://\S+""".toRegex()
            val matchedUrl = urlRegex.find(sharedText)?.value?.trimEnd('.', ',', ')', ']', ';', '!', '?')
            if (!matchedUrl.isNullOrBlank()) {
                viewModelScope.launch(Dispatchers.IO) {
                    dao.insertClipboard(ClipboardEntity(content = matchedUrl, senderName = str(R.string.bridge_sender_shared)))
                }
                val ext = extractUrlExtension(matchedUrl)
                val directDownloadExts = setOf("apk", "mp4", "mkv", "avi", "mov", "webm", "ts", "mp3", "m4a", "flac", "wav", "aac", "ogg", "zip", "rar")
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

    private fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dot = fileName.lastIndexOf('.')
        val stem = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "${stem}_$counter$ext")
            counter++
        }
        return candidate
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

            val cleanedName = resolvedName
                .substringAfterLast('/')
                .substringAfterLast('\\')
                .replace(Regex("""[\\/:*?"<>|]"""), "_")
                .trim()
                .trim('.')
            val safeName = if (cleanedName.isBlank() || cleanedName == "." || cleanedName == "..") {
                "shared_${System.currentTimeMillis()}"
            } else {
                cleanedName
            }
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

            val outFile = uniqueFile(targetDir, safeName)
            val copied = runCatching {
                resolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                } ?: return@runCatching false
                true
            }.getOrElse {
                runCatching { if (outFile.exists()) outFile.delete() }
                false
            }

            if (copied && outFile.exists()) {
                dao.insertItem(
                    HubItemEntity(
                        title = outFile.name,
                        type = fileType,
                        pathOrUrl = outFile.absolutePath,
                        fileSize = outFile.length(),
                        receivedSource = "SHARE_INTENT",
                        status = "COMPLETED"
                    )
                )
                refreshSystemMemory()
                _selectedTab.value = 3
                showToast(str(R.string.share_received_file_toast, outFile.name))
            } else {
                runCatching { if (outFile.exists()) outFile.delete() }
                showToast(str(R.string.share_received_file_error_toast))
            }
        }
    }

    fun deleteHubItem(id: Int, deleteLocalFile: Boolean = true) {
        MultiThreadDownloader.cancelActiveJob(id)
        viewModelScope.launch(Dispatchers.IO) {
            val item = dao.getItemById(id)
            var deletedLocalFile = false
            if (item != null) {
                if (item.status == "DOWNLOADING" || item.status == "PAUSED") {
                    DownloadService.cancelDownload(getApplication(), id)
                }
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

    private fun readTextBounded(input: InputStream, maxBytes: Int = 15 * 1024 * 1024): String {
        val baos = ByteArrayOutputStream()
        val buffer = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            total += read
            if (total > maxBytes) {
                throw IllegalStateException("File exceeds maximum allowed size (${maxBytes / (1024 * 1024)} MB)")
            }
            baos.write(buffer, 0, read)
        }
        return baos.toString(Charsets.UTF_8.name())
    }

    fun importIptvPlaylist(m3uUrl: String) {
        val trimmed = m3uUrl.trim()
        if (trimmed.isBlank()) return
        if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            showToast(str(R.string.hub_iptv_load_error))
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            var connection: HttpURLConnection? = null
            try {
                val urlObj = URL(trimmed)
                connection = (urlObj.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 10000
                    instanceFollowRedirects = true
                }
                val content = connection.inputStream.use { readTextBounded(it) }
                importIptvContent(content)
            } catch (e: Exception) {
                showToast(str(R.string.hub_iptv_import_error, e.localizedMessage ?: ""))
            } finally {
                connection?.disconnect()
            }
        }
    }

    fun importIptvPlaylistFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val resolver = getApplication<Application>().contentResolver
                val content = resolver.openInputStream(uri)?.use { readTextBounded(it) }.orEmpty()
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
        val cleanGroup = group.replace("|", "/").trim().ifBlank { str(R.string.hub_iptv_group_default) }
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
        val cleanGroup = group.replace("|", "/").trim().ifBlank { str(R.string.hub_iptv_group_default) }
        viewModelScope.launch(Dispatchers.IO) {
            val existing = dao.getItemById(channelId) ?: return@launch
            val duplicateExists = dao.getItemsByTypeOnce("IPTV").any { it.id != channelId && it.pathOrUrl.trim() == cleanUrl }
            if (duplicateExists) {
                showToast(str(R.string.hub_iptv_channel_exists_toast))
                return@launch
            }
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
            val downloadDir = withContext(Dispatchers.IO) { settingsManager.getDownloadDirectory() }
            val result = DiskUsageAnalyzer(localizedContext()).analyzeDisk(
                extraRoots = listOf(downloadDir)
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
            val analyzer = DiskUsageAnalyzer(localizedContext())
            val downloadDir = withContext(Dispatchers.IO) { settingsManager.getDownloadDirectory() }
            val freedBytes = analyzer.clearJunkFiles(extraRoots = listOf(downloadDir))
            val refreshed = analyzer.analyzeDisk(extraRoots = listOf(downloadDir))
            _diskAnalysis.value = refreshed.copy(isCleaned = refreshed.totalJunkBytes == 0L)
            refreshSystemMemory()
            showToast(str(R.string.disk_analyzer_cleaned_toast, formatFileSize(freedBytes)))
        }
    }

    fun connectNetworkShare(config: NetworkShareConfig, targetPath: String = "") {
        val resolvedPath = targetPath.ifBlank { config.basePath.ifBlank { "/" } }
        networkBrowseJob?.cancel()
        networkBrowseJob = viewModelScope.launch {
            _isNetworkLoading.value = true
            val res = NetworkShareManager(localizedContext()).listFtpFiles(config, resolvedPath)
            if (!isActive) return@launch
            _isNetworkLoading.value = false
            res.onSuccess { files ->
                _currentConnectedShare.value = config
                _currentSharePath.value = resolvedPath
                _activeShareFiles.value = files
                showToast(str(R.string.network_connected_toast, config.name, files.size))
            }.onFailure { err ->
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
                val baseDir = withContext(Dispatchers.IO) { settingsManager.getDownloadDirectory() }
                val fileType = classifyFileType(item.name)
                val destDir = withContext(Dispatchers.IO) {
                    if (appSettings.value.autoCategorizeDownloads) {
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
        networkBrowseJob?.cancel()
        networkBrowseJob = null
        _isNetworkLoading.value = false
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
                    val parts = item.receivedSource.split("|")
                    IptvBackupItem(
                        title = item.title,
                        url = item.pathOrUrl,
                        isFavorite = item.pathOrUrl in favs,
                        group = parts.getOrNull(1).orEmpty().trim(),
                        logo = parts.getOrNull(2).orEmpty().trim()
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
                resolver.openInputStream(uri)?.use { readTextBounded(it) }
                    ?: error(str(R.string.error_stream_unavailable))
            }.getOrNull()

            if (raw.isNullOrBlank()) {
                showToast(str(R.string.settings_backup_import_error))
                return@launch
            }

            val prevSettings = appSettings.value
            val payload = BackupManager.decode(raw, prevSettings).getOrNull()
            if (payload == null) {
                showToast(str(R.string.settings_backup_import_error))
                return@launch
            }

            var languageChanged = false
            payload.settings?.let { restoredSettings ->
                val fixedSettings = if (restoredSettings.bridgePinEnabled && restoredSettings.bridgePin.length != 4) {
                    restoredSettings.copy(bridgePin = generateFourDigitPin())
                } else {
                    restoredSettings
                }
                val portChanged = fixedSettings.webServerPort != prevSettings.webServerPort
                languageChanged = fixedSettings.appLanguage != prevSettings.appLanguage
                settingsManager.updateSettings(fixedSettings)
                if (portChanged && _isServerRunning.value) {
                    startServer()
                }
            }

            // Merge network shares (deduplicate by host + port + basePath AND ensure unique IDs)
            val existingShares = _networkShares.value.toMutableList()
            val shareKeys = existingShares.map { "${it.host.lowercase(Locale.US)}:${it.port}:${it.basePath}" }.toMutableSet()
            val shareIds = existingShares.map { it.id }.toMutableSet()
            var addedShares = 0
            payload.networkShares.forEach { share ->
                val key = "${share.host.lowercase(Locale.US)}:${share.port}:${share.basePath}"
                if (shareKeys.add(key)) {
                    val uniqueShare = if (shareIds.add(share.id)) {
                        share
                    } else {
                        val newId = UUID.randomUUID().toString()
                        shareIds.add(newId)
                        share.copy(id = newId)
                    }
                    existingShares.add(uniqueShare)
                    addedShares++
                }
            }
            if (addedShares > 0) {
                _networkShares.value = existingShares
                settingsManager.saveNetworkShares(existingShares)
            }

            // Merge IPTV channels (deduplicate by URL) & favorites while preserving group & logo
            val existingChannelUrls = dao.getItemsByTypeOnce("IPTV").map { it.pathOrUrl.trim() }.toMutableSet()
            val updatedFavs = _favoriteChannelUrls.value.toMutableSet()
            val defaultGroup = str(R.string.hub_iptv_group_default)
            var addedChannels = 0
            payload.iptvChannels.forEach { ch ->
                if (existingChannelUrls.add(ch.url)) {
                    val safeGroup = ch.group.replace("|", "/").trim().ifBlank { defaultGroup }
                    val safeLogo = ch.logo.trim()
                    dao.insertItem(
                        HubItemEntity(
                            title = ch.title,
                            type = "IPTV",
                            pathOrUrl = ch.url,
                            fileSize = 0L,
                            receivedSource = "IPTV|$safeGroup|$safeLogo",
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
                .map { it.url.trimEnd('/').lowercase(Locale.US) }
                .toMutableSet()
            var addedBookmarks = 0
            payload.bookmarks.forEach { bm ->
                val key = bm.url.trimEnd('/').lowercase(Locale.US)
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
            if (languageChanged) {
                _recreateActivityEvent.emit(Unit)
            }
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
