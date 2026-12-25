package com.example.optimizer

import android.content.Context
import android.os.Environment
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class JunkCategory(
    val id: String,
    val title: String,
    val description: String,
    val fileCount: Int,
    val totalSizeBytes: Long,
    val sampleFiles: List<String>
)

data class LargeFileEntry(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String
)

data class BulkDeleteResult(
    val deletedCount: Int,
    val freedBytes: Long,
    val deletedPaths: Set<String>
)

data class DiskAnalysisResult(
    val isScanning: Boolean = false,
    val totalJunkBytes: Long = 0L,
    val totalJunkFiles: Int = 0,
    val categories: List<JunkCategory> = emptyList(),
    val largeFiles: List<LargeFileEntry> = emptyList(),
    val isCleaned: Boolean = false
)

class DiskUsageAnalyzer(private val context: Context) {

    companion object {
        const val DEFAULT_LARGE_FILE_BYTES = 10L * 1024L * 1024L // 10 MB
        private const val MAX_LARGE_FILE_RESULTS = 30

        fun scanLargeFiles(
            roots: List<File>,
            minSizeBytes: Long = DEFAULT_LARGE_FILE_BYTES,
            maxResults: Int = MAX_LARGE_FILE_RESULTS
        ): List<LargeFileEntry> {
            val seenPaths = HashSet<String>()
            val results = mutableListOf<LargeFileEntry>()
            roots.forEach { root ->
                if (!root.exists()) return@forEach
                root.walkTopDown().maxDepth(4).forEach { file ->
                    if (!file.isFile || SystemOptimizer.isPartialChunkFile(file)) return@forEach
                    val size = file.length()
                    if (size < minSizeBytes) return@forEach
                    val canonical = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath)
                    if (seenPaths.add(canonical)) {
                        results.add(
                            LargeFileEntry(
                                path = file.absolutePath,
                                name = file.name,
                                sizeBytes = size,
                                lastModified = file.lastModified(),
                                extension = file.extension.lowercase()
                            )
                        )
                    }
                }
            }
            return results
                .sortedByDescending { it.sizeBytes }
                .take(maxResults)
        }

