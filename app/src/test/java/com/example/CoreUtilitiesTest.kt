package com.example

import com.example.data.BackupManager
import com.example.data.BackupPayload
import com.example.data.BookmarkBackupItem
import com.example.data.IptvBackupItem
import com.example.data.db.HubItemEntity
import com.example.data.model.AppSettings
import com.example.fetcher.AdBlocker
import com.example.fetcher.MultiThreadDownloader
import com.example.hub.M3uParser
import com.example.hub.formatTime
import com.example.network.NetworkShareConfig
import com.example.optimizer.SystemOptimizer
import com.example.ui.screens.FileItem
import com.example.ui.screens.FileSortOption
import com.example.ui.screens.sortFileItems
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CoreUtilitiesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `backup encode and decode round trip preserves data`() {
        val original = BackupPayload(
            version = BackupPayload.CURRENT_VERSION,
            exportedAt = 1700000000000L,
            settings = AppSettings(
                autoCategorizeDownloads = false,
                autoOptimizeEnabled = true,
                autoOptimizeSchedule = "DAILY",
                autoCleanApkAfterInstall = false,
                autoCleanCacheOnExit = true,
                webServerPort = 9090,
                autoStartWebServer = false,
                maxDownloadThreads = 8,
                defaultViewMode = "LIST",
                bridgePinEnabled = true,
                bridgePin = "4821",
                appLanguage = "vi",
                adBlockerEnabled = false
            ),
            networkShares = listOf(
                NetworkShareConfig(
                    id = "share-1",
                    name = "Home NAS",
                    protocol = "FTP",
                    host = "192.168.1.50",
                    port = 2121,
                    username = "tv",
                    password = "secret",
                    basePath = "/media"
                )
            ),
            iptvChannels = listOf(
                IptvBackupItem(title = "News HD", url = "https://example.com/news.m3u8", isFavorite = true),
                IptvBackupItem(title = "Sports", url = "https://example.com/sports.m3u8", isFavorite = false)
            ),
            bookmarks = listOf(
                BookmarkBackupItem(title = "Example", url = "https://example.com")
            )
        )

        val encoded = BackupManager.encode(original)
        val decodedResult = BackupManager.decode(encoded, AppSettings())

        assertTrue(decodedResult.isSuccess)
        val decoded = decodedResult.getOrThrow()
        assertEquals(original.version, decoded.version)
        assertEquals(original.exportedAt, decoded.exportedAt)

        val settings = decoded.settings
        assertNotNull(settings)
        assertEquals(false, settings!!.autoCategorizeDownloads)
        assertEquals("DAILY", settings.autoOptimizeSchedule)
        assertEquals(false, settings.autoCleanApkAfterInstall)
        assertEquals(9090, settings.webServerPort)
        assertEquals(false, settings.autoStartWebServer)
        assertEquals(8, settings.maxDownloadThreads)
        assertEquals("LIST", settings.defaultViewMode)
        assertEquals(true, settings.bridgePinEnabled)
        assertEquals("4821", settings.bridgePin)
        assertEquals("vi", settings.appLanguage)
        assertEquals(false, settings.adBlockerEnabled)

        assertEquals(1, decoded.networkShares.size)
        assertEquals("Home NAS", decoded.networkShares.first().name)
        assertEquals(2121, decoded.networkShares.first().port)
        assertEquals("/media", decoded.networkShares.first().basePath)

        assertEquals(2, decoded.iptvChannels.size)
        assertTrue(decoded.iptvChannels[0].isFavorite)
        assertFalse(decoded.iptvChannels[1].isFavorite)

        assertEquals(1, decoded.bookmarks.size)
        assertEquals("https://example.com", decoded.bookmarks[0].url)
    }

    @Test
    fun `backup decode rejects invalid json`() {
        val result = BackupManager.decode("{ not valid json", AppSettings())
        assertTrue(result.isFailure)
    }

    @Test
    fun `backup decode sanitizes out of range port and thread count`() {
        val baseline = AppSettings(webServerPort = 8080, maxDownloadThreads = 4, bridgePin = "1234")
        val rawJson = """
            {
              "version": 1,
              "settings": {
                "webServerPort": 80,
                "maxDownloadThreads": 99,
                "bridgePin": "12ab3456",
                "defaultViewMode": "UNKNOWN",
                "autoOptimizeSchedule": "INVALID",
                "appLanguage": "zz"
              }
            }
        """.trimIndent()

        val decoded = BackupManager.decode(rawJson, baseline).getOrThrow()
        val settings = decoded.settings!!
        assertEquals(8080, settings.webServerPort)
        assertEquals(16, settings.maxDownloadThreads)
        assertEquals("1234", settings.bridgePin)
        assertEquals("GRID", settings.defaultViewMode)
        assertEquals("STARTUP", settings.autoOptimizeSchedule)
        assertEquals("SYSTEM", settings.appLanguage)
        assertTrue(settings.adBlockerEnabled)
    }

    @Test
    fun `formatTime formats short durations, hour plus durations, and negative values`() {
        assertEquals("00:00", formatTime(-5_000L))
        assertEquals("00:00", formatTime(0L))
        assertEquals("00:09", formatTime(9_900L))
        assertEquals("05:30", formatTime((5 * 60 + 30) * 1000L))
        assertEquals("59:59", formatTime((59 * 60 + 59) * 1000L))
        assertEquals("01:00:00", formatTime(3600 * 1000L))
        assertEquals("02:15:08", formatTime((2 * 3600 + 15 * 60 + 8) * 1000L))
    }

    @Test
    fun `isPartialChunkFile detects temp and numbered part files only`() {
        val partPlain = tempFolder.newFile("movie.mp4.part")
        val partZero = tempFolder.newFile("movie.mp4.part0")
        val partTwelve = tempFolder.newFile("movie.mp4.part12")
        val tmpFile = tempFolder.newFile("cache.tmp")
        val dlFile = tempFolder.newFile("archive.zip.download")
        val normalVideo = tempFolder.newFile("movie.mp4")
        val normalDir = tempFolder.newFolder("temp.part")

        assertTrue(SystemOptimizer.isPartialChunkFile(partPlain))
        assertTrue(SystemOptimizer.isPartialChunkFile(partZero))
        assertTrue(SystemOptimizer.isPartialChunkFile(partTwelve))
        assertTrue(SystemOptimizer.isPartialChunkFile(tmpFile))
        assertTrue(SystemOptimizer.isPartialChunkFile(dlFile))
        assertFalse(SystemOptimizer.isPartialChunkFile(normalVideo))
        assertFalse(SystemOptimizer.isPartialChunkFile(normalDir))
    }

    @Test
    fun `isProtectedCacheFile protects fresh cache and active stream buffers`() {
        val nowMs = 1_700_000_000_000L

        val freshRegular = tempFolder.newFile("thumb_fresh.jpg").apply {
            setLastModified(nowMs - 5 * 60 * 1000L) // 5 min old (< 10 min)
        }
        val staleRegular = tempFolder.newFile("thumb_stale.jpg").apply {
            setLastModified(nowMs - 15 * 60 * 1000L) // 15 min old (>= 10 min)
        }
        val activeStream = tempFolder.newFile("stream_123_movie.mp4").apply {
            setLastModified(nowMs - 20 * 60 * 1000L) // 20 min old (< 30 min)
        }
        val staleStream = tempFolder.newFile("stream_123_old.mp4").apply {
            setLastModified(nowMs - 40 * 60 * 1000L) // 40 min old (>= 30 min)
        }

        assertTrue(SystemOptimizer.isProtectedCacheFile(freshRegular, nowMs))
        assertFalse(SystemOptimizer.isProtectedCacheFile(staleRegular, nowMs))
        assertTrue(SystemOptimizer.isProtectedCacheFile(activeStream, nowMs))
        assertFalse(SystemOptimizer.isProtectedCacheFile(staleStream, nowMs))
    }

    @Test
    fun `M3uParser parses groups, BOM, EXTGRP, logos, and deduplicates URLs`() {
        val m3u = """
            ${"\uFEFF"}#EXTM3U
            #EXTINF:-1 group-title="News" tvg-logo="https://img.example/n.png",World News HD
            https://stream.example/news.m3u8
            #EXTINF:-1,Sports One
            #EXTGRP:Sports
            https://stream.example/sports.m3u8 token=ignored
            #EXTINF:-1 group-title="Dup",World News Duplicate
            https://stream.example/news.m3u8
            #EXTINF:-1,Default Channel
            http://stream.example/default.ts
            #EXTINF:-1,
            https://stream.example/untitled.m3u8
        """.trimIndent()

        val channels = M3uParser.parse(m3u, defaultGroup = "General")
        assertEquals(3, channels.size)

        assertEquals("World News HD", channels[0].title)
        assertEquals("https://stream.example/news.m3u8", channels[0].pathOrUrl)
        assertEquals("IPTV|News|https://img.example/n.png", channels[0].receivedSource)

        assertEquals("Sports One", channels[1].title)
        assertEquals("https://stream.example/sports.m3u8", channels[1].pathOrUrl)
        assertEquals("IPTV|Sports|", channels[1].receivedSource)

        assertEquals("Default Channel", channels[2].title)
        assertEquals("IPTV|General|", channels[2].receivedSource)
    }

    @Test
    fun `Content-Disposition and download filename resolution handles RFC5987, quotes, and URL fallbacks`() {
        assertEquals(
            "My Video 4K.mp4",
            MultiThreadDownloader.parseContentDispositionFilename(
                """attachment; filename="fallback.mp4"; filename*=UTF-8''My%20Video%204K.mp4"""
            )
        )
        assertEquals(
            "installer.apk",
            MultiThreadDownloader.parseContentDispositionFilename("""attachment; filename="installer.apk"""")
        )
        assertEquals(
            "archive.zip",
            MultiThreadDownloader.parseContentDispositionFilename("inline; filename=archive.zip")
        )
        assertEquals(
            "evil.apk",
            MultiThreadDownloader.parseContentDispositionFilename("""attachment; filename="../../evil.apk"""")
        )
        assertEquals(
            "custom_name.mkv",
            MultiThreadDownloader.resolveDownloadFilename(
                url = "https://example.com/file?id=99",
                customTitle = "custom:name.mkv",
                contentDisposition = """attachment; filename="ignored.mp4""""
            )
        )
        assertEquals(
            "server_file.pdf",
            MultiThreadDownloader.resolveDownloadFilename(
                url = "https://example.com/download?id=42",
                contentDisposition = """attachment; filename="server_file.pdf""""
            )
        )
        assertEquals(
            "clip 1.mp4",
            MultiThreadDownloader.resolveDownloadFilename(
                url = "https://example.com/media/clip%201.mp4?token=abc"
            )
        )
        assertEquals(
            "download_12345",
            MultiThreadDownloader.resolveDownloadFilename(
                url = "https://example.com/",
                fallbackTimestamp = 12345L
            )
        )
    }

    @Test
    fun `M3uParser export round trips channels with groups and logos`() {
        val original = listOf(
            HubItemEntity(
                id = 1,
                title = "News \"HD\"\nLive",
                type = "IPTV",
                pathOrUrl = "https://stream.example/news.m3u8",
                fileSize = 0L,
                receivedSource = "IPTV|News|https://img.example/news.png"
            ),
            HubItemEntity(
                id = 2,
                title = "Music Radio",
                type = "IPTV",
                pathOrUrl = "http://stream.example/music.mp3",
                fileSize = 0L,
                receivedSource = "IPTV|Music|"
            )
        )

        val exported = M3uParser.export(original)
        assertTrue(exported.startsWith("#EXTM3U"))
        assertTrue(exported.contains("""group-title="News""""))
        assertTrue(exported.contains("""tvg-logo="https://img.example/news.png""""))

        val reparsed = M3uParser.parse(exported, defaultGroup = "General")
        assertEquals(2, reparsed.size)
        assertEquals("News \"HD\" Live", reparsed[0].title)
        assertEquals("https://stream.example/news.m3u8", reparsed[0].pathOrUrl)
        assertEquals("IPTV|News|https://img.example/news.png", reparsed[0].receivedSource)
        assertEquals("Music Radio", reparsed[1].title)
        assertEquals("IPTV|Music|", reparsed[1].receivedSource)
    }

    @Test
    fun `AdBlocker detects ads, playable streams, and sniffed links accurately`() {
        assertTrue(AdBlocker.isAdUrl("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"))
        assertTrue(AdBlocker.isAdUrl("https://cdn.example.com/ads/banner.js"))
        assertFalse(AdBlocker.isAdUrl("https://archive.org/download/movie.mp4"))

        assertTrue(AdBlocker.isPlayableMediaUrl("https://live.example.com/master.m3u8?token=abc"))
        assertTrue(AdBlocker.isPlayableMediaUrl("https://cdn.example.com/track.mp3"))
        assertFalse(AdBlocker.isPlayableMediaUrl("https://cdn.example.com/app.apk"))
        assertFalse(AdBlocker.isPlayableMediaUrl("https://example.com/index.html"))

        val stream = AdBlocker.sniffMediaLink("https://live.example.com/playlist.m3u8?hd=1")
        assertNotNull(stream)
        assertEquals("HLS Stream (M3U8)", stream!!.typeLabel)
        assertTrue(stream.isPlayable)

        val apk = AdBlocker.sniffMediaLink("https://cdn.example.com/releases/hubit.apk?v=2")
        assertNotNull(apk)
        assertEquals("APK Installer", apk!!.typeLabel)
        assertFalse(apk.isPlayable)

        assertNull(AdBlocker.sniffMediaLink("https://example.com/article.html"))
        assertNull(AdBlocker.sniffMediaLink(""))
    }

    @Test
    fun `sortFileItems places directories first and sorts by name, date, and size`() {
        val dirZ = FileItem(File("/tmp/z_dir"), "z_dir", true, 0L, 100L, "")
        val dirA = FileItem(File("/tmp/A_dir"), "A_dir", true, 0L, 500L, "")
        val fileSmallOld = FileItem(File("/tmp/alpha.mp4"), "alpha.mp4", false, 100L, 200L, "mp4")
        val fileLargeNew = FileItem(File("/tmp/beta.mkv"), "beta.mkv", false, 5_000L, 900L, "mkv")
        val input = listOf(fileSmallOld, dirZ, fileLargeNew, dirA)

        assertEquals(
            listOf("A_dir", "z_dir", "alpha.mp4", "beta.mkv"),
            sortFileItems(input, FileSortOption.NAME_ASC).map { it.name }
        )
        assertEquals(
            listOf("z_dir", "A_dir", "beta.mkv", "alpha.mp4"),
            sortFileItems(input, FileSortOption.NAME_DESC).map { it.name }
        )
        assertEquals(
            listOf("A_dir", "z_dir", "beta.mkv", "alpha.mp4"),
            sortFileItems(input, FileSortOption.DATE_DESC).map { it.name }
        )
        assertEquals(
            listOf("A_dir", "z_dir", "beta.mkv", "alpha.mp4"),
            sortFileItems(input, FileSortOption.SIZE_DESC).map { it.name }
        )
    }

    @Test
    fun `backup encode and decode preserves IPTV group and logo`() {
        val original = BackupPayload(
            iptvChannels = listOf(
                IptvBackupItem(
                    title = "Movie HD",
                    url = "https://example.com/movie.m3u8",
                    isFavorite = true,
                    group = "Movies",
                    logo = "https://example.com/logo.png"
                )
            )
        )
        val encoded = BackupManager.encode(original)
        val decoded = BackupManager.decode(encoded, AppSettings()).getOrThrow()
        assertEquals(1, decoded.iptvChannels.size)
        assertEquals("Movies", decoded.iptvChannels[0].group)
        assertEquals("https://example.com/logo.png", decoded.iptvChannels[0].logo)
        assertTrue(decoded.iptvChannels[0].isFavorite)
    }
}
