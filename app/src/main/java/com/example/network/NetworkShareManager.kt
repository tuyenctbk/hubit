package com.example.network

import android.content.Context
import android.os.Build
import com.example.R
import com.example.data.AppSettingsManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.net.ftp.FTP
import org.apache.commons.net.ftp.FTPClient
import org.apache.commons.net.ftp.FTPFile
import java.io.File
import java.io.FileOutputStream
import java.time.Duration

data class NetworkShareConfig(
    val id: String = java.util.UUID.randomUUID().toString(),
    val name: String,
    val protocol: String = "FTP",
    val host: String,
    val port: Int = 21,
    val username: String = "",
    val password: String = "",
    val basePath: String = "/"
)

data class NetworkFileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val lastModified: Long,
    val protocol: String,
    val host: String,
    val port: Int
)

data class NetworkTransferState(
    val fileName: String,
    val progressPercent: Int, // -1 for indeterminate
    val isStreaming: Boolean
)

class NetworkShareManager(private val context: Context? = null) {

    private fun localizedCtx(): Context? = context?.let { AppSettingsManager.wrapContextWithLocale(it) }

    private fun errLogin(): String =
        localizedCtx()?.getString(R.string.network_err_login) ?: "FTP login failed. Check username and password."

    private fun errDirNotFound(path: String): String =
        localizedCtx()?.getString(R.string.network_err_dir_not_found, path) ?: "Directory not found: $path"

    private fun errDownloadFailed(): String =
        localizedCtx()?.getString(R.string.network_err_download_failed) ?: "Failed to download file from FTP server."

