package com.example.data

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.Environment
import com.example.R
import com.example.data.model.AppSettings
import com.example.network.NetworkShareConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale

class AppSettingsManager(private val context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("hubit_preferences", Context.MODE_PRIVATE)

    private val _settings = MutableStateFlow(loadSettings())
    val settings = _settings.asStateFlow()

    private fun loadSettings(): AppSettings {
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val defaultPath = File(baseDir, "Hubit").absolutePath
        val defaultStorageLabel = "${context.getString(R.string.settings_storage_internal_hubit)} (/Download/Hubit)"
        return AppSettings(
            storageLocationName = prefs.getString("storage_name", defaultStorageLabel) ?: defaultStorageLabel,
            customStoragePath = prefs.getString("custom_storage_path", defaultPath) ?: defaultPath,
            autoCategorizeDownloads = prefs.getBoolean("auto_categorize", true),
            autoOptimizeEnabled = prefs.getBoolean("auto_optimize_enabled", true),
            autoOptimizeSchedule = prefs.getString("auto_optimize_schedule", "STARTUP") ?: "STARTUP",
            autoCleanApkAfterInstall = prefs.getBoolean("auto_clean_apk", true),
            autoCleanCacheOnExit = prefs.getBoolean("auto_clean_cache_exit", true),
            webServerPort = prefs.getInt("web_server_port", 8080),
            autoStartWebServer = prefs.getBoolean("auto_start_web_server", true),
            maxDownloadThreads = prefs.getInt("max_download_threads", 4),
            defaultViewMode = prefs.getString("default_view_mode", "GRID") ?: "GRID",
            bridgePinEnabled = prefs.getBoolean("bridge_pin_enabled", false),
            bridgePin = prefs.getString("bridge_pin", "") ?: "",
            lastOptimizedAt = prefs.getLong("last_optimized_at", 0L),
            appLanguage = prefs.getString(KEY_APP_LANGUAGE, "SYSTEM") ?: "SYSTEM",
            adBlockerEnabled = prefs.getBoolean("ad_blocker_enabled", true)
        )
    }

    @Synchronized
    fun updateSettings(transform: (AppSettings) -> AppSettings): AppSettings {
        val updated = transform(_settings.value)
        updateSettings(updated)
        return updated
    }

    @Synchronized
    fun updateSettings(newSettings: AppSettings) {
        prefs.edit()
            .putString("storage_name", newSettings.storageLocationName)
            .putString("custom_storage_path", newSettings.customStoragePath)
            .putBoolean("auto_categorize", newSettings.autoCategorizeDownloads)
            .putBoolean("auto_optimize_enabled", newSettings.autoOptimizeEnabled)
            .putString("auto_optimize_schedule", newSettings.autoOptimizeSchedule)
            .putBoolean("auto_clean_apk", newSettings.autoCleanApkAfterInstall)
            .putBoolean("auto_clean_cache_exit", newSettings.autoCleanCacheOnExit)
            .putInt("web_server_port", newSettings.webServerPort)
            .putBoolean("auto_start_web_server", newSettings.autoStartWebServer)
            .putInt("max_download_threads", newSettings.maxDownloadThreads)
            .putString("default_view_mode", newSettings.defaultViewMode)
            .putBoolean("bridge_pin_enabled", newSettings.bridgePinEnabled)
            .putString("bridge_pin", newSettings.bridgePin)
            .putLong("last_optimized_at", newSettings.lastOptimizedAt)
            .putString(KEY_APP_LANGUAGE, newSettings.appLanguage)
            .putBoolean("ad_blocker_enabled", newSettings.adBlockerEnabled)
            .apply()

        _settings.value = newSettings
    }

    fun loadNetworkShares(): List<NetworkShareConfig> {
        val raw = prefs.getString(KEY_NETWORK_SHARES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val host = obj.optString("host").trim()
                    val name = obj.optString("name").trim()
                    if (host.isEmpty() || name.isEmpty()) continue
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
        }.getOrDefault(emptyList())
    }

    fun saveNetworkShares(shares: List<NetworkShareConfig>) {
        val array = JSONArray()
        shares.forEach { share ->
            array.put(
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
        prefs.edit().putString(KEY_NETWORK_SHARES, array.toString()).apply()
    }

    fun loadFavoriteChannels(): Set<String> {
        return prefs.getStringSet(KEY_FAVORITE_CHANNELS, emptySet())?.toSet() ?: emptySet()
    }

    fun saveFavoriteChannels(urls: Set<String>) {
        prefs.edit().putStringSet(KEY_FAVORITE_CHANNELS, urls.toSet()).apply()
    }

    fun getPlaybackPosition(mediaKey: String): Long {
        if (mediaKey.isBlank()) return 0L
        val raw = prefs.getString(KEY_PLAYBACK_POSITIONS, null) ?: return 0L
        return runCatching {
            val root = JSONObject(raw)
            val entry = root.optJSONObject(mediaKey) ?: return@runCatching 0L
            entry.optLong("pos", 0L).coerceAtLeast(0L)
        }.getOrDefault(0L)
    }

    fun savePlaybackPosition(mediaKey: String, positionMs: Long, durationMs: Long) {
        if (mediaKey.isBlank() || durationMs <= 0L) return
        if (positionMs < 5_000L || positionMs >= durationMs - 10_000L) {
            clearPlaybackPosition(mediaKey)
            return
        }
        val root = runCatching {
            val raw = prefs.getString(KEY_PLAYBACK_POSITIONS, null)
            if (raw.isNullOrBlank()) JSONObject() else JSONObject(raw)
        }.getOrDefault(JSONObject())

        root.put(
            mediaKey,
            JSONObject()
                .put("pos", positionMs)
                .put("ts", System.currentTimeMillis())
        )

        // Cap stored entries at 100, pruning oldest timestamps
        if (root.length() > MAX_PLAYBACK_ENTRIES) {
            val entries = mutableListOf<Pair<String, Long>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val ts = root.optJSONObject(key)?.optLong("ts", 0L) ?: 0L
                entries.add(key to ts)
            }
            entries.sortBy { it.second }
            val toRemove = entries.size - MAX_PLAYBACK_ENTRIES
            for (i in 0 until toRemove) {
                root.remove(entries[i].first)
            }
        }

        prefs.edit().putString(KEY_PLAYBACK_POSITIONS, root.toString()).apply()
    }

    fun clearPlaybackPosition(mediaKey: String) {
        if (mediaKey.isBlank()) return
        val raw = prefs.getString(KEY_PLAYBACK_POSITIONS, null) ?: return
        runCatching {
            val root = JSONObject(raw)
            if (root.has(mediaKey)) {
                root.remove(mediaKey)
                prefs.edit().putString(KEY_PLAYBACK_POSITIONS, root.toString()).apply()
            }
        }
    }

    fun getDownloadDirectory(): File {
        val path = _settings.value.customStoragePath
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val dir = if (path.isNotBlank()) File(path) else File(baseDir, "Hubit")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    companion object {
        const val PREFS_NAME = "hubit_preferences"
        const val KEY_APP_LANGUAGE = "app_language"
        private const val KEY_NETWORK_SHARES = "network_shares_json"
        private const val KEY_FAVORITE_CHANNELS = "iptv_favorite_channels"
        private const val KEY_PLAYBACK_POSITIONS = "playback_positions_json"
        private const val MAX_PLAYBACK_ENTRIES = 100

        val SUPPORTED_LANGUAGES: List<Pair<String, String>> = listOf(
            "en" to "English",
            "vi" to "Tiếng Việt",
            "es" to "Español",
            "pt" to "Português",
            "fr" to "Français",
            "de" to "Deutsch",
            "it" to "Italiano",
            "ru" to "Русский",
            "ja" to "日本語",
            "ko" to "한국어",
            "zh" to "简体中文",
            "ar" to "العربية",
            "hi" to "हिन्दी",
            "id" to "Bahasa Indonesia",
            "th" to "ไทย",
            "tr" to "Türkçe",
            "pl" to "Polski",
            "nl" to "Nederlands",
            "uk" to "Українська",
            "ms" to "Bahasa Melayu",
            "ro" to "Română"
        )

        private val SUPPORTED_LANGUAGE_CODES = SUPPORTED_LANGUAGES.map { it.first }.toSet()

        fun normalizeLanguageCode(raw: String?): String? {
            val trimmed = raw?.trim().orEmpty()
            if (trimmed.equals("system", ignoreCase = true)) return "SYSTEM"
            val lower = trimmed.lowercase()
            return if (lower in SUPPORTED_LANGUAGE_CODES) lower else null
        }

        fun wrapContextWithLocale(base: Context): Context {
            val prefs = base.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val lang = prefs.getString(KEY_APP_LANGUAGE, "SYSTEM") ?: "SYSTEM"
            if (lang.isBlank() || lang.equals("SYSTEM", ignoreCase = true)) {
                return base
            }
            val locale = Locale.forLanguageTag(lang)
            val config = Configuration(base.resources.configuration)
            config.setLocale(locale)
            config.setLayoutDirection(locale)
            return base.createConfigurationContext(config)
        }
    }
}