        fun deleteFiles(paths: Collection<String>): BulkDeleteResult {
            var count = 0
            var freed = 0L
            val deleted = LinkedHashSet<String>()
            paths.forEach { rawPath ->
                val file = File(rawPath)
                if (file.exists() && file.isFile) {
                    val len = file.length()
                    if (runCatching { file.delete() }.getOrDefault(false)) {
                        count++
                        freed += len
                        deleted.add(rawPath)
                    }
                }
            }
            return BulkDeleteResult(
                deletedCount = count,
                freedBytes = freed,
                deletedPaths = deleted
            )
        }
    }

    suspend fun analyzeDisk(
        extraRoots: List<File> = emptyList(),
        minLargeFileBytes: Long = DEFAULT_LARGE_FILE_BYTES
    ): DiskAnalysisResult = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        val categories = mutableListOf<JunkCategory>()

        // 1. Sideloaded APK files
        val apkFiles = mutableListOf<File>()
        val hubitDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Hubit")
        if (hubitDir.exists()) {
            hubitDir.walkTopDown().forEach { file ->
                if (file.isFile && file.extension.equals("apk", ignoreCase = true)) {
                    apkFiles.add(file)
                }
            }
        }
        val publicDownload = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        if (publicDownload.exists()) {
            publicDownload.walkTopDown().maxDepth(2).forEach { file ->
                if (file.isFile && file.extension.equals("apk", ignoreCase = true)) {
                    apkFiles.add(file)
                }
            }
        }
        val distinctApks = apkFiles.distinctBy { it.absolutePath }
        val apkSizeBytes = distinctApks.sumOf { it.length() }
        if (distinctApks.isNotEmpty() && apkSizeBytes > 0L) {
            categories.add(
                JunkCategory(
                    id = "APKS",
                    title = context.getString(R.string.disk_analyzer_junk_category_apks),
                    description = context.getString(R.string.disk_analyzer_cat_apks_desc),
                    fileCount = distinctApks.size,
                    totalSizeBytes = apkSizeBytes,
                    sampleFiles = distinctApks.take(3).map { it.name }
                )
            )
        }

        // 2. Application Caches & WebViews
        var cacheBytes = 0L
        var cacheFileCount = 0
        val sampleCaches = mutableListOf<String>()
        context.cacheDir?.walkTopDown()?.forEach { file ->
            if (file.isFile && !SystemOptimizer.isProtectedCacheFile(file, nowMs)) {
                cacheBytes += file.length()
                cacheFileCount++
                if (sampleCaches.size < 3) sampleCaches.add(file.name)
            }
        }
        context.externalCacheDir?.walkTopDown()?.forEach { file ->
            if (file.isFile && !SystemOptimizer.isProtectedCacheFile(file, nowMs)) {
                cacheBytes += file.length()
                cacheFileCount++
                if (sampleCaches.size < 3) sampleCaches.add(file.name)
            }
        }
        if (cacheFileCount > 0 && cacheBytes > 0L) {
            categories.add(
                JunkCategory(
                    id = "CACHE",
                    title = context.getString(R.string.disk_analyzer_junk_category_cache),
                    description = context.getString(R.string.disk_analyzer_cat_cache_desc),
                    fileCount = cacheFileCount,
                    totalSizeBytes = cacheBytes,
                    sampleFiles = sampleCaches
                )
            )
        }

        // 3. Incomplete download fragments (.tmp, .part*, .download)
        var chunkBytes = 0L
        var chunkCount = 0
        val sampleChunks = mutableListOf<String>()
        val scanRoots = (listOf(hubitDir) + extraRoots).distinctBy { it.absolutePath }
        scanRoots.forEach { dir ->
            if (dir.exists()) {
                dir.walkTopDown().forEach { file ->
                    val ageMs = (nowMs - file.lastModified()).coerceAtLeast(0L)
                    if (SystemOptimizer.isPartialChunkFile(file) && ageMs >= 5 * 60 * 1000L) {
                        chunkBytes += file.length()
                        chunkCount++
                        if (sampleChunks.size < 3) sampleChunks.add(file.name)
                    }
                }
            }
        }
        if (chunkCount > 0 && chunkBytes > 0L) {
            categories.add(
                JunkCategory(
                    id = "CHUNKS",
                    title = context.getString(R.string.disk_analyzer_junk_category_chunks),
                    description = context.getString(R.string.disk_analyzer_cat_chunks_desc),
                    fileCount = chunkCount,
                    totalSizeBytes = chunkBytes,
                    sampleFiles = sampleChunks
                )
            )
        }

        // 4. Large files across Hubit & Downloads
        val largeRoots = (listOf(hubitDir, publicDownload) + extraRoots).distinctBy { it.absolutePath }
        val largeFiles = scanLargeFiles(largeRoots, minSizeBytes = minLargeFileBytes)

        val totalBytes = categories.sumOf { it.totalSizeBytes }
        val totalFiles = categories.sumOf { it.fileCount }

        DiskAnalysisResult(
            isScanning = false,
            totalJunkBytes = totalBytes,
            totalJunkFiles = totalFiles,
            categories = categories,
            largeFiles = largeFiles,
            isCleaned = false
        )
    }

    suspend fun clearJunkFiles(): Long = withContext(Dispatchers.IO) {
        val nowMs = System.currentTimeMillis()
        var freedBytes = 0L

        context.cacheDir?.let { freedBytes += deleteStaleCacheContent(it, nowMs) }
        context.externalCacheDir?.let { freedBytes += deleteStaleCacheContent(it, nowMs) }

        val hubitDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Hubit")
        if (hubitDir.exists()) {
            hubitDir.walkTopDown().forEach { file ->
                val ageMs = (nowMs - file.lastModified()).coerceAtLeast(0L)
                if (SystemOptimizer.isPartialChunkFile(file) && ageMs >= 5 * 60 * 1000L) {
                    val len = file.length()
                    if (file.delete()) {
                        freedBytes += len
                    }
                }
            }
        }

        System.gc()
        freedBytes
    }

    private fun deleteStaleCacheContent(dir: File, nowMs: Long): Long {
        var freedBytes = 0L
        if (dir.isDirectory) {
            dir.listFiles()?.forEach { child ->
                if (child.isDirectory) {
                    freedBytes += deleteStaleCacheContent(child, nowMs)
                    if (child.listFiles().isNullOrEmpty()) {
                        child.delete()
                    }
                } else if (!SystemOptimizer.isProtectedCacheFile(child, nowMs)) {
                    val len = child.length()
                    if (child.delete()) {
                        freedBytes += len
                    }
                }
            }
        }
        return freedBytes
    }
}