    private fun applyDataTimeout(ftp: FTPClient, millis: Long) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ftp.dataTimeout = Duration.ofMillis(millis)
        } else {
            @Suppress("DEPRECATION")
            ftp.setDataTimeout(millis.toInt())
        }
    }

    /**
     * Connect and list files from an FTP server at [currentPath].
     */
    suspend fun listFtpFiles(config: NetworkShareConfig, currentPath: String): Result<List<NetworkFileItem>> =
        withContext(Dispatchers.IO) {
            val ftp = FTPClient()
            try {
                ftp.connectTimeout = 8000
                applyDataTimeout(ftp, 8000L)
                ftp.connect(config.host, config.port)
                val user = config.username.ifBlank { "anonymous" }
                val pass = config.password.ifBlank { "anonymous" }
                val loginSuccess = ftp.login(user, pass)

                if (!loginSuccess) {
                    ftp.disconnect()
                    return@withContext Result.failure(Exception(errLogin()))
                }

                ftp.enterLocalPassiveMode()
                ftp.setFileType(FTP.BINARY_FILE_TYPE)

                val targetPath = if (currentPath.isBlank()) config.basePath.ifBlank { "/" } else currentPath
                val changed = ftp.changeWorkingDirectory(targetPath)
                if (!changed) {
                    ftp.logout()
                    ftp.disconnect()
                    return@withContext Result.failure(Exception(errDirNotFound(targetPath)))
                }

                val files: Array<FTPFile> = ftp.listFiles() ?: emptyArray()
                val items = files.filterNotNull()
                    .filter { !it.name.isNullOrBlank() && it.name != "." && it.name != ".." }
                    .map { file ->
                        val normalizedBase = if (targetPath.endsWith("/")) targetPath else "$targetPath/"
                        val fullPath = "$normalizedBase${file.name}"
                        NetworkFileItem(
                            name = file.name,
                            path = fullPath,
                            isDirectory = file.isDirectory,
                            size = file.size,
                            lastModified = file.timestamp?.timeInMillis ?: 0L,
                            protocol = config.protocol,
                            host = config.host,
                            port = config.port
                        )
                    }
                    .distinctBy { it.path }
                    .sortedWith(compareBy({ !it.isDirectory }, { it.name.lowercase() }))

                ftp.logout()
                ftp.disconnect()
                Result.success(items)
            } catch (e: Exception) {
                try {
                    if (ftp.isConnected) ftp.disconnect()
                } catch (_: Exception) {}
                Result.failure(e)
            }
        }

    /**
     * Buffer a remote FTP media file to cache for ExoPlayer playback with progress updates.
     */
    suspend fun prepareMediaForStreaming(
        config: NetworkShareConfig,
        item: NetworkFileItem,
        cacheDir: File,
        onProgress: (Int) -> Unit = {}
    ): Result<String> = withContext(Dispatchers.IO) {
        pruneOldStreamCache(cacheDir)
        val safeName = item.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val localFile = File(cacheDir, "stream_${System.currentTimeMillis()}_$safeName")
        retrieveWithProgress(config, item, localFile, onProgress)
    }

    /**
     * Download a remote FTP file permanently into the user's Hub download directory with progress updates.
     */
    suspend fun downloadFtpFile(
        config: NetworkShareConfig,
        item: NetworkFileItem,
        destDir: File,
        onProgress: (Int) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        if (!destDir.exists()) destDir.mkdirs()
        val safeName = item.name.replace(Regex("[\\\\/:*?\"<>|]"), "_")
        val localFile = uniqueDestFile(destDir, safeName)
        retrieveWithProgress(config, item, localFile, onProgress).map { File(it) }
    }

    private fun retrieveWithProgress(
        config: NetworkShareConfig,
        item: NetworkFileItem,
        localFile: File,
        onProgress: (Int) -> Unit
    ): Result<String> {
        val ftp = FTPClient()
        try {
            ftp.connectTimeout = 10000
            applyDataTimeout(ftp, 20000L)
            ftp.connect(config.host, config.port)
            val user = config.username.ifBlank { "anonymous" }
            val pass = config.password.ifBlank { "anonymous" }
            if (!ftp.login(user, pass)) {
                ftp.disconnect()
                return Result.failure(Exception(errLogin()))
            }
            ftp.enterLocalPassiveMode()
            ftp.setFileType(FTP.BINARY_FILE_TYPE)

            val totalBytes = item.size
            var downloadedBytes = 0L
            var lastReported = -2

            val inputStream = ftp.retrieveFileStream(item.path)
            if (inputStream == null) {
                ftp.logout()
                ftp.disconnect()
                return Result.failure(Exception(errDownloadFailed()))
            }

            if (totalBytes <= 0L) {
                onProgress(-1)
            } else {
                onProgress(0)
            }

            inputStream.use { input ->
                FileOutputStream(localFile).use { output ->
                    val buffer = ByteArray(32768)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        output.write(buffer, 0, read)
                        downloadedBytes += read
                        if (totalBytes > 0L) {
                            val pct = ((downloadedBytes * 100L) / totalBytes).toInt().coerceIn(0, 99)
                            if (pct != lastReported) {
                                lastReported = pct
                                onProgress(pct)
                            }
                        }
                    }
                    output.flush()
                }
            }

            val completed = ftp.completePendingCommand()
            ftp.logout()
            ftp.disconnect()

            if (!completed || !localFile.exists() || localFile.length() == 0L) {
                localFile.delete()
                return Result.failure(Exception(errDownloadFailed()))
            }
            onProgress(100)
            return Result.success(localFile.absolutePath)
        } catch (e: Exception) {
            if (localFile.exists()) localFile.delete()
            try {
                if (ftp.isConnected) ftp.disconnect()
            } catch (_: Exception) {}
            return Result.failure(e)
        }
    }

    private fun uniqueDestFile(dir: File, fileName: String): File {
        val candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dot = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var index = 1
        while (true) {
            val next = File(dir, "$base ($index)$ext")
            if (!next.exists()) return next
            index++
        }
    }

    private fun pruneOldStreamCache(cacheDir: File) {
        runCatching {
            val cutoff = System.currentTimeMillis() - 30 * 60 * 1000L
            cacheDir.listFiles { f -> f.isFile && f.name.startsWith("stream_") }
                ?.forEach { file ->
                    if (file.lastModified() < cutoff) {
                        file.delete()
                    }
                }
        }
    }
}
