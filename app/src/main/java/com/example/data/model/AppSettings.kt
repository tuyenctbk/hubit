package com.example.data.model

data class AppSettings(
    val storageLocationName: String = "Internal Storage (/Download/Hubit)",
    val customStoragePath: String = "",
    val autoCategorizeDownloads: Boolean = true,
    val autoOptimizeEnabled: Boolean = true,
    val autoOptimizeSchedule: String = "STARTUP", // STARTUP, HOURS_6, HOURS_12, DAILY, RAM_85
    val autoCleanApkAfterInstall: Boolean = true,
    val autoCleanCacheOnExit: Boolean = true,
    val webServerPort: Int = 8080,
    val autoStartWebServer: Boolean = true,
    val maxDownloadThreads: Int = 4,
    val defaultViewMode: String = "GRID", // GRID or LIST for TV File Browser
    val bridgePinEnabled: Boolean = false,
    val bridgePin: String = "",
    val lastOptimizedAt: Long = 0L,
    val appLanguage: String = "SYSTEM", // SYSTEM, en, vi
    val adBlockerEnabled: Boolean = true
)
