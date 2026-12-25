package com.example.fetcher

import android.content.Context
import android.os.Environment
import android.util.Log
import com.example.R
import com.example.data.AppSettingsManager
import com.example.data.db.HubItemDao
import com.example.data.db.HubItemEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URLDecoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

class MultiThreadDownloader(
    private val context: Context,
    private val hubDao: HubItemDao
) {
    companion object {
        private const val MIN_MULTITHREAD_BYTES = 1L * 1024L * 1024L // 1 MB threshold for chunking
        private const val BUFFER_SIZE = 32 * 1024
        private val activeJobs = ConcurrentHashMap<Int, Job>()

        fun cancelActiveJob(itemId: Int) {
            activeJobs.remove(itemId)?.cancel()
        }

        private val ILLEGAL_NAME_CHARS = Regex("""[\\/:*?"<>|]""")

        internal fun sanitizeFileName(raw: String): String {
            return raw.substringAfterLast('/')
                .substringAfterLast('\\')
                .replace(ILLEGAL_NAME_CHARS, "_")
                .trim()
                .trim('.')
        }

        internal fun parseContentDispositionFilename(header: String?): String? {
            if (header.isNullOrBlank()) return null
            // Prefer RFC 5987 filename*=UTF-8''...
            val extRegex = """filename\*\s*=\s*([^;]+)""".toRegex(RegexOption.IGNORE_CASE)
            extRegex.find(header)?.groupValues?.get(1)?.trim()?.let { raw ->
                val unquoted = raw.trim('"')
                val encodedPart = if (unquoted.contains("''")) unquoted.substringAfter("''") else unquoted
                val decoded = runCatching { URLDecoder.decode(encodedPart, "UTF-8") }.getOrDefault(encodedPart)
                val sanitized = sanitizeFileName(decoded)
                if (sanitized.isNotBlank()) return sanitized
            }
            // Fallback to quoted or unquoted filename=...
            val stdRegex = """filename\s*=\s*(?:"([^"]+)"|([^;\s]+))""".toRegex(RegexOption.IGNORE_CASE)
            stdRegex.find(header)?.let { match ->
                val value = match.groupValues[1].ifBlank { match.groupValues[2] }
                val decoded = runCatching { URLDecoder.decode(value, "UTF-8") }.getOrDefault(value)
                val sanitized = sanitizeFileName(decoded)
                if (sanitized.isNotBlank()) return sanitized
            }
            return null
        }

        internal fun resolveDownloadFilename(
            url: String,
            customTitle: String? = null,
            contentDisposition: String? = null,
            fallbackTimestamp: Long = System.currentTimeMillis()
        ): String {
            if (!customTitle.isNullOrBlank()) {
                val cleanedCustom = sanitizeFileName(customTitle)
                if (cleanedCustom.isNotBlank()) return cleanedCustom
            }
            parseContentDispositionFilename(contentDisposition)?.let { return it }
            val pathPart = url.substringBefore('?').substringBefore('#')
            val urlLeaf = runCatching {
                URLDecoder.decode(pathPart.substringAfterLast('/'), "UTF-8")
            }.getOrDefault(pathPart.substringAfterLast('/'))
            val cleanedLeaf = sanitizeFileName(urlLeaf)
            return if (cleanedLeaf.isNotBlank()) cleanedLeaf else "download_$fallbackTimestamp"
        }
    }

    private fun lstr(resId: Int, vararg args: Any): String {
        val ctx = AppSettingsManager.wrapContextWithLocale(context)
        return if (args.isEmpty()) ctx.getString(resId) else ctx.getString(resId, *args)
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private fun resolveThreadCount(requested: Int?): Int {
        val raw = requested ?: AppSettingsManager(context).settings.value.maxDownloadThreads
        return raw.coerceIn(1, 16)
    }

    private fun partFileFor(destinationFile: File, index: Int): File {
        return File(destinationFile.parentFile, "${destinationFile.name}.part$index")
    }

    private fun deletePartFiles(destinationFile: File) {
        val parent = destinationFile.parentFile ?: return
        val prefix = "${destinationFile.name}.part"
        parent.listFiles()?.forEach { file ->
            if (file.isFile && file.name.startsWith(prefix)) {
                runCatching { file.delete() }
            }
        }
    }

    private fun existingPartFiles(destinationFile: File): List<File> {
        val parent = destinationFile.parentFile ?: return emptyList()
        val prefix = "${destinationFile.name}.part"
        return parent.listFiles()
            ?.filter { it.isFile && it.name.startsWith(prefix) }
            ?.sortedBy { it.name.removePrefix(prefix).toIntOrNull() ?: 0 }
            ?: emptyList()
    }

    fun startDownload(
        url: String,
        customTitle: String? = null,
        targetDirectory: File? = null,
        maxThreads: Int? = null,
        scope: CoroutineScope
    ) {
        scope.launch(Dispatchers.IO) {
            val fileName = resolveDownloadFilename(url = url, customTitle = customTitle)
            val fileType = getFileType(fileName)

            val targetDir = targetDirectory ?: File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Hubit")
            if (!targetDir.exists()) targetDir.mkdirs()
            val destinationFile = uniqueDestinationFile(targetDir, fileName)
            val threads = resolveThreadCount(maxThreads)

            val newEntity = HubItemEntity(
                title = destinationFile.name,
                type = fileType,
                pathOrUrl = destinationFile.absolutePath,
                fileSize = 0L,
                receivedSource = "DOWNLOADER|$url",
                status = "DOWNLOADING",
                progress = -1,
                downloadSpeed = lstr(R.string.dl_status_connecting),
                timestamp = System.currentTimeMillis()
            )

            val itemId = hubDao.insertItem(newEntity).toInt()
            val job = launch(Dispatchers.IO) {
                executeDownload(
                    itemId = itemId,
                    url = url,
                    initialDestinationFile = destinationFile,
                    dao = hubDao,
                    requestedThreads = threads,
                    isResume = false,
                    hasCustomTitle = !customTitle.isNullOrBlank()
                )
            }
            activeJobs[itemId] = job
        }
    }

    fun pauseDownload(itemId: Int, scope: CoroutineScope) {
        activeJobs.remove(itemId)?.cancel()
        scope.launch(Dispatchers.IO) {
            val item = hubDao.getItemById(itemId) ?: return@launch
            hubDao.updateItem(
                item.copy(
                    status = "PAUSED",
                    downloadSpeed = lstr(R.string.dl_status_paused)
                )
            )
        }
    }

    fun resumeDownload(itemId: Int, maxThreads: Int? = null, scope: CoroutineScope) {
        activeJobs.remove(itemId)?.cancel()
        scope.launch(Dispatchers.IO) {
            val item = hubDao.getItemById(itemId) ?: return@launch
            val url = item.receivedSource.substringAfter("DOWNLOADER|", "").ifEmpty {
                if (item.pathOrUrl.startsWith("http")) item.pathOrUrl else ""
            }
            if (url.isBlank()) return@launch

            val destinationFile = File(item.pathOrUrl)
            destinationFile.parentFile?.let { if (!it.exists()) it.mkdirs() }
            val threads = resolveThreadCount(maxThreads)

            hubDao.updateItem(
                item.copy(
                    status = "DOWNLOADING",
                    downloadSpeed = lstr(R.string.dl_status_resuming)
                )
            )

            activeJobs.remove(itemId)?.cancel()
            val job = launch(Dispatchers.IO) {
                executeDownload(
                    itemId = itemId,
                    url = url,
                    initialDestinationFile = destinationFile,
                    dao = hubDao,
                    requestedThreads = threads,
                    isResume = true,
                    hasCustomTitle = true
                )
            }
            activeJobs[itemId] = job
        }
    }

    fun retryDownload(itemId: Int, maxThreads: Int? = null, scope: CoroutineScope) {
        resumeDownload(itemId, maxThreads, scope)
    }

    fun cancelDownload(itemId: Int, scope: CoroutineScope) {
        activeJobs.remove(itemId)?.cancel()
        scope.launch(Dispatchers.IO) {
            val item = hubDao.getItemById(itemId)
            if (item != null) {
                val file = File(item.pathOrUrl)
                deletePartFiles(file)
                if (file.exists() && item.status != "COMPLETED") {
                    runCatching { file.delete() }
                }
            }
            hubDao.deleteItemById(itemId)
        }
    }

    private data class RemoteProbe(
        val contentLength: Long,
        val supportsRanges: Boolean,
        val contentDisposition: String? = null
    )

    private fun probeRemote(url: String): RemoteProbe {
        try {
            val headReq = Request.Builder().url(url).head().build()
            client.newCall(headReq).execute().use { resp ->
                if (resp.isSuccessful) {
                    val length = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                    val disposition = resp.header("Content-Disposition")
                    val acceptRanges = resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                    if (length > 0 && acceptRanges) {
                        return RemoteProbe(length, true, disposition)
                    }
                    // Double check with a 0-0 byte range probe when Accept-Ranges isn't explicitly set
                    if (length > 0) {
                        return probeByteRange(url, length, disposition)
                    }
                }
            }
        } catch (e: Exception) {
            Log.d("Downloader", "HEAD probe failed for $url: ${e.message}")
        }
        return probeByteRange(url, -1L, null)
    }

    private fun probeByteRange(url: String, fallbackLength: Long, fallbackDisposition: String?): RemoteProbe {
        return try {
            val rangeReq = Request.Builder()
                .url(url)
                .addHeader("Range", "bytes=0-0")
                .build()
            client.newCall(rangeReq).execute().use { resp ->
                val disposition = resp.header("Content-Disposition") ?: fallbackDisposition
                if (resp.code == 206) {
                    val contentRange = resp.header("Content-Range")
                    val total = contentRange?.substringAfterLast("/")?.toLongOrNull() ?: fallbackLength
                    RemoteProbe(total, total > 0L, disposition)
                } else {
                    val length = resp.header("Content-Length")?.toLongOrNull() ?: fallbackLength
                    RemoteProbe(length, false, disposition)
                }
            }
        } catch (e: Exception) {
            Log.d("Downloader", "Range probe failed for $url: ${e.message}")
            RemoteProbe(fallbackLength, false, fallbackDisposition)
        }
    }

    private suspend fun executeDownload(
        itemId: Int,
        url: String,
        initialDestinationFile: File,
        dao: HubItemDao,
        requestedThreads: Int,
        isResume: Boolean,
        hasCustomTitle: Boolean
    ) = withContext(Dispatchers.IO) {
        val currentJob = coroutineContext[Job]
        try {
            val probe = probeRemote(url)
            var destinationFile = initialDestinationFile
            if (!isResume && !hasCustomTitle) {
                val cdName = parseContentDispositionFilename(probe.contentDisposition)
                if (!cdName.isNullOrBlank() && destinationFile.parentFile != null) {
                    val resolvedDest = uniqueDestinationFile(destinationFile.parentFile!!, cdName)
                    destinationFile = resolvedDest
                    dao.getItemById(itemId)?.let { existing ->
                        dao.updateItem(
                            existing.copy(
                                title = resolvedDest.name,
                                type = getFileType(resolvedDest.name),
                                pathOrUrl = resolvedDest.absolutePath
                            )
                        )
                    }
                }
            }
            val existingParts = if (isResume) existingPartFiles(destinationFile) else emptyList()

            val shouldChunk = probe.supportsRanges &&
                probe.contentLength >= MIN_MULTITHREAD_BYTES &&
                requestedThreads > 1

            if (shouldChunk) {
                // Only reuse existing part layout if chunk count is valid and indices are contiguous 0..N-1.
                val prefix = "${destinationFile.name}.part"
                val parsedIndices = existingParts.mapNotNull { it.name.removePrefix(prefix).toIntOrNull() }
                val contiguousLayout = existingParts.size in 2..16 &&
                    parsedIndices.size == existingParts.size &&
                    parsedIndices == (0 until existingParts.size).toList()
                val chunkCount = if (isResume && contiguousLayout) {
                    existingParts.size
                } else {
                    if (isResume && existingParts.isNotEmpty()) {
                        deletePartFiles(destinationFile)
                    }
                    requestedThreads.coerceAtMost(16)
                }
                executeChunkedDownload(
                    itemId = itemId,
                    url = url,
                    destinationFile = destinationFile,
                    dao = dao,
                    totalLength = probe.contentLength,
                    chunkCount = chunkCount
                )
            } else {
                if (!isResume) {
                    deletePartFiles(destinationFile)
                }
                val resumeOffset = if (isResume && probe.supportsRanges && destinationFile.exists()) {
                    destinationFile.length()
                } else {
                    0L
                }
                executeSingleStreamDownload(
                    itemId = itemId,
                    url = url,
                    destinationFile = destinationFile,
                    dao = dao,
                    resumeOffset = resumeOffset,
                    knownTotalLength = probe.contentLength
                )
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e("Downloader", "Download error", e)
            val existing = dao.getItemById(itemId)
            if (existing != null && existing.status != "PAUSED") {
                dao.updateItem(
                    existing.copy(
                        status = "FAILED",
                        downloadSpeed = lstr(R.string.dl_status_error, e.localizedMessage ?: lstr(R.string.dl_status_connection_lost))
                    )
                )
            }
        } finally {
            if (currentJob != null) {
                activeJobs.remove(itemId, currentJob)
            }
        }
    }

    private suspend fun executeChunkedDownload(
        itemId: Int,
        url: String,
        destinationFile: File,
        dao: HubItemDao,
        totalLength: Long,
        chunkCount: Int
    ) = coroutineScope {
        val chunkSize = totalLength / chunkCount
        val totalDownloaded = AtomicLong(0L)
        val lastReportTime = AtomicLong(System.currentTimeMillis())
        val lastReportBytes = AtomicLong(0L)
        val fallbackRequired = AtomicBoolean(false)

        // Pre-count existing checkpoint bytes for accurate progress and pre-create part files
        val chunkRanges = (0 until chunkCount).map { idx ->
            val start = idx * chunkSize
            val end = if (idx == chunkCount - 1) totalLength - 1 else (start + chunkSize - 1)
            val partFile = partFileFor(destinationFile, idx)
            if (!partFile.exists()) {
                runCatching { partFile.createNewFile() }
            }
            val existing = if (partFile.exists()) partFile.length().coerceAtMost(end - start + 1) else 0L
            totalDownloaded.addAndGet(existing)
            Triple(idx, start to end, partFile)
        }
        lastReportBytes.set(totalDownloaded.get())

        val initialProgress = ((totalDownloaded.get() * 100L) / totalLength).toInt().coerceIn(0, 99)
        dao.getItemById(itemId)?.let { existing ->
            dao.updateItem(
                existing.copy(
                    fileSize = totalLength,
                    status = "DOWNLOADING",
                    progress = initialProgress,
                    downloadSpeed = lstr(R.string.dl_status_speed_threads, "0.0", chunkCount)
                )
            )
        }

        val tasks = chunkRanges.map { (_, range, partFile) ->
            async(Dispatchers.IO) {
                val (start, end) = range
                val expectedLength = end - start + 1
                var existingBytes = if (partFile.exists()) partFile.length() else 0L
                if (existingBytes > expectedLength) {
                    partFile.delete()
                    existingBytes = 0L
                }
                if (existingBytes == expectedLength) {
                    return@async
                }

                val requestStart = start + existingBytes
                val req = Request.Builder()
                    .url(url)
                    .addHeader("Range", "bytes=$requestStart-$end")
                    .build()

                val call = client.newCall(req)
                val cancelHandle = coroutineContext[Job]?.invokeOnCompletion { cause ->
                    if (cause != null) call.cancel()
                }
                try {
                    call.execute().use { resp ->
                        if (resp.code != 206) {
                            if (resp.code == 200) {
                                fallbackRequired.set(true)
                                return@async
                            }
                            throw IllegalStateException(lstr(R.string.dl_status_http_error, resp.code))
                        }
                        val body = resp.body ?: throw IllegalStateException(lstr(R.string.dl_status_empty_response))
                        val input = body.byteStream()
                        FileOutputStream(partFile, existingBytes > 0L).use { output ->
                            val buffer = ByteArray(BUFFER_SIZE)
                            while (isActive) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                if (fallbackRequired.get()) return@async
                                output.write(buffer, 0, read)
                                val currentTotal = totalDownloaded.addAndGet(read.toLong())

                                val now = System.currentTimeMillis()
                                val prevTime = lastReportTime.get()
                                val timeDiff = now - prevTime
                                if (timeDiff >= 500L && lastReportTime.compareAndSet(prevTime, now)) {
                                    val prevBytes = lastReportBytes.getAndSet(currentTotal)
                                    val bytesDiff = (currentTotal - prevBytes).coerceAtLeast(0L)
                                    val speedMbPerSec = (bytesDiff.toDouble() / (1024.0 * 1024.0)) / (timeDiff.toDouble() / 1000.0)
                                    val speedStr = String.format(Locale.US, "%.1f", speedMbPerSec)
                                    val percent = ((currentTotal * 100L) / totalLength).toInt().coerceIn(0, 99)
                                    val speedLabel = lstr(R.string.dl_status_speed_threads, speedStr, chunkCount)

                                    dao.getItemById(itemId)?.let { item ->
                                        if (item.status == "DOWNLOADING") {
                                            dao.updateItem(
                                                item.copy(
                                                    fileSize = totalLength,
                                                    progress = percent,
                                                    downloadSpeed = speedLabel
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                            output.flush()
                        }
                    }
                } finally {
                    cancelHandle?.dispose()
                }
            }
        }

        tasks.awaitAll()

        if (!isActive) return@coroutineScope

        if (fallbackRequired.get()) {
            deletePartFiles(destinationFile)
            executeSingleStreamDownload(
                itemId = itemId,
                url = url,
                destinationFile = destinationFile,
                dao = dao,
                resumeOffset = 0L,
                knownTotalLength = totalLength
            )
            return@coroutineScope
        }

        // Merge chunks in order
        dao.getItemById(itemId)?.let { item ->
            dao.updateItem(item.copy(downloadSpeed = lstr(R.string.dl_status_merging, chunkCount), progress = 99))
        }

        val tempMerged = File(destinationFile.parentFile, "${destinationFile.name}.merging")
        FileOutputStream(tempMerged, false).use { out ->
            val buffer = ByteArray(64 * 1024)
            chunkRanges.forEach { (_, _, partFile) ->
                if (!partFile.exists()) {
                    throw IllegalStateException(lstr(R.string.dl_status_missing_chunk))
                }
                FileInputStream(partFile).use { fis ->
                    while (isActive) {
                        val read = fis.read(buffer)
                        if (read == -1) break
                        out.write(buffer, 0, read)
                    }
                }
            }
            out.flush()
        }

        if (!isActive) {
            tempMerged.delete()
            return@coroutineScope
        }

        if (destinationFile.exists()) destinationFile.delete()
        if (!tempMerged.renameTo(destinationFile)) {
            tempMerged.copyTo(destinationFile, overwrite = true)
            tempMerged.delete()
        }
        deletePartFiles(destinationFile)

        dao.getItemById(itemId)?.let { existing ->
            dao.updateItem(
                existing.copy(
                    fileSize = destinationFile.length(),
                    status = "COMPLETED",
                    progress = 100,
                    downloadSpeed = lstr(R.string.dl_status_completed_threads, chunkCount),
                    timestamp = System.currentTimeMillis()
                )
            )
        }
    }

    private suspend fun executeSingleStreamDownload(
        itemId: Int,
        url: String,
        destinationFile: File,
        dao: HubItemDao,
        resumeOffset: Long,
        knownTotalLength: Long
    ): Unit = withContext(Dispatchers.IO) {
        val requestBuilder = Request.Builder().url(url)
        if (resumeOffset > 0) {
            requestBuilder.addHeader("Range", "bytes=$resumeOffset-")
        }

        val call = client.newCall(requestBuilder.build())
        val cancelHandle = coroutineContext[Job]?.invokeOnCompletion { cause ->
            if (cause != null) call.cancel()
        }
        var retryFromZero = false
        try {
            call.execute().use { response ->
                if (response.code == 416 && resumeOffset > 0L) {
                    if (knownTotalLength > 0L && destinationFile.exists() && destinationFile.length() == knownTotalLength) {
                        dao.getItemById(itemId)?.let { existing ->
                            dao.updateItem(
                                existing.copy(
                                    fileSize = destinationFile.length(),
                                    status = "COMPLETED",
                                    progress = 100,
                                    downloadSpeed = lstr(R.string.dl_status_completed),
                                    timestamp = System.currentTimeMillis()
                                )
                            )
                        }
                        return@use
                    }
                    retryFromZero = true
                    return@use
                }

                if (!response.isSuccessful && response.code != 206) {
                    dao.getItemById(itemId)?.let { currentItem ->
                        dao.updateItem(
                            currentItem.copy(
                                status = "FAILED",
                                downloadSpeed = lstr(R.string.dl_status_http_error, response.code)
                            )
                        )
                    }
                    return@use
                }

                val responseBody = response.body ?: run {
                    dao.getItemById(itemId)?.let { currentItem ->
                        dao.updateItem(
                            currentItem.copy(
                                status = "FAILED",
                                downloadSpeed = lstr(R.string.dl_status_empty_response)
                            )
                        )
                    }
                    return@use
                }
                val isPartial = response.code == 206
                val append = isPartial && resumeOffset > 0
                val contentLength = responseBody.contentLength()
                val totalLength = when {
                    isPartial && contentLength > 0 -> resumeOffset + contentLength
                    contentLength > 0 -> contentLength
                    knownTotalLength > 0 -> knownTotalLength
                    else -> -1L
                }

                val inputStream = responseBody.byteStream()
                var bytesDownloaded = if (append) resumeOffset else 0L
                var lastTime = System.currentTimeMillis()
                var lastBytes = bytesDownloaded

                FileOutputStream(destinationFile, append).use { outputStream ->
                    val buffer = ByteArray(BUFFER_SIZE)
                    while (isActive) {
                        val read = inputStream.read(buffer)
                        if (read == -1) break
                        outputStream.write(buffer, 0, read)
                        bytesDownloaded += read

                        val now = System.currentTimeMillis()
                        val timeDiff = now - lastTime
                        if (timeDiff >= 500) {
                            val bytesDiff = (bytesDownloaded - lastBytes).coerceAtLeast(0L)
                            val speedMbPerSec = (bytesDiff.toDouble() / (1024.0 * 1024.0)) / (timeDiff.toDouble() / 1000.0)
                            val speedStr = lstr(
                                R.string.dl_status_speed_single,
                                String.format(Locale.US, "%.1f", speedMbPerSec)
                            )
                            val percent = if (totalLength > 0) {
                                ((bytesDownloaded * 100L) / totalLength).toInt().coerceIn(0, 99)
                            } else {
                                -1
                            }

                            dao.getItemById(itemId)?.let { existing ->
                                if (existing.status == "DOWNLOADING") {
                                    dao.updateItem(
                                        existing.copy(
                                            fileSize = if (totalLength > 0) totalLength else bytesDownloaded,
                                            status = "DOWNLOADING",
                                            progress = percent,
                                            downloadSpeed = speedStr
                                        )
                                    )
                                }
                            }

                            lastTime = now
                            lastBytes = bytesDownloaded
                        }
                    }
                    outputStream.flush()
                }

                if (isActive) {
                    dao.getItemById(itemId)?.let { existing ->
                        dao.updateItem(
                            existing.copy(
                                fileSize = destinationFile.length(),
                                status = "COMPLETED",
                                progress = 100,
                                downloadSpeed = lstr(R.string.dl_status_completed),
                                timestamp = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
        } finally {
            cancelHandle?.dispose()
        }
        if (retryFromZero) {
            executeSingleStreamDownload(
                itemId = itemId,
                url = url,
                destinationFile = destinationFile,
                dao = dao,
                resumeOffset = 0L,
                knownTotalLength = knownTotalLength
            )
        }
    }

    private fun uniqueDestinationFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dotIdx = fileName.lastIndexOf('.')
        val base = if (dotIdx > 0) fileName.substring(0, dotIdx) else fileName
        val ext = if (dotIdx > 0) fileName.substring(dotIdx) else ""
        var counter = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_$counter$ext")
            counter++
        }
        return candidate
    }

    private fun getFileType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "apk" -> "APK"
            "mp4", "mkv", "webm", "mov", "avi", "m3u8", "ts" -> "VIDEO"
            "mp3", "m4a", "wav", "flac", "aac", "ogg" -> "AUDIO"
            "jpg", "jpeg", "png", "webp", "gif" -> "IMAGE"
            else -> "FILE"
        }
    }
}
