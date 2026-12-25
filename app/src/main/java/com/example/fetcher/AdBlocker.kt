package com.example.fetcher

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

object AdBlocker {
    private val adDomains = setOf(
        "doubleclick.net",
        "googleadservices.com",
        "googlesyndication.com",
        "adservice.google.com",
        "pagead2.googlesyndication.com",
        "googletagmanager.com",
        "google-analytics.com",
        "analytics.google.com",
        "popads.net",
        "popcash.net",
        "propellerads.com",
        "adsterra.com",
        "exoclick.com",
        "exosrv.com",
        "juicyads.com",
        "adnxs.com",
        "criteo.com",
        "criteo.net",
        "adform.net",
        "taboola.com",
        "outbrain.com",
        "mgid.com",
        "revcontent.com",
        "pubmatic.com",
        "rubiconproject.com",
        "openx.net",
        "casalemedia.com",
        "smartadserver.com",
        "media.net",
        "advertising.com",
        "admob.com",
        "applovin.com",
        "unityads.unity3d.com",
        "vungle.com",
        "inmobi.com",
        "moatads.com",
        "scorecardresearch.com",
        "quantserve.com",
        "serving-sys.com",
        "trafficjunky.net",
        "trafficstars.com",
        "hilltopads.net",
        "clickadu.com",
        "onclickads.net",
        "zedo.com",
        "adroll.com",
        "amazon-adsystem.com",
        "hotjar.com",
        "connect.facebook.net",
        "ads-twitter.com"
    )

    private val adPathHints = listOf(
        "/ads/", "/adserver", "/popunder", "/popup/", "/pagead/", "/doubleclick/"
    )

    fun isAdUrl(url: String): Boolean {
        if (url.isBlank()) return false
        val lower = url.lowercase()
        val host = runCatching { Uri.parse(lower).host }.getOrNull().orEmpty()
        if (host.isNotEmpty() && adDomains.any { domain ->
                host == domain || host.endsWith(".$domain")
            }
        ) {
            return true
        }
        return adPathHints.any { lower.contains(it) }
    }

    fun createEmptyResponse(): WebResourceResponse {
        return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
    }

    data class SniffedMediaLink(
        val url: String,
        val typeLabel: String,
        val isPlayable: Boolean
    )

    fun isPlayableMediaUrl(url: String): Boolean {
        if (url.isBlank()) return false
        val path = runCatching { Uri.parse(url).path?.lowercase() }.getOrNull()
            ?: url.substringBefore("?").substringBefore("#").lowercase()
        return path.endsWith(".m3u8") ||
            url.lowercase().contains(".m3u8?") ||
            listOf(".mp4", ".mkv", ".webm", ".mov", ".avi", ".ts", ".mp3", ".m4a", ".flac", ".wav", ".aac")
                .any { path.endsWith(it) }
    }

    fun sniffMediaLink(url: String): SniffedMediaLink? {
        val label = sniffMediaOrApkLink(url) ?: return null
        return SniffedMediaLink(
            url = url,
            typeLabel = label,
            isPlayable = isPlayableMediaUrl(url)
        )
    }

    fun sniffMediaOrApkLink(url: String): String? {
        if (url.isBlank()) return null
        val path = runCatching { Uri.parse(url).path?.lowercase() }.getOrNull()
            ?: url.substringBefore("?").substringBefore("#").lowercase()
        return when {
            path.endsWith(".m3u8") || url.lowercase().contains(".m3u8?") -> "HLS Stream (M3U8)"
            path.endsWith(".mp4") -> "Video MP4"
            path.endsWith(".mkv") -> "Video MKV"
            path.endsWith(".webm") -> "Video WebM"
            path.endsWith(".mov") -> "Video MOV"
            path.endsWith(".avi") -> "Video AVI"
            path.endsWith(".ts") -> "Video TS"
            path.endsWith(".mp3") -> "Audio MP3"
            path.endsWith(".m4a") -> "Audio M4A"
            path.endsWith(".flac") -> "Audio FLAC"
            path.endsWith(".wav") -> "Audio WAV"
            path.endsWith(".aac") -> "Audio AAC"
            path.endsWith(".apk") -> "APK Installer"
            path.endsWith(".xapk") -> "XAPK Bundle"
            path.endsWith(".apkm") -> "APKM Bundle"
            path.endsWith(".zip") || path.endsWith(".rar") || path.endsWith(".7z") -> "Archive"
            path.endsWith(".pdf") -> "PDF Document"
            else -> null
        }
    }
}
