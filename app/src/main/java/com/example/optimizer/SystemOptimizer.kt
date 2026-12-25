package com.example.optimizer

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import com.example.R
import com.example.data.model.SystemMemoryInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

data class OptimizationProgress(
    val isRunning: Boolean = false,
    val stage: String = "",
    val progressPercent: Int = 0,
    val freedCacheMb: Long = 0L,
    val freedRamMb: Long = 0L,
    val filesCleaned: Int = 0,
    val isCompleted: Boolean = false
)

class SystemOptimizer(private val context: Context) {

    private val _optimizationProgress = MutableStateFlow(OptimizationProgress())
    val optimizationProgress = _optimizationProgress.asStateFlow()

    companion object {
        private const val ACTIVE_STREAM_GRACE_MS = 30 * 60 * 1000L
        private const val ACTIVE_CACHE_GRACE_MS = 10 * 60 * 1000L
        private const val ACTIVE_PART_GRACE_MS = 5 * 60 * 1000L

        internal fun isPartialChunkFile(file: File): Boolean {
            if (!file.isFile) return false
            val name = file.name.lowercase()
            return name.endsWith(".tmp") ||
                name.endsWith(".download") ||
                name.endsWith(".part") ||
                name.contains(".part")
        }

        internal fun isProtectedCacheFile(file: File, nowMs: Long): Boolean {
            if (!file.isFile) return false
            val ageMs = (nowMs - file.lastModified()).coerceAtLeast(0L)
            if (file.name.startsWith("stream_") && ageMs < ACTIVE_STREAM_GRACE_MS) {
                return true
            }
            return ageMs < ACTIVE_CACHE_GRACE_MS
        }
    }

    fun getMemoryInfo(): SystemMemoryInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalRamMb = memInfo.totalMem / (1024 * 1024)
        val freeRamMb = memInfo.availMem / (1024 * 1024)
        val usedRamMb = totalRamMb - freeRamMb
        val ramUsagePercent = ((usedRamMb.toDouble() / totalRamMb.toDouble()) * 100).toInt()

        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        val totalBytes = stat.totalBytes
        val freeBytes = stat.availableBytes
        val usedBytes = totalBytes - freeBytes

        val totalStorageGb = Math.round((totalBytes.toDouble() / (1024 * 1024 * 1024)) * 10.0) / 10.0
        val usedStorageGb = Math.round((usedBytes.toDouble() / (1024 * 1024 * 1024)) * 10.0) / 10.0
        val freeStorageGb = Math.round((freeBytes.toDouble() / (1024 * 1024 * 1024)) * 10.0) / 10.0
        val storageUsagePercent = ((usedBytes.toDouble() / totalBytes.toDouble()) * 100).toInt()

        val cacheSizeMb = calculateCacheSizeMb()

