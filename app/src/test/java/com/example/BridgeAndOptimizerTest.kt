package com.example

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.bridge.LocalWebDashboardServer
import com.example.data.db.HubItemEntity
import com.example.optimizer.DiskUsageAnalyzer
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.ServerSocket
import java.net.URL
import java.util.zip.ZipInputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class BridgeAndOptimizerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `parseByteRange parses open, closed, suffix, and invalid ranges`() {
        assertEquals(0L..99L, LocalWebDashboardServer.parseByteRange("bytes=0-99", 100L))
        assertEquals(10L..99L, LocalWebDashboardServer.parseByteRange("bytes=10-", 100L))
        assertEquals(50L..99L, LocalWebDashboardServer.parseByteRange("bytes=50-500", 100L))
        assertEquals(80L until 100L, LocalWebDashboardServer.parseByteRange("bytes=-20", 100L))
        assertNull(LocalWebDashboardServer.parseByteRange("bytes=150-200", 100L))
        assertNull(LocalWebDashboardServer.parseByteRange("bytes=20-10", 100L))
        assertNull(LocalWebDashboardServer.parseByteRange("items=0-5", 100L))
        assertNull(LocalWebDashboardServer.parseByteRange(null, 100L))
    }

    @Test
    fun `LocalWebDashboardServer serves dashboard, Range 206 stream, ZIP bundle, and enforces PIN`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val dirA = tempFolder.newFolder("a")
        val dirB = tempFolder.newFolder("b")
        val mediaFile = File(dirA, "sample.mp4").apply { writeBytes("0123456789ABCDEF".toByteArray()) }
        val dupFile = File(dirB, "sample.mp4").apply { writeBytes("SECOND_FILE".toByteArray()) }

        val items = listOf(
            HubItemEntity(id = 1, title = "Sample One", type = "VIDEO", pathOrUrl = mediaFile.absolutePath, fileSize = mediaFile.length()),
            HubItemEntity(id = 2, title = "Sample Two", type = "VIDEO", pathOrUrl = dupFile.absolutePath, fileSize = dupFile.length())
        )

        val port = ServerSocket(0).use { it.localPort }
        val server = LocalWebDashboardServer(
            context = app,
            port = port,
            hubItemsProvider = { items },
            pinProvider = { "4821" },
            onFileReceived = { _, _, _ -> },
            onUrlReceived = {},
            onClipboardReceived = {},
            onRemoteKey = {}
        )

        server.start()
        try {
            val deadline = System.currentTimeMillis() + 3000L
            while (!server.isRunning && System.currentTimeMillis() < deadline) {
                Thread.sleep(20)
            }
            assertTrue("Bridge server should start cleanly", server.isRunning)

            // 1. Web dashboard contains search, preview overlay, and ZIP controls
            val htmlConn = (URL("http://127.0.0.1:$port/").openConnection() as HttpURLConnection)
            assertEquals(200, htmlConn.responseCode)
            val html = htmlConn.inputStream.bufferedReader().readText()
            assertTrue(html.contains("fileSearchInput"))
            assertTrue(html.contains("previewOverlay"))
            assertTrue(html.contains("downloadZipBtn"))

            // 2. Unauthorized API request returns 401 when PIN is enabled
            val unauthConn = (URL("http://127.0.0.1:$port/api/files").openConnection() as HttpURLConnection)
            assertEquals(401, unauthConn.responseCode)

            // 3. Inline byte-range stream returns 206 Partial Content with exact slice
            val rangeConn = (URL("http://127.0.0.1:$port/api/download?id=1&inline=1").openConnection() as HttpURLConnection).apply {
                setRequestProperty("X-Hubit-Pin", "4821")
                setRequestProperty("Range", "bytes=4-9")
            }
            assertEquals(206, rangeConn.responseCode)
            assertEquals("bytes 4-9/16", rangeConn.getHeaderField("Content-Range"))
            assertTrue((rangeConn.getHeaderField("Content-Disposition") ?: "").startsWith("inline"))
            val slice = rangeConn.inputStream.readBytes()
            assertEquals("456789", String(slice))

            // 4. Batch ZIP download returns both deduplicated files
            val zipConn = (URL("http://127.0.0.1:$port/api/download-zip?ids=1,2").openConnection() as HttpURLConnection).apply {
                setRequestProperty("X-Hubit-Pin", "4821")
            }
            assertEquals(200, zipConn.responseCode)
            assertEquals("application/zip", zipConn.getHeaderField("Content-Type"))
            val zipBytes = zipConn.inputStream.readBytes()
            val entries = linkedMapOf<String, String>()
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    entries[entry.name] = String(zis.readBytes())
                    zis.closeEntry()
                }
            }
            assertEquals(2, entries.size)
            assertEquals("0123456789ABCDEF", entries["sample.mp4"])
            assertEquals("SECOND_FILE", entries["sample (2).mp4"])
        } finally {
            server.stop()
        }
    }

    @Test
    fun `DiskUsageAnalyzer scans large files, excludes partials, and bulk deletes accurately`() {
        val root = tempFolder.newFolder("downloads")
        val small = File(root, "tiny.txt").apply { writeBytes(ByteArray(100)) }
        val medium = File(root, "clip.mp4").apply { writeBytes(ByteArray(2048)) }
        val large = File(root, "movie.mkv").apply { writeBytes(ByteArray(4096)) }
        val partial = File(root, "unfinished.mkv.part0").apply { writeBytes(ByteArray(8192)) }

        val found = DiskUsageAnalyzer.scanLargeFiles(
            roots = listOf(root),
            minSizeBytes = 1024L
        )

        assertEquals(listOf("movie.mkv", "clip.mp4"), found.map { it.name })
        assertFalse(found.any { it.name == small.name || it.name == partial.name })

        val deleteResult = DiskUsageAnalyzer.deleteFiles(listOf(large.absolutePath, medium.absolutePath, "/does/not/exist.bin"))
        assertEquals(2, deleteResult.deletedCount)
        assertEquals(6144L, deleteResult.freedBytes)
        assertFalse(large.exists())
        assertFalse(medium.exists())
        assertTrue(small.exists())
        assertTrue(partial.exists())
    }

    @Test
    fun `LocalWebDashboardServer handles zero-byte upload and returns 401 properly`() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val uploadDir = tempFolder.newFolder("uploads")
        var receivedName = ""
        var receivedSize = -1L
        val port = ServerSocket(0).use { it.localPort }
        val server = LocalWebDashboardServer(
            context = app,
            port = port,
            downloadDirProvider = { uploadDir },
            autoCategorizeProvider = { false },
            pinProvider = { "1234" },
            onFileReceived = { name, _, size ->
                receivedName = name
                receivedSize = size
            },
            onUrlReceived = {},
            onClipboardReceived = {},
            onRemoteKey = {}
        )
        assertTrue("Server should bind synchronously", server.start())
        try {
            val unauthConn = (URL("http://127.0.0.1:$port/api/status").openConnection() as HttpURLConnection)
            assertEquals(401, unauthConn.responseCode)

            val uploadConn = (URL("http://127.0.0.1:$port/api/upload").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                setRequestProperty("X-Hubit-Pin", "1234")
                setRequestProperty("X-File-Name", "empty.txt")
                setFixedLengthStreamingMode(0)
                connectTimeout = 3000
                readTimeout = 3000
            }
            uploadConn.outputStream.close()
            assertEquals(200, uploadConn.responseCode)
            assertEquals("empty.txt", receivedName)
            assertEquals(0L, receivedSize)
        } finally {
            server.stop()
        }
    }

    @Test
    fun `DiskUsageAnalyzer clearJunkFiles cleans stale chunks in extraRoots`() = kotlinx.coroutines.runBlocking {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val customRoot = tempFolder.newFolder("custom_dl")
        val stalePart = File(customRoot, "video.mp4.part0").apply {
            writeBytes(ByteArray(4096))
            setLastModified(System.currentTimeMillis() - 10 * 60 * 1000L)
        }
        val completedFile = File(customRoot, "done.mp4").apply {
            writeBytes(ByteArray(2048))
            setLastModified(System.currentTimeMillis() - 10 * 60 * 1000L)
        }

        val freed = DiskUsageAnalyzer(app).clearJunkFiles(extraRoots = listOf(customRoot))
        assertTrue(freed >= 4096L)
        assertFalse(stalePart.exists())
        assertTrue(completedFile.exists())
    }
}
