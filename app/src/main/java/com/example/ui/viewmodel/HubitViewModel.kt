package com.example.ui.viewmodel

import android.app.Application
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.bridge.LocalWebDashboardServer
import com.example.bridge.NetworkUtils
import com.example.data.AppSettingsManager
import com.example.data.db.AppDatabase
import com.example.data.db.ClipboardEntity
import com.example.data.db.HubItemEntity
import com.example.data.model.AppSettings
import com.example.data.model.InstalledAppInfo
import com.example.data.model.SystemMemoryInfo
import com.example.fetcher.DownloadService
import com.example.fetcher.MultiThreadDownloader
import com.example.hub.SideloadAppManager
import com.example.optimizer.OptimizationProgress
import com.example.optimizer.SystemOptimizer
import com.example.optimizer.DiskUsageAnalyzer
import com.example.optimizer.DiskAnalysisResult
import com.example.network.NetworkShareManager
import com.example.network.NetworkShareConfig
import com.example.network.NetworkFileItem
import com.example.ui.screens.formatFileSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class HubitViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getDatabase(application)
    private val dao = db.hubDao()

    val allHubItems: StateFlow<List<HubItemEntity>> = dao.getAllItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeDownloads: StateFlow<List<HubItemEntity>> = dao.getActiveDownloads()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val latestItem: StateFlow<HubItemEntity?> = dao.getLatestItem()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val clipboardHistory: StateFlow<List<ClipboardEntity>> = dao.getAllClipboardItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _selectedTab = MutableStateFlow(0)
    val selectedTab: StateFlow<Int> = _selectedTab.asStateFlow()

    private val _showSplash = MutableStateFlow(true)
    val showSplash: StateFlow<Boolean> = _showSplash.asStateFlow()

    private val _hubSubTab = MutableStateFlow(0)
    val hubSubTab: StateFlow<Int> = _hubSubTab.asStateFlow()

    private val _fetcherSubTab = MutableStateFlow(0)
    val fetcherSubTab: StateFlow<Int> = _fetcherSubTab.asStateFlow()

    private val _localIpAddress = MutableStateFlow("192.168.1.105")
    val localIpAddress: StateFlow<String> = _localIpAddress.asStateFlow()

    private val _isServerRunning = MutableStateFlow(false)
    val isServerRunning: StateFlow<Boolean> = _isServerRunning.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _systemMemoryInfo = MutableStateFlow<SystemMemoryInfo?>(null)
    val systemMemoryInfo: StateFlow<SystemMemoryInfo?> = _systemMemoryInfo.asStateFlow()

    private val _activeVideoToPlay = MutableStateFlow<Pair<String, String>?>(null) // Title to Path/Url
    val activeVideoToPlay: StateFlow<Pair<String, String>?> = _activeVideoToPlay.asStateFlow()

    private val _browserTargetUrl = MutableStateFlow<String?>(null)
    val browserTargetUrl: StateFlow<String?> = _browserTargetUrl.asStateFlow()

    private val _remoteCommand = MutableSharedFlow<String>(extraBufferCapacity = 64)
    val remoteCommand = _remoteCommand.asSharedFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val settingsManager = AppSettingsManager(application)
    val appSettings: StateFlow<AppSettings> = settingsManager.settings

    private val downloader = MultiThreadDownloader(application, dao)
    private val appManager = SideloadAppManager(application)
    private val optimizer = SystemOptimizer(application)
    val optimizationProgress: StateFlow<OptimizationProgress> = optimizer.optimizationProgress

    private val diskAnalyzer = DiskUsageAnalyzer(application)
    private val _diskAnalysis = MutableStateFlow(DiskAnalysisResult())
    val diskAnalysis: StateFlow<DiskAnalysisResult> = _diskAnalysis.asStateFlow()

    private val networkShareManager = NetworkShareManager()
    private val _networkShares = MutableStateFlow<List<NetworkShareConfig>>(
        listOf(
            NetworkShareConfig(
                name = "PC Phim & Nhạc Gia Đình",
                protocol = "FTP",
                host = "192.168.1.100",
                port = 21,
                username = "tv",
                basePath = "/Media"
            ),
            NetworkShareConfig(
                name = "Ổ cứng Mạng NAS Synology",
                protocol = "FTP",
                host = "192.168.1.200",
                port = 2121,
                username = "anonymous",
                basePath = "/Movies"
            )
        )
    )
    val networkShares: StateFlow<List<NetworkShareConfig>> = _networkShares.asStateFlow()

    private val _activeShareFiles = MutableStateFlow<List<NetworkFileItem>>(emptyList())
    val activeShareFiles: StateFlow<List<NetworkFileItem>> = _activeShareFiles.asStateFlow()

    private val _isNetworkLoading = MutableStateFlow(false)
    val isNetworkLoading: StateFlow<Boolean> = _isNetworkLoading.asStateFlow()

    private val _currentConnectedShare = MutableStateFlow<NetworkShareConfig?>(null)
    val currentConnectedShare: StateFlow<NetworkShareConfig?> = _currentConnectedShare.asStateFlow()

    private var webServer: LocalWebDashboardServer? = null

    init {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { refreshNetworkInfo() }
            runCatching { refreshSystemMemory() }
            runCatching { loadInstalledApps() }
            if (appSettings.value.autoStartWebServer) {
                runCatching { startServer() }
            }
            if (appSettings.value.autoOptimizeEnabled && appSettings.value.autoOptimizeSchedule == "STARTUP") {
                runCatching { optimizer.runBackgroundOptimization() }
            }
        }

        // Seed initial items if DB is empty
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                if (dao.getItemCount() == 0) {
                    val demoList = listOf(
                        HubItemEntity(
                            title = "Kiem_Hiep_3D_v2.4.apk",
                            type = "APK",
                            pathOrUrl = "/storage/emulated/0/Download/Hubit/Kiem_Hiep_3D_v2.4.apk",
                            fileSize = 48500000L,
                            receivedSource = "WEB_DASHBOARD",
                            status = "COMPLETED"
                        ),
                        HubItemEntity(
                            title = "Trailer_Phim_Bom_Tan_4K.mp4",
                            type = "VIDEO",
                            pathOrUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
                            fileSize = 158000000L,
                            receivedSource = "DOWNLOADER",
                            status = "COMPLETED"
                        ),
                        HubItemEntity(
                            title = "VTV1 HD (Kênh Tin Tức)",
                            type = "IPTV",
                            pathOrUrl = "https://play.contentvn.com/live/vtv1/index.m3u8",
                            fileSize = 0L,
                            receivedSource = "IPTV|VTV|https://img.upanh.tv/2023/11/02/vtv1_logo.png",
                            status = "COMPLETED"
                        ),
                        HubItemEntity(
                            title = "VTV3 HD (Kênh Giải Trí)",
                            type = "IPTV",
                            pathOrUrl = "https://play.contentvn.com/live/vtv3/index.m3u8",
                            fileSize = 0L,
                            receivedSource = "IPTV|VTV|https://img.upanh.tv/2023/11/02/vtv3_logo.png",
                            status = "COMPLETED"
                        ),
                        HubItemEntity(
                            title = "VTV6 HD (Kênh Thể Thao)",
                            type = "IPTV",
                            pathOrUrl = "https://play.contentvn.com/live/vtv6/index.m3u8",
                            fileSize = 0L,
                            receivedSource = "IPTV|VTV|https://img.upanh.tv/2023/11/02/vtv6_logo.png",
                            status = "COMPLETED"
                        )
                    )
                    demoList.forEach { dao.insertItem(it) }
                }
            }
        }
    }

    fun selectTab(index: Int) {
        _selectedTab.value = index
    }

    fun dismissSplash() {
        _showSplash.value = false
    }

    fun setShowSplash(show: Boolean) {
        _showSplash.value = show
    }

    fun selectHubSubTab(index: Int) {
        _hubSubTab.value = index
    }

    fun selectFetcherSubTab(index: Int) {
        _fetcherSubTab.value = index
    }

    fun refreshNetworkInfo() {
        val ip = NetworkUtils.getLocalIpAddress(getApplication())
        _localIpAddress.value = ip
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
        if (webServer?.isRunning == true) return
        webServer = LocalWebDashboardServer(
            context = getApplication(),
            port = 8080,
            onFileReceived = { fileName, filePath, fileSize ->
                viewModelScope.launch(Dispatchers.IO) {
                    val fileType = when {
                        fileName.endsWith(".apk", true) -> "APK"
                        fileName.endsWith(".mp4", true) || fileName.endsWith(".mkv", true) -> "VIDEO"
                        else -> "FILE"
                    }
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
                    showToast("📥 Đã nhận file từ điện thoại: $fileName")
                }
            },
            onUrlReceived = { url ->
                viewModelScope.launch {
                    downloadUrl(url = url)
                }
            },
            onClipboardReceived = { text ->
                viewModelScope.launch(Dispatchers.IO) {
                    dao.insertClipboard(ClipboardEntity(content = text, senderName = "Phone Web Dashboard"))
                    showToast("📋 Đã đồng bộ Bộ nhớ tạm: $text")
                }
            },
            onRemoteKey = { key ->
                viewModelScope.launch {
                    _remoteCommand.emit(key)
                }
                showToast("🎮 Remote key: $key")
            }
        )
        webServer?.start()
        _isServerRunning.value = webServer?.isRunning == true
    }

    fun stopServer() {
        webServer?.stop()
        _isServerRunning.value = false
    }

    fun updateSettings(newSettings: AppSettings) {
        settingsManager.updateSettings(newSettings)
        showToast("Đã lưu cấu hình cài đặt!")
    }

    fun startBackgroundOptimization() {
        viewModelScope.launch(Dispatchers.IO) {
            showToast("🧹 Đang bắt đầu tối ưu hóa hệ thống ngầm...")
            optimizer.runBackgroundOptimization()
            refreshSystemMemory()
            showToast("✨ Tối ưu hóa bộ nhớ thành công!")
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
                listOf("mp4", "mkv", "avi", "mov", "ts").contains(ext) -> File(baseDir, "Video")
                listOf("mp3", "m4a", "flac", "wav").contains(ext) -> File(baseDir, "Nhạc")
                else -> baseDir
            }.also { if (!it.exists()) it.mkdirs() }
        } else {
            baseDir
        }

        DownloadService.startDownload(
            context = getApplication(),
            url = url,
            title = customTitle,
            targetDir = targetDir.absolutePath
        )
        showToast("🚀 Đã thêm vào Trình Tải Nền (${appSettings.value.maxDownloadThreads} luồng)!")
    }

    fun pauseDownload(itemId: Int) {
        DownloadService.pauseDownload(getApplication(), itemId)
        showToast("⏸️ Đã tạm dừng tiến trình tải")
    }

    fun resumeDownload(itemId: Int) {
        DownloadService.resumeDownload(getApplication(), itemId)
        showToast("▶️ Tiếp tục tải file từ điểm dừng...")
    }

    fun retryDownload(itemId: Int) {
        DownloadService.retryDownload(getApplication(), itemId)
        showToast("🔄 Đang thử tải lại...")
    }

    fun cancelDownload(itemId: Int) {
        DownloadService.cancelDownload(getApplication(), itemId)
        showToast("Đã hủy lượt tải")
    }

    fun playVideo(title: String, pathOrUrl: String) {
        _activeVideoToPlay.value = Pair(title, pathOrUrl)
    }

    fun dismissVideoPlayer() {
        _activeVideoToPlay.value = null
    }

    fun openInBrowser(url: String) {
        _browserTargetUrl.value = url
        selectFetcherSubTab(1)
        selectTab(2)
    }

    fun clearBrowserTargetUrl() {
        _browserTargetUrl.value = null
    }

    fun launchInstalledApp(packageName: String) {
        val success = appManager.launchApp(packageName)
        if (!success) {
            showToast("Không thể mở ứng dụng này")
        }
    }

    fun installApkFile(filePath: String) {
        val file = File(filePath)
        if (file.exists()) {
            appManager.installApk(file)
        } else {
            showToast("File APK không tồn tại trên bộ nhớ")
        }
    }

    fun boostRam() {
        viewModelScope.launch(Dispatchers.IO) {
            val freedMb = optimizer.releaseRam()
            refreshSystemMemory()
            showToast("⚡ Tăng tốc hoàn tất! Đã giải phóng ~$freedMb MB RAM!")
        }
    }

    fun cleanCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val freedMb = optimizer.cleanDeepCache()
            refreshSystemMemory()
            showToast("🧹 Dọn dẹp thành công! Đã xóa $freedMb MB cache hệ thống!")
        }
    }

    fun addClipboardText(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            dao.insertClipboard(ClipboardEntity(content = text, senderName = "TV App"))
            showToast("Đã lưu vào bộ nhớ tạm")
        }
    }

    fun deleteHubItem(id: Int) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteItemById(id)
            showToast("Đã xóa mục")
        }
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
                // Fetch the M3U content
                val urlObj = java.net.URL(m3uUrl)
                val connection = urlObj.openConnection()
                connection.connectTimeout = 5000
                connection.readTimeout = 5000
                val content = connection.getInputStream().bufferedReader(Charsets.UTF_8).use { it.readText() }

                if (content.isBlank()) {
                    showToast("❌ Không thể tải playlist IPTV từ URL này")
                    return@launch
                }

                val channels = parseM3uPlaylist(content)
                if (channels.isEmpty()) {
                    showToast("❌ Không tìm thấy kênh truyền hình hợp lệ")
                    return@launch
                }

                // Insert parsed channels
                channels.forEach { channel ->
                    dao.insertItem(channel)
                }

                showToast("📺 Đã nhập thành công ${channels.size} kênh IPTV!")
            } catch (e: Exception) {
                showToast("❌ Lỗi nhập IPTV: ${e.localizedMessage}")
            }
        }
    }

    private fun parseM3uPlaylist(m3uContent: String): List<HubItemEntity> {
        val list = mutableListOf<HubItemEntity>()
        val lines = m3uContent.lineSequence().map { it.trim() }.toList()

        var currentTitle = ""
        var currentGroup = "Kênh TV"
        var currentLogo = ""

        for (line in lines) {
            if (line.startsWith("#EXTINF:")) {
                // Parse channel info
                // Example: #EXTINF:-1 tvg-logo="https://..." group-title="VTV",VTV3 HD
                val commaIndex = line.lastIndexOf(',')
                currentTitle = if (commaIndex != -1) line.substring(commaIndex + 1).trim() else ""
                
                // Extract group-title
                val groupMatch = """group-title="([^"]+)"""".toRegex().find(line)
                currentGroup = groupMatch?.groupValues?.get(1) ?: "Truyền Hình"

                // Extract tvg-logo
                val logoMatch = """tvg-logo="([^"]+)"""".toRegex().find(line)
                currentLogo = logoMatch?.groupValues?.get(1) ?: ""
            } else if (line.startsWith("http://") || line.startsWith("https://") || line.contains(".m3u8")) {
                val cleanUrl = if (line.contains(" ")) line.substringBefore(" ") else line
                if (currentTitle.isNotEmpty() && (cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://"))) {
                    list.add(
                        HubItemEntity(
                            title = currentTitle,
                            type = "IPTV",
                            pathOrUrl = cleanUrl,
                            fileSize = 0L,
                            receivedSource = "IPTV|$currentGroup|$currentLogo",
                            status = "COMPLETED"
                        )
                    )
                }
                // Reset
                currentTitle = ""
                currentGroup = "Kênh TV"
                currentLogo = ""
            }
        }
        return list
    }

    fun runDiskAnalysis() {
        viewModelScope.launch {
            _diskAnalysis.value = _diskAnalysis.value.copy(isScanning = true)
            val result = diskAnalyzer.analyzeDisk()
            _diskAnalysis.value = result
            showToast("🔍 Phân tích bộ nhớ hoàn tất! Phát hiện ${formatFileSize(result.totalJunkBytes)} file rác.")
        }
    }

    fun clearTvJunk() {
        viewModelScope.launch {
            val freedBytes = diskAnalyzer.clearJunkFiles()
            _diskAnalysis.value = _diskAnalysis.value.copy(
                totalJunkBytes = 0L,
                totalJunkFiles = 0,
                categories = emptyList(),
                isCleaned = true
            )
            refreshSystemMemory()
            showToast("✨ Đã dọn dẹp ${formatFileSize(freedBytes)} rác hệ thống và cache TV!")
        }
    }

    fun connectNetworkShare(config: NetworkShareConfig, targetPath: String = "") {
        viewModelScope.launch {
            _isNetworkLoading.value = true
            _currentConnectedShare.value = config
            val res = networkShareManager.listFtpFiles(config, targetPath)
            _isNetworkLoading.value = false
            res.onSuccess { files ->
                _activeShareFiles.value = files
                showToast("📡 Đã kết nối ổ mạng: ${config.name} (${files.size} mục)")
            }.onFailure { err ->
                _activeShareFiles.value = emptyList()
                showToast("❌ Lỗi kết nối ổ mạng: ${err.message}")
            }
        }
    }

    fun streamNetworkMedia(config: NetworkShareConfig, item: NetworkFileItem) {
        viewModelScope.launch {
            showToast("🎬 Đang chuẩn bị phát mạng: ${item.name}...")
            val cacheDir = getApplication<Application>().cacheDir
            val res = networkShareManager.prepareMediaForStreaming(config, item, cacheDir)
            res.onSuccess { localPath ->
                playVideo(item.name, localPath)
            }.onFailure { err ->
                showToast("❌ Lỗi tải luồng media từ mạng: ${err.message}")
            }
        }
    }

    fun disconnectNetworkShare() {
        _currentConnectedShare.value = null
        _activeShareFiles.value = emptyList()
        showToast("Đã ngắt kết nối ổ mạng.")
    }

    fun addNetworkShare(config: NetworkShareConfig) {
        _networkShares.value = _networkShares.value + config
        showToast("Đã lưu kết nối mạng mới: ${config.name}")
    }

    override fun onCleared() {
        super.onCleared()
        stopServer()
    }
}
