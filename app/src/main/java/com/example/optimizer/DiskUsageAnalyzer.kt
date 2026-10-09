package com.example.optimizer

import android.content.Context
import android.os.Environment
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

data class DiskAnalysisResult(
    val isScanning: Boolean = false,
    val totalJunkBytes: Long = 0L,
    val totalJunkFiles: Int = 0,
    val categories: List<JunkCategory> = emptyList(),
    val isCleaned: Boolean = false
)

class DiskUsageAnalyzer(private val context: Context) {

    suspend fun analyzeDisk(): DiskAnalysisResult = withContext(Dispatchers.IO) {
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
        if (distinctApks.isNotEmpty()) {
            categories.add(
                JunkCategory(
                    id = "APKS",
                    title = "Bộ cài đặt APK đã tải",
                    description = "File cài đặt APK còn lưu trong thư mục tải về",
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
            if (file.isFile) {
                cacheBytes += file.length()
                cacheFileCount++
                if (sampleCaches.size < 3) sampleCaches.add(file.name)
            }
        }
        context.externalCacheDir?.walkTopDown()?.forEach { file ->
            if (file.isFile) {
                cacheBytes += file.length()
                cacheFileCount++
                if (sampleCaches.size < 3) sampleCaches.add(file.name)
            }
        }
        if (cacheFileCount > 0 || cacheBytes > 0) {
            categories.add(
                JunkCategory(
                    id = "CACHE",
                    title = "Bộ nhớ đệm WebView & Ảnh đại diện",
                    description = "Cache thumbnail, trang web và dữ liệu tạm thời chiếm dung lượng RAM/Flash",
                    fileCount = cacheFileCount,
                    totalSizeBytes = cacheBytes,
                    sampleFiles = sampleCaches
                )
            )
        }

        // 3. Incomplete download fragments (.tmp, .part)
        var chunkBytes = 0L
        var chunkCount = 0
        val sampleChunks = mutableListOf<String>()
        if (hubitDir.exists()) {
            hubitDir.walkTopDown().forEach { file ->
                if (file.isFile && (file.name.endsWith(".tmp") || file.name.endsWith(".part") || file.name.endsWith(".download"))) {
                    chunkBytes += file.length()
                    chunkCount++
                    if (sampleChunks.size < 3) sampleChunks.add(file.name)
                }
            }
        }
        if (chunkCount > 0 || chunkBytes > 0) {
            categories.add(
                JunkCategory(
                    id = "CHUNKS",
                    title = "Mảnh tải dở & File tạm",
                    description = "Các phân đoạn tải file đa luồng chưa hoàn tất hoặc bị gián đoạn",
                    fileCount = chunkCount,
                    totalSizeBytes = chunkBytes,
                    sampleFiles = sampleChunks
                )
            )
        }

        val totalBytes = categories.sumOf { it.totalSizeBytes }
        val totalFiles = categories.sumOf { it.fileCount }

        DiskAnalysisResult(
            isScanning = false,
            totalJunkBytes = totalBytes,
            totalJunkFiles = totalFiles,
            categories = categories,
            isCleaned = categories.isEmpty()
        )
    }

    suspend fun clearJunkFiles(): Long = withContext(Dispatchers.IO) {
        var freedBytes = 0L

        // Clear internal cache
        context.cacheDir?.let {
            freedBytes += getFolderSize(it)
            deleteDirContent(it)
        }
        context.externalCacheDir?.let {
            freedBytes += getFolderSize(it)
            deleteDirContent(it)
        }

        // Clear temp and partial downloads
        val hubitDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Hubit")
        if (hubitDir.exists()) {
            hubitDir.listFiles()?.forEach { file ->
                if (file.name.endsWith(".tmp") || file.name.endsWith(".part") || file.name.endsWith(".download")) {
                    freedBytes += file.length()
                    file.delete()
                }
            }
        }

        System.gc()
        freedBytes
    }

    private fun getFolderSize(file: File): Long {
        var size = 0L
        if (file.isDirectory) {
            file.listFiles()?.forEach { child -> size += getFolderSize(child) }
        } else {
            size += file.length()
        }
        return size
    }

    private fun deleteDirContent(dir: File): Int {
        var count = 0
        if (dir.isDirectory) {
            dir.listFiles()?.forEach { child ->
                if (child.isDirectory) count += deleteDirContent(child)
                if (child.delete()) count++
            }
        }
        return count
    }
}