        return SystemMemoryInfo(
            totalRamMb = totalRamMb,
            usedRamMb = usedRamMb,
            freeRamMb = freeRamMb,
            ramUsagePercent = ramUsagePercent,
            totalStorageGb = totalStorageGb,
            usedStorageGb = usedStorageGb,
            freeStorageGb = freeStorageGb,
            storageUsagePercent = storageUsagePercent,
            cacheSizeMb = cacheSizeMb
        )
    }

    private fun calculateCacheSizeMb(): Long {
        var size = 0L
        context.cacheDir?.let { size += getFolderSize(it) }
        context.externalCacheDir?.let { size += getFolderSize(it) }
        return size / (1024 * 1024)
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

    fun releaseRam(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        System.gc()
        val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        return ((after.availMem - before.availMem) / (1024 * 1024)).coerceAtLeast(0L)
    }

    fun cleanDeepCache(): Long {
        val nowMs = System.currentTimeMillis()
        var freedBytes = 0L
        context.cacheDir?.let {
            val result = deleteStaleCacheContent(it, nowMs)
            freedBytes += result.first
        }
        context.externalCacheDir?.let {
            val result = deleteStaleCacheContent(it, nowMs)
            freedBytes += result.first
        }
        return freedBytes / (1024 * 1024)
    }

    private fun deleteStaleCacheContent(dir: File, nowMs: Long): Pair<Long, Int> {
        var freedBytes = 0L
        var count = 0
        if (dir.isDirectory) {
            dir.listFiles()?.forEach { child ->
                if (child.isDirectory) {
                    val sub = deleteStaleCacheContent(child, nowMs)
                    freedBytes += sub.first
                    count += sub.second
                    if (child.listFiles().isNullOrEmpty() && child.delete()) {
                        count++
                    }
                } else if (!isProtectedCacheFile(child, nowMs)) {
                    val len = child.length()
                    if (child.delete()) {
                        freedBytes += len
                        count++
                    }
                }
            }
        }
        return freedBytes to count
    }

    /**
     * Executes background optimization cleaning stale app cache and orphaned partial download chunks
     * while protecting active stream/download buffers and reporting localized progress updates.
     */
    suspend fun runBackgroundOptimization(activeDownloadPaths: Set<String> = emptySet()): OptimizationProgress {
        if (_optimizationProgress.value.isRunning) {
            return _optimizationProgress.value
        }

        val nowMs = System.currentTimeMillis()

        _optimizationProgress.value = OptimizationProgress(
            isRunning = true,
            stage = context.getString(R.string.opt_stage_scanning),
            progressPercent = 10,
            freedCacheMb = 0,
            freedRamMb = 0,
            filesCleaned = 0
        )
        delay(120)

        _optimizationProgress.value = _optimizationProgress.value.copy(
            stage = context.getString(R.string.opt_stage_analyzing),
            progressPercent = 30
        )
        delay(120)

        _optimizationProgress.value = _optimizationProgress.value.copy(
            stage = context.getString(R.string.opt_stage_cleaning_cache),
            progressPercent = 55
        )
        var cleanedFiles = 0
        var freedBytes = 0L
        context.cacheDir?.let {
            val res = deleteStaleCacheContent(it, nowMs)
            freedBytes += res.first
            cleanedFiles += res.second
        }
        context.externalCacheDir?.let {
            val res = deleteStaleCacheContent(it, nowMs)
            freedBytes += res.first
            cleanedFiles += res.second
        }

        _optimizationProgress.value = _optimizationProgress.value.copy(
            stage = context.getString(R.string.opt_stage_cleaning_chunks),
            progressPercent = 75,
            freedCacheMb = freedBytes / (1024 * 1024),
            filesCleaned = cleanedFiles
        )
        val downloadsDir = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Hubit")
        if (downloadsDir.exists()) {
            downloadsDir.walkTopDown().forEach { f ->
                if (isPartialChunkFile(f)) {
                    val isActive = activeDownloadPaths.any { active ->
                        f.absolutePath.startsWith(active)
                    }
                    val ageMs = (nowMs - f.lastModified()).coerceAtLeast(0L)
                    if (!isActive && ageMs >= ACTIVE_PART_GRACE_MS) {
                        val len = f.length()
                        if (f.delete()) {
                            freedBytes += len
                            cleanedFiles++
                        }
                    }
                }
            }
        }
        val totalFreedCacheMb = freedBytes / (1024 * 1024)

        _optimizationProgress.value = _optimizationProgress.value.copy(
            stage = context.getString(R.string.opt_stage_reclaiming_ram),
            progressPercent = 90
        )
        val freedRamMb = releaseRam()

        val finalResult = OptimizationProgress(
            isRunning = false,
            stage = context.getString(R.string.opt_stage_complete, totalFreedCacheMb, freedRamMb),
            progressPercent = 100,
            freedCacheMb = totalFreedCacheMb,
            freedRamMb = freedRamMb,
            filesCleaned = cleanedFiles,
            isCompleted = true
        )
        _optimizationProgress.value = finalResult
        return finalResult
    }

    fun dismissProgress() {
        _optimizationProgress.value = OptimizationProgress()
    }
}
