package com.example.data

import com.example.data.model.AppSettings
import com.example.network.NetworkShareConfig
import org.json.JSONArray
import org.json.JSONObject

data class IptvBackupItem(
    val title: String,
    val url: String,
    val isFavorite: Boolean = false,
    val group: String = "",
    val logo: String = ""
)

data class BookmarkBackupItem(
    val title: String,
    val url: String
)

data class BackupPayload(
    val version: Int = CURRENT_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val settings: AppSettings? = null,
    val networkShares: List<NetworkShareConfig> = emptyList(),
    val iptvChannels: List<IptvBackupItem> = emptyList(),
    val bookmarks: List<BookmarkBackupItem> = emptyList()
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

object BackupManager {

    fun encode(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("version", payload.version)
        root.put("exportedAt", payload.exportedAt)

        payload.settings?.let { s ->
            root.put(
                "settings",
                JSONObject()
                    .put("autoCategorizeDownloads", s.autoCategorizeDownloads)
                    .put("autoOptimizeEnabled", s.autoOptimizeEnabled)
                    .put("autoOptimizeSchedule", s.autoOptimizeSchedule)
                    .put("autoCleanApkAfterInstall", s.autoCleanApkAfterInstall)
                    .put("autoCleanCacheOnExit", s.autoCleanCacheOnExit)
                    .put("webServerPort", s.webServerPort)
                    .put("autoStartWebServer", s.autoStartWebServer)
                    .put("maxDownloadThreads", s.maxDownloadThreads)
                    .put("defaultViewMode", s.defaultViewMode)
                    .put("bridgePinEnabled", s.bridgePinEnabled)
                    .put("bridgePin", s.bridgePin)
                    .put("appLanguage", s.appLanguage)
                    .put("adBlockerEnabled", s.adBlockerEnabled)
            )
        }

        val sharesArray = JSONArray()
        payload.networkShares.forEach { share ->
            sharesArray.put(
                JSONObject()
                    .put("id", share.id)
                    .put("name", share.name)
                    .put("protocol", share.protocol)
                    .put("host", share.host)
                    .put("port", share.port)
                    .put("username", share.username)
                    .put("password", share.password)
                    .put("basePath", share.basePath)
            )
        }
        root.put("networkShares", sharesArray)

        val iptvArray = JSONArray()
        payload.iptvChannels.forEach { ch ->
            iptvArray.put(
                JSONObject()
                    .put("title", ch.title)
                    .put("url", ch.url)
                    .put("isFavorite", ch.isFavorite)
                    .put("group", ch.group)
                    .put("logo", ch.logo)
            )
        }
        root.put("iptvChannels", iptvArray)

        val bookmarksArray = JSONArray()
        payload.bookmarks.forEach { bm ->
            bookmarksArray.put(
                JSONObject()
                    .put("title", bm.title)
                    .put("url", bm.url)
            )
        }
        root.put("bookmarks", bookmarksArray)

        return root.toString(2)
    }

    fun decode(rawJson: String, currentSettings: AppSettings): Result<BackupPayload> = runCatching {
        val root = JSONObject(rawJson)
        val version = root.optInt("version", 1)
        val exportedAt = root.optLong("exportedAt", System.currentTimeMillis())

        val decodedSettings = root.optJSONObject("settings")?.let { s ->
            val port = s.optInt("webServerPort", currentSettings.webServerPort)
                .takeIf { it in 1024..65535 } ?: currentSettings.webServerPort
            val threads = s.optInt("maxDownloadThreads", currentSettings.maxDownloadThreads)
                .coerceIn(2, 16)
            val pin = s.optString("bridgePin", currentSettings.bridgePin)
                .filter { it.isDigit() }
                .take(4)
            val viewMode = s.optString("defaultViewMode", currentSettings.defaultViewMode)
                .uppercase()
                .takeIf { it == "GRID" || it == "LIST" } ?: currentSettings.defaultViewMode
            val schedule = s.optString("autoOptimizeSchedule", currentSettings.autoOptimizeSchedule)
                .takeIf { it in setOf("STARTUP", "HOURS_6", "HOURS_12", "DAILY", "RAM_85") }
                ?: currentSettings.autoOptimizeSchedule
            val language = AppSettingsManager.normalizeLanguageCode(
                s.optString("appLanguage", currentSettings.appLanguage)
            ) ?: currentSettings.appLanguage

            currentSettings.copy(
                autoCategorizeDownloads = s.optBoolean("autoCategorizeDownloads", currentSettings.autoCategorizeDownloads),
                autoOptimizeEnabled = s.optBoolean("autoOptimizeEnabled", currentSettings.autoOptimizeEnabled),
                autoOptimizeSchedule = schedule,
                autoCleanApkAfterInstall = s.optBoolean("autoCleanApkAfterInstall", currentSettings.autoCleanApkAfterInstall),
                autoCleanCacheOnExit = s.optBoolean("autoCleanCacheOnExit", currentSettings.autoCleanCacheOnExit),
                webServerPort = port,
                autoStartWebServer = s.optBoolean("autoStartWebServer", currentSettings.autoStartWebServer),
                maxDownloadThreads = threads,
                defaultViewMode = viewMode,
                bridgePinEnabled = s.optBoolean("bridgePinEnabled", currentSettings.bridgePinEnabled),
                bridgePin = pin,
                appLanguage = language,
                adBlockerEnabled = s.optBoolean("adBlockerEnabled", currentSettings.adBlockerEnabled)
            )
        }

        val shares = buildList {
            val arr = root.optJSONArray("networkShares") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim()
                val host = obj.optString("host").trim()
                if (name.isEmpty() || host.isEmpty()) continue
                add(
                    NetworkShareConfig(
                        id = obj.optString("id").ifBlank { java.util.UUID.randomUUID().toString() },
                        name = name,
                        protocol = obj.optString("protocol", "FTP").ifBlank { "FTP" },
                        host = host,
                        port = obj.optInt("port", 21).takeIf { it in 1..65535 } ?: 21,
                        username = obj.optString("username", ""),
                        password = obj.optString("password", ""),
                        basePath = obj.optString("basePath", "/").ifBlank { "/" }
                    )
                )
            }
        }

        val channels = buildList {
            val arr = root.optJSONArray("iptvChannels") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("url").trim()
                if (url.isEmpty()) continue
                val title = obj.optString("title").trim().ifBlank { url }
                add(
                    IptvBackupItem(
                        title = title,
                        url = url,
                        isFavorite = obj.optBoolean("isFavorite", false),
                        group = obj.optString("group", "").replace("|", "/").trim(),
                        logo = obj.optString("logo", "").trim()
                    )
                )
            }
        }

        val bookmarks = buildList {
            val arr = root.optJSONArray("bookmarks") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val url = obj.optString("url").trim()
                if (url.isEmpty()) continue
                val title = obj.optString("title").trim().ifBlank { url }
                add(BookmarkBackupItem(title = title, url = url))
            }
        }

        BackupPayload(
            version = version,
            exportedAt = exportedAt,
            settings = decodedSettings,
            networkShares = shares,
            iptvChannels = channels,
            bookmarks = bookmarks
        )
    }
}
