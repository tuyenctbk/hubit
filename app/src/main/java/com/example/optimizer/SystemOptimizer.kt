package com.example.optimizer

import android.app.ActivityManager
import android.content.Context
import android.os.Environment
import android.os.StatFs
import com.example.R
import com.example.data.AppSettingsManager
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

    private fun localizedCtx(): Context = AppSettingsManager.wrapContextWithLocale(context)

    fun getMemoryInfo(): SystemMemoryInfo {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalRamMb = (memInfo.totalMem / (1024 * 1024)).coerceAtLeast(0L)
        val freeRamMb = (memInfo.availMem / (1024 * 1024)).coerceIn(0L, totalRamMb)
        val usedRamMb = (totalRamMb - freeRamMb).coerceAtLeast(0L)
        val ramUsagePercent = if (totalRamMb > 0L) {
            ((usedRamMb.toDouble() / totalRamMb.toDouble()) * 100).toInt().coerceIn(0, 100)
        } else {
            0
        }

        val stat = StatFs(Environment.getExternalStorageDirectory().path)
        val totalBytes = stat.totalBytes.coerceAtLeast(0L)
        val freeBytes = stat.availableBytes.coerceIn(0L, totalBytes)
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

        val totalStorageGb = Math.round((totalBytes.toDouble() / (1024 * 1024 * 1024)) * 10.0) / 10.0
        val usedStorageGb = Math.round((usedBytes.toDouble() / (1024 * 1024 * 1024)) * 10.0) / 10.0
        val freeStorageGb = Math.round((freeBytes.toDouble() / (1024 * 1024 * 1024)) * 10.0) / 10.0
        val storageUsagePercent = if (totalBytes > 0L) {
            ((usedBytes.toDouble() / totalBytes.toDouble()) * 100).toInt().coerceIn(0, 100)
        } else {
            0
        }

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
        val nowMs = System.currentTimeMillis()
        var size = 0L
        context.cacheDir?.let { size += getCleanableCacheSize(it, nowMs) }
        context.externalCacheDir?.let { size += getCleanableCacheSize(it, nowMs) }
        return size / (1024 * 1024)
    }

    private fun getCleanableCacheSize(file: File, nowMs: Long): Long {
        var size = 0L
        if (file.isDirectory) {
            file.listFiles()?.forEach { child -> size += getCleanableCacheSize(child, nowMs) }
        } else if (!isProtectedCacheFile(file, nowMs)) {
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
    suspend fun runBackgroundOptimization(
        activeDownloadPaths: Set<String> = emptySet(),
        extraDownloadRoots: List<File> = emptyList()
    ): OptimizationProgress {
        if (_optimizationProgress.value.isRunning) {
            return _optimizationProgress.value
        }

        val ctx = localizedCtx()
        val nowMs = System.currentTimeMillis()

        _optimizationProgress.value = OptimizationProgress(
            isRunning = true,
            stage = ctx.getString(R.string.opt_stage_scanning),
            progressPercent = 10,
            freedCacheMb = 0,
            freedRamMb = 0,
            filesCleaned = 0
        )
        delay(120)

        _optimizationProgress.value = _optimizationProgress.value.copy(
            stage = ctx.getString(R.string.opt_stage_analyzing),
            progressPercent = 30
        )
        delay(120)

        _optimizationProgress.value = _optimizationProgress.value.copy(
            stage = ctx.getString(R.string.opt_stage_cleaning_cache),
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
            stage = ctx.getString(R.string.opt_stage_cleaning_chunks),
            progressPercent = 75,
            freedCacheMb = freedBytes / (1024 * 1024),
            filesCleaned = cleanedFiles
        )
        val baseDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        val downloadsDir = File(baseDir, "Hubit")
        val chunkRoots = (listOf(downloadsDir) + extraDownloadRoots).distinctBy { it.absolutePath }
        chunkRoots.forEach { dir ->
            if (dir.exists()) {
                dir.walkTopDown().forEach { f ->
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
        }
        val totalFreedCacheMb = freedBytes / (1024 * 1024)

        _optimizationProgress.value = _optimizationProgress.value.copy(
            stage = ctx.getString(R.string.opt_stage_reclaiming_ram),
            progressPercent = 90
        )
        val freedRamMb = releaseRam()

        val finalResult = OptimizationProgress(
            isRunning = false,
            stage = ctx.getString(R.string.opt_stage_complete, totalFreedCacheMb, freedRamMb),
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
