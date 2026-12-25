package com.example.bridge

import android.content.Context
import android.os.Environment
import android.util.Log
import com.example.data.db.ClipboardEntity
import com.example.data.db.HubItemEntity
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private data class PinAttemptState(
    val failures: Int = 0,
    val lockedUntilMs: Long = 0L
)

class LocalWebDashboardServer(
    private val context: Context,
    val port: Int = 8080,
    private val downloadDirProvider: () -> File = {
        File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "Hubit").also {
            if (!it.exists()) it.mkdirs()
        }
    },
    private val autoCategorizeProvider: () -> Boolean = { true },
    private val hubItemsProvider: () -> List<HubItemEntity> = { emptyList() },
    private val clipboardProvider: () -> List<ClipboardEntity> = { emptyList() },
    private val pinProvider: () -> String? = { null },
    private val onFileReceived: (fileName: String, filePath: String, fileSize: Long) -> Unit,
    private val onUrlReceived: (url: String) -> Unit,
    private val onClipboardReceived: (text: String) -> Unit,
    private val onRemoteKey: (key: String) -> Unit,
    private val onDeleteFile: (id: Int) -> Boolean = { false },
    private val onDeleteClipboard: (id: Int) -> Unit = {},
    private val onClearClipboard: () -> Unit = {}
) {
    private var serverSocket: ServerSocket? = null
    private var executor = Executors.newFixedThreadPool(8)
    private val pinAttempts = ConcurrentHashMap<String, PinAttemptState>()

    @Volatile
    var isRunning = false
        private set

    companion object {
        private const val MAX_HEADER_BYTES = 65536 // 64 KB
        private const val MAX_BODY_BYTES = 2 * 1024 * 1024 // 2 MB for non-upload payloads
        private const val MAX_PIN_ATTEMPTS = 5
        private const val PIN_LOCKOUT_MS = 60_000L

        internal fun parseByteRange(rangeHeader: String?, fileLength: Long): LongRange? {
            if (rangeHeader.isNullOrBlank() || fileLength <= 0L) return null
            val trimmed = rangeHeader.trim()
            if (!trimmed.startsWith("bytes=", ignoreCase = true)) return null
            val spec = trimmed.substringAfter("bytes=", "").substringBefore(",").trim()
            val dash = spec.indexOf('-')
            if (dash < 0) return null
            val startStr = spec.substring(0, dash).trim()
            val endStr = spec.substring(dash + 1).trim()

            return if (startStr.isEmpty()) {
                val suffix = endStr.toLongOrNull() ?: return null
                if (suffix <= 0L) return null
                val start = (fileLength - suffix).coerceAtLeast(0L)
                start until fileLength
            } else {
                val start = startStr.toLongOrNull() ?: return null
                val end = if (endStr.isEmpty()) fileLength - 1L else (endStr.toLongOrNull() ?: return null)
                if (start < 0L || start >= fileLength || end < start) return null
                start..end.coerceAtMost(fileLength - 1L)
            }
        }
    }

    fun start(): Boolean {
        if (isRunning) return true
        return try {
            val socket = ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(port))
            }
            serverSocket = socket
            isRunning = true
            Log.d("HubitServer", "Server started on port $port")

            Thread {
                try {
                    while (isRunning && !socket.isClosed) {
                        try {
                            val clientSocket = socket.accept()
                            executor.submit { handleClient(clientSocket) }
                        } catch (e: Exception) {
                            if (isRunning) {
                                Log.e("HubitServer", "Error accepting client connection", e)
                            }
                        }
                    }
                } finally {
                    isRunning = false
                }
            }.start()
            true
        } catch (e: Exception) {
            Log.e("HubitServer", "Error starting server socket on port $port", e)
            isRunning = false
            runCatching { serverSocket?.close() }
            serverSocket = null
            false
        }
    }

    fun stop() {
        isRunning = false
        try {
            serverSocket?.close()
            serverSocket = null
            executor.shutdownNow()
            executor = Executors.newFixedThreadPool(8)
        } catch (e: Exception) {
            Log.e("HubitServer", "Error stopping server", e)
        }
    }

    private fun handleClient(socket: Socket) {
        try {
            socket.use { s ->
                s.soTimeout = 30_000
                val input = BufferedInputStream(s.getInputStream())
                val output = s.getOutputStream()

                val headerBytes = readHeaderBytes(input) ?: return
                val headerText = String(headerBytes, Charsets.UTF_8)
                val lines = headerText.split("\r\n")
                if (lines.isEmpty()) return

                val parts = lines[0].split(" ")
                if (parts.size < 2) return

                val method = parts[0].uppercase()
                val rawTarget = parts[1]
                val path = rawTarget.substringBefore("?")
                val query = rawTarget.substringAfter("?", "")

                val headers = mutableMapOf<String, String>()
                for (i in 1 until lines.size) {
                    val line = lines[i]
                    if (line.isEmpty()) continue
                    val colonIdx = line.indexOf(":")
                    if (colonIdx > 0) {
                        val name = line.substring(0, colonIdx).trim().lowercase()
                        val value = line.substring(colonIdx + 1).trim()
                        headers[name] = value
                    }
                }

                if (method == "OPTIONS") {
                    sendHeaders(output, 200, "text/plain", 0)
                    output.flush()
                    return
                }

                val requiredPin = pinProvider()?.trim()?.takeIf { it.isNotEmpty() }
                val queryParams = parseQueryParams(query)

                when {
                    method == "GET" && (path == "/" || path.startsWith("/index")) -> {
                        val acceptLang = headers["accept-language"]?.lowercase() ?: ""
                        val defaultLang = if (acceptLang.startsWith("vi") || acceptLang.contains(",vi")) "vi" else "en"
                        val html = BridgeWebTemplate.getWebDashboardHtml(defaultLang, pinRequired = requiredPin != null)
                        val bytes = html.toByteArray(Charsets.UTF_8)
                        val providedQueryPin = queryParams["pin"]
                        val setCookiePin = if (requiredPin != null && providedQueryPin != null && pinMatches(requiredPin, providedQueryPin)) {
                            providedQueryPin
                        } else null
                        sendHtmlHeadersWithOptionalCookie(output, bytes.size.toLong(), setCookiePin)
                        output.write(bytes)
                        output.flush()
                    }
                    method == "GET" && (path == "/favicon.ico" || path == "/favicon.svg") -> {
                        val svg = BridgeWebTemplate.getFaviconSvg()
                        val bytes = svg.toByteArray(Charsets.UTF_8)
                        sendHeaders(output, 200, "image/svg+xml", bytes.size.toLong())
                        output.write(bytes)
                        output.flush()
                    }
                    method == "POST" && path == "/api/auth" -> handleAuth(s, requiredPin, headers, input, output)
                    path.startsWith("/api/") && requiredPin != null && !isAuthorized(requiredPin, headers, queryParams) -> {
                        val unauth = JSONObject()
                            .put("error", "PIN required")
                            .put("pinRequired", true)
                            .toString()
                        sendJsonResponse(output, 401, unauth)
                    }
                    method == "GET" && path == "/api/status" -> {
                        val json = JSONObject()
                            .put("status", "ok")
                            .put("running", isRunning)
                            .put("port", port)
                            .put("pinRequired", requiredPin != null)
                            .put("filesCount", hubItemsProvider().size)
                            .put("clipboardCount", clipboardProvider().size)
                        sendJsonResponse(output, 200, json.toString())
                    }
                    method == "GET" && path == "/api/files" -> handleListFiles(output)
                    method == "GET" && path == "/api/download" -> handleFileDownload(headers, queryParams, output)
                    method == "GET" && path == "/api/download-zip" -> {
                        val ids = parseIdsParam(queryParams["ids"])
                        handleBatchZipDownload(ids, output)
                    }
                    method == "POST" && path == "/api/download-zip" -> {
                        val body = readBodyString(headers, input) ?: run {
                            sendJsonResponse(output, 413, errorJson("Payload too large"))
                            return
                        }
                        val ids = runCatching {
                            val arr = JSONObject(body).optJSONArray("ids") ?: JSONArray()
                            (0 until arr.length()).mapNotNull { idx -> arr.optInt(idx, -1).takeIf { it > 0 } }
                        }.getOrDefault(emptyList())
                        handleBatchZipDownload(ids, output)
                    }
                    method == "GET" && path == "/api/clipboard" -> handleListClipboard(output)
                    method == "POST" && path == "/api/upload" -> handleUpload(headers, input, output)
                    method == "POST" && path == "/api/url" -> handleUrlSubmit(headers, input, output)
                    method == "POST" && path == "/api/clipboard" -> handleClipboardSubmit(headers, input, output)
                    method == "POST" && path == "/api/files/delete" -> handleFileDelete(headers, input, output)
                    method == "POST" && path == "/api/clipboard/delete" -> handleClipboardDelete(headers, input, output)
                    method == "POST" && path == "/api/remote" -> handleRemoteCommand(headers, input, output)
                    else -> sendJsonResponse(output, 404, errorJson("Not found"))
                }
            }
        } catch (e: Exception) {
            Log.e("HubitServer", "Error handling client request", e)
        }
    }

    private fun handleAuth(
        socket: Socket,
        requiredPin: String?,
        headers: Map<String, String>,
        input: InputStream,
        output: OutputStream
    ) {
        val body = readBodyString(headers, input) ?: run {
            sendJsonResponse(output, 413, errorJson("Payload too large"))
            return
        }
        if (requiredPin == null) {
            sendJsonResponse(output, 200, JSONObject().put("status", "ok").put("pinRequired", false).toString())
            return
        }
        val clientIp = socket.inetAddress?.hostAddress ?: "unknown"
        val now = System.currentTimeMillis()
        val state = pinAttempts[clientIp]
        if (state != null && state.lockedUntilMs > now) {
            val retryAfterSec = ((state.lockedUntilMs - now + 999L) / 1000L).coerceAtLeast(1L)
            sendJsonResponse(
                output,
                429,
                JSONObject()
                    .put("error", "Too many failed attempts")
                    .put("retryAfterSec", retryAfterSec)
                    .put("pinRequired", true)
                    .toString()
            )
            return
        }
        val provided = parsePayloadValue(body, "pin").trim()
        if (pinMatches(requiredPin, provided)) {
            pinAttempts.remove(clientIp)
            sendJsonWithCookie(output, 200, JSONObject().put("status", "ok").put("pinRequired", true).toString(), provided)
        } else {
            val prevFailures = if (state != null && state.lockedUntilMs <= now && state.failures >= MAX_PIN_ATTEMPTS) 0 else (state?.failures ?: 0)
            val nextFailures = prevFailures + 1
            if (nextFailures >= MAX_PIN_ATTEMPTS) {
                pinAttempts[clientIp] = PinAttemptState(nextFailures, now + PIN_LOCKOUT_MS)
                sendJsonResponse(
                    output,
                    429,
                    JSONObject()
                        .put("error", "Too many failed attempts")
                        .put("retryAfterSec", PIN_LOCKOUT_MS / 1000L)
                        .put("pinRequired", true)
                        .toString()
                )
            } else {
                pinAttempts[clientIp] = PinAttemptState(nextFailures, 0L)
                sendJsonResponse(
                    output,
                    401,
                    JSONObject()
                        .put("error", "Invalid PIN")
                        .put("attemptsLeft", MAX_PIN_ATTEMPTS - nextFailures)
                        .put("pinRequired", true)
                        .toString()
                )
            }
        }
    }

    private fun handleListFiles(output: OutputStream) {
        val arr = JSONArray()
        hubItemsProvider().forEach { item ->
            val isLocal = !item.pathOrUrl.startsWith("http://") && !item.pathOrUrl.startsWith("https://")
            val localFile = if (isLocal) File(item.pathOrUrl) else null
            val exists = localFile != null && localFile.exists() && localFile.isFile
            val size = if (item.fileSize > 0) item.fileSize else (localFile?.length() ?: 0L)
            arr.put(
                JSONObject()
                    .put("id", item.id)
                    .put("title", item.title)
                    .put("type", item.type)
                    .put("size", size)
                    .put("source", item.receivedSource)
                    .put("status", item.status)
                    .put("downloadable", exists)
                    .put("timestamp", item.timestamp)
            )
        }
        sendJsonResponse(output, 200, JSONObject().put("status", "success").put("files", arr).toString())
    }

    private fun handleListClipboard(output: OutputStream) {
        val arr = JSONArray()
        clipboardProvider().take(30).forEach { clip ->
            arr.put(
                JSONObject()
                    .put("id", clip.id)
                    .put("content", clip.content)
                    .put("senderName", clip.senderName)
                    .put("timestamp", clip.timestamp)
            )
        }
        sendJsonResponse(output, 200, JSONObject().put("status", "success").put("items", arr).toString())
    }

    private fun handleUrlSubmit(headers: Map<String, String>, input: InputStream, output: OutputStream) {
        val body = readBodyString(headers, input) ?: run {
            sendJsonResponse(output, 413, errorJson("Payload too large"))
            return
        }
        val url = parsePayloadValue(body, "url").trim()
        if (url.isNotEmpty() && (url.startsWith("http://") || url.startsWith("https://"))) {
            onUrlReceived(url)
            sendJsonResponse(output, 200, JSONObject().put("status", "success").put("url", url).toString())
        } else {
            sendJsonResponse(output, 400, errorJson("Invalid or empty URL"))
        }
    }

    private fun handleClipboardSubmit(headers: Map<String, String>, input: InputStream, output: OutputStream) {
        val body = readBodyString(headers, input) ?: run {
            sendJsonResponse(output, 413, errorJson("Payload too large"))
            return
        }
        val text = parsePayloadValue(body, "text")
        if (text.isNotEmpty()) {
            onClipboardReceived(text)
            sendJsonResponse(output, 200, JSONObject().put("status", "success").put("text", text).toString())
        } else {
            sendJsonResponse(output, 400, errorJson("Empty text"))
        }
    }

    private fun handleFileDelete(headers: Map<String, String>, input: InputStream, output: OutputStream) {
        val body = readBodyString(headers, input) ?: run {
            sendJsonResponse(output, 413, errorJson("Payload too large"))
            return
        }
        val id = runCatching { JSONObject(body).optInt("id", -1) }.getOrDefault(-1)
        if (id <= 0) {
            sendJsonResponse(output, 400, errorJson("Invalid file id"))
            return
        }
        if (onDeleteFile(id)) {
            sendJsonResponse(output, 200, JSONObject().put("status", "deleted").put("id", id).toString())
        } else {
            sendJsonResponse(output, 404, errorJson("File not found"))
        }
    }

    private fun handleClipboardDelete(headers: Map<String, String>, input: InputStream, output: OutputStream) {
        val body = readBodyString(headers, input) ?: run {
            sendJsonResponse(output, 413, errorJson("Payload too large"))
            return
        }
        val obj = runCatching { JSONObject(body) }.getOrNull() ?: run {
            sendJsonResponse(output, 400, errorJson("Invalid JSON"))
            return
        }
        if (obj.optBoolean("all", false)) {
            onClearClipboard()
            sendJsonResponse(output, 200, JSONObject().put("status", "cleared").toString())
        } else {
            val id = obj.optInt("id", -1)
            if (id <= 0) {
                sendJsonResponse(output, 400, errorJson("Invalid clipboard id"))
                return
            }
            onDeleteClipboard(id)
            sendJsonResponse(output, 200, JSONObject().put("status", "deleted").put("id", id).toString())
        }
    }

    private fun handleRemoteCommand(headers: Map<String, String>, input: InputStream, output: OutputStream) {
        val body = readBodyString(headers, input) ?: run {
            sendJsonResponse(output, 413, errorJson("Payload too large"))
            return
        }
        val key = parsePayloadValue(body, "key").uppercase()
        val allowedKeys = setOf("UP", "DOWN", "LEFT", "RIGHT", "ENTER", "BACK", "HOME", "MUTE", "VOL_UP", "VOL_DOWN", "MENU")
        if (key in allowedKeys) {
            onRemoteKey(key)
            sendJsonResponse(output, 200, JSONObject().put("status", "success").put("key", key).toString())
        } else {
            sendJsonResponse(output, 400, errorJson("Invalid remote key"))
        }
    }

    private fun handleFileDownload(headers: Map<String, String>, params: Map<String, String>, output: OutputStream) {
        val id = params["id"]?.toIntOrNull() ?: run {
            sendJsonResponse(output, 400, errorJson("Missing file id"))
            return
        }
        val canonical = resolveDownloadableFile(id) ?: run {
            sendJsonResponse(output, 404, errorJson("File not found"))
            return
        }

        val totalLength = canonical.length()
        val mimeType = guessMimeType(canonical.name)
        val safeDownloadName = canonical.name.replace(Regex("[\"\\r\\n]"), "_")
        val encodedName = runCatching { URLEncoder.encode(safeDownloadName, "UTF-8").replace("+", "%20") }.getOrDefault(safeDownloadName)
        val dispositionType = if (params["inline"] == "1") "inline" else "attachment"
        val rangeHeader = headers["range"]

        if (!rangeHeader.isNullOrBlank()) {
            val range = parseByteRange(rangeHeader, totalLength)
            if (range == null) {
                val errHeader = "HTTP/1.1 416 Range Not Satisfiable\r\n" +
                    "Content-Range: bytes */$totalLength\r\n" +
                    "Content-Length: 0\r\n" +
                    "Access-Control-Allow-Origin: *\r\n" +
                    "Connection: close\r\n\r\n"
                output.write(errHeader.toByteArray(Charsets.UTF_8))
                output.flush()
                return
            }
            val partLen = (range.last - range.first) + 1L
            val header = StringBuilder()
                .append("HTTP/1.1 206 Partial Content\r\n")
                .append("Content-Type: $mimeType\r\n")
                .append("Accept-Ranges: bytes\r\n")
                .append("Content-Range: bytes ${range.first}-${range.last}/$totalLength\r\n")
                .append("Content-Length: $partLen\r\n")
                .append("Content-Disposition: $dispositionType; filename=\"$safeDownloadName\"; filename*=UTF-8''$encodedName\r\n")
                .append("Access-Control-Allow-Origin: *\r\n")
                .append("Connection: close\r\n\r\n")
            output.write(header.toString().toByteArray(Charsets.UTF_8))
            RandomAccessFile(canonical, "r").use { raf ->
                raf.seek(range.first)
                val buffer = ByteArray(32768)
                var remaining = partLen
                while (remaining > 0L) {
                    val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                    val read = raf.read(buffer, 0, toRead)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    remaining -= read
                }
            }
            output.flush()
            return
        }

        val header = StringBuilder()
            .append("HTTP/1.1 200 OK\r\n")
            .append("Content-Type: $mimeType\r\n")
            .append("Accept-Ranges: bytes\r\n")
            .append("Content-Length: $totalLength\r\n")
            .append("Content-Disposition: $dispositionType; filename=\"$safeDownloadName\"; filename*=UTF-8''$encodedName\r\n")
            .append("Access-Control-Allow-Origin: *\r\n")
            .append("Connection: close\r\n\r\n")
        output.write(header.toString().toByteArray(Charsets.UTF_8))

        FileInputStream(canonical).use { fis ->
            val buffer = ByteArray(32768)
            var read: Int
            while (fis.read(buffer).also { read = it } != -1) {
                output.write(buffer, 0, read)
            }
        }
        output.flush()
    }

    private fun handleBatchZipDownload(ids: List<Int>, output: OutputStream) {
        if (ids.isEmpty()) {
            sendJsonResponse(output, 400, errorJson("No file ids provided"))
            return
        }
        val files = ids.distinct().mapNotNull { resolveDownloadableFile(it) }
        if (files.isEmpty()) {
            sendJsonResponse(output, 404, errorJson("No valid local files found"))
            return
        }

        val tempZip = File.createTempFile("hubit_batch_", ".zip", context.cacheDir)
        try {
            val usedNames = mutableSetOf<String>()
            ZipOutputStream(FileOutputStream(tempZip)).use { zos ->
                val buffer = ByteArray(32768)
                files.forEach { file ->
                    val entryName = uniqueZipEntryName(file.name, usedNames)
                    usedNames.add(entryName)
                    zos.putNextEntry(ZipEntry(entryName))
                    FileInputStream(file).use { fis ->
                        var read: Int
                        while (fis.read(buffer).also { read = it } != -1) {
                            zos.write(buffer, 0, read)
                        }
                    }
                    zos.closeEntry()
                }
            }

            val header = StringBuilder()
                .append("HTTP/1.1 200 OK\r\n")
                .append("Content-Type: application/zip\r\n")
                .append("Content-Length: ${tempZip.length()}\r\n")
                .append("Content-Disposition: attachment; filename=\"hubit-files.zip\"\r\n")
                .append("Access-Control-Allow-Origin: *\r\n")
                .append("Connection: close\r\n\r\n")
            output.write(header.toString().toByteArray(Charsets.UTF_8))
            FileInputStream(tempZip).use { fis ->
                val buffer = ByteArray(32768)
                var read: Int
                while (fis.read(buffer).also { read = it } != -1) {
                    output.write(buffer, 0, read)
                }
            }
            output.flush()
        } finally {
            runCatching { tempZip.delete() }
        }
    }

    private fun uniqueZipEntryName(original: String, usedNames: Set<String>): String {
        val clean = original.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "file" }
        if (clean !in usedNames) return clean
        val dot = clean.lastIndexOf('.')
        val stem = if (dot > 0) clean.substring(0, dot) else clean
        val ext = if (dot > 0) clean.substring(dot) else ""
        var index = 2
        while (true) {
            val candidate = "$stem ($index)$ext"
            if (candidate !in usedNames) return candidate
            index++
        }
    }

    private fun resolveDownloadableFile(id: Int): File? {
        val item = hubItemsProvider().firstOrNull { it.id == id } ?: return null
        if (item.pathOrUrl.startsWith("http://") || item.pathOrUrl.startsWith("https://")) return null
        val file = File(item.pathOrUrl)
        if (!file.exists() || !file.isFile) return null
        val canonical = runCatching { file.canonicalFile }.getOrNull() ?: return null
        return canonical.takeIf { it.canRead() }
    }

    private fun parseIdsParam(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 }
    }

    private fun readHeaderBytes(input: InputStream): ByteArray? {
        val baos = ByteArrayOutputStream()
        var matchCount = 0
        while (baos.size() < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b == -1) {
                if (baos.size() == 0) return null
                break
            }
            baos.write(b)
            if ((matchCount == 0 || matchCount == 2) && b == '\r'.code) {
                matchCount++
            } else if ((matchCount == 1 || matchCount == 3) && b == '\n'.code) {
                matchCount++
                if (matchCount == 4) break
            } else {
                matchCount = if (b == '\r'.code) 1 else 0
            }
        }
        return baos.toByteArray()
    }

    private fun handleUpload(headers: Map<String, String>, input: InputStream, output: OutputStream) {
        try {
            val filenameHeader = headers["x-file-name"]
            val rawName = if (!filenameHeader.isNullOrEmpty()) {
                runCatching { URLDecoder.decode(filenameHeader, "UTF-8") }.getOrDefault(filenameHeader)
            } else {
                "Hubit_Received_${System.currentTimeMillis()}.bin"
            }

            val baseOnly = rawName.substringAfterLast('/').substringAfterLast('\\')
            val safeFileName = baseOnly.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank {
                "Hubit_Received_${System.currentTimeMillis()}.bin"
            }

            val baseDir = downloadDirProvider()
            val targetDir = if (autoCategorizeProvider()) resolveCategoryDir(baseDir, safeFileName) else baseDir
            if (!targetDir.exists()) targetDir.mkdirs()

            val outputFile = uniqueFile(targetDir, safeFileName)
            val contentLength = headers["content-length"]?.toLongOrNull() ?: -1L
            var bytesReadTotal = 0L

            FileOutputStream(outputFile).use { fos ->
                val buffer = ByteArray(32768)
                var read: Int
                if (contentLength >= 0) {
                    var remaining = contentLength
                    while (remaining > 0) {
                        val toRead = if (remaining < buffer.size) remaining.toInt() else buffer.size
                        read = input.read(buffer, 0, toRead)
                        if (read == -1) break
                        fos.write(buffer, 0, read)
                        bytesReadTotal += read
                        remaining -= read
                    }
                } else {
                    while (input.read(buffer).also { read = it } != -1) {
                        fos.write(buffer, 0, read)
                        bytesReadTotal += read
                    }
                }
                fos.flush()
            }

            if (contentLength > 0 && bytesReadTotal < contentLength) {
                runCatching { outputFile.delete() }
                sendJsonResponse(output, 400, errorJson("Incomplete upload"))
                return
            }

            onFileReceived(outputFile.name, outputFile.absolutePath, bytesReadTotal)
            val json = JSONObject()
                .put("status", "success")
                .put("message", "File uploaded successfully")
                .put("file", outputFile.name)
                .put("size", bytesReadTotal)
            sendJsonResponse(output, 200, json.toString())
        } catch (e: Exception) {
            Log.e("HubitServer", "Upload error", e)
            sendJsonResponse(output, 500, errorJson(e.localizedMessage ?: "Upload failed"))
        }
    }

    private fun resolveCategoryDir(baseDir: File, fileName: String): File {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "apk" -> File(baseDir, "APK")
            "mp4", "mkv", "avi", "mov", "webm", "ts" -> File(baseDir, "Video")
            "mp3", "m4a", "flac", "wav", "aac", "ogg" -> File(baseDir, "Music")
            "jpg", "jpeg", "png", "webp", "gif" -> File(baseDir, "Images")
            else -> baseDir
        }
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        val candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val dot = fileName.lastIndexOf('.')
        val stem = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        return File(dir, "${stem}_${System.currentTimeMillis()}$ext")
    }

    private fun readBodyString(headers: Map<String, String>, input: InputStream): String? {
        val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
        if (contentLength <= 0) return ""
        if (contentLength > MAX_BODY_BYTES) return null
        val bytes = ByteArray(contentLength)
        var totalRead = 0
        while (totalRead < contentLength) {
            val read = input.read(bytes, totalRead, contentLength - totalRead)
            if (read == -1) break
            totalRead += read
        }
        return String(bytes, 0, totalRead, Charsets.UTF_8)
    }

    private fun parsePayloadValue(body: String, key: String): String {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return ""
        if (trimmed.startsWith("{")) {
            return runCatching {
                val obj = JSONObject(trimmed)
                if (obj.has(key) && !obj.isNull(key)) obj.get(key).toString() else ""
            }.getOrDefault("")
        }
        if (trimmed.contains("$key=")) {
            return parseQueryParams(trimmed)[key] ?: ""
        }
        return ""
    }

    private fun parseQueryParams(query: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        if (query.isBlank()) return map
        query.split("&").forEach { part ->
            val idx = part.indexOf('=')
            if (idx > 0) {
                val k = runCatching { URLDecoder.decode(part.substring(0, idx), "UTF-8") }.getOrDefault(part.substring(0, idx))
                val v = runCatching { URLDecoder.decode(part.substring(idx + 1), "UTF-8") }.getOrDefault(part.substring(idx + 1))
                map[k] = v
            }
        }
        return map
    }

    private fun guessMimeType(fileName: String): String {
        return when (fileName.substringAfterLast('.', "").lowercase()) {
            "apk" -> "application/vnd.android.package-archive"
            "mp4" -> "video/mp4"
            "mkv" -> "video/x-matroska"
            "avi" -> "video/x-msvideo"
            "mov" -> "video/quicktime"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            "m4a" -> "audio/mp4"
            "flac" -> "audio/flac"
            "wav" -> "audio/wav"
            "aac" -> "audio/aac"
            "ogg" -> "audio/ogg"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "pdf" -> "application/pdf"
            "txt", "log" -> "text/plain; charset=utf-8"
            else -> "application/octet-stream"
        }
    }

    private fun errorJson(message: String): String {
        return JSONObject().put("status", "error").put("message", message).toString()
    }

    private fun sendHeaders(output: OutputStream, status: Int, contentType: String, contentLength: Long) {
        val statusText = when (status) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            403 -> "Forbidden"
            404 -> "Not Found"
            413 -> "Payload Too Large"
            429 -> "Too Many Requests"
            500 -> "Internal Server Error"
            else -> "OK"
        }
        val response = StringBuilder()
            .append("HTTP/1.1 $status $statusText\r\n")
            .append("Content-Type: $contentType\r\n")
            .append("Content-Length: $contentLength\r\n")
            .append("Access-Control-Allow-Origin: *\r\n")
            .append("Access-Control-Allow-Headers: *\r\n")
            .append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
            .append("Connection: close\r\n\r\n")
        output.write(response.toString().toByteArray(Charsets.UTF_8))
    }

    private fun sendJsonResponse(output: OutputStream, code: Int, json: String) {
        val bytes = json.toByteArray(Charsets.UTF_8)
        sendHeaders(output, code, "application/json; charset=utf-8", bytes.size.toLong())
        output.write(bytes)
        output.flush()
    }

    private fun pinMatches(expected: String, provided: String): Boolean {
        return java.security.MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            provided.toByteArray(Charsets.UTF_8)
        )
    }

    private fun extractCookiePin(cookieHeader: String?): String? {
        if (cookieHeader.isNullOrBlank()) return null
        return cookieHeader.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("hubit_pin=") }
            ?.substringAfter("hubit_pin=")
            ?.trim()
    }

    private fun isAuthorized(requiredPin: String, headers: Map<String, String>, queryParams: Map<String, String>): Boolean {
        val candidate = headers["x-hubit-pin"]
            ?: queryParams["pin"]
            ?: extractCookiePin(headers["cookie"])
            ?: return false
        return pinMatches(requiredPin, candidate.trim())
    }

    private fun sendHtmlHeadersWithOptionalCookie(output: OutputStream, contentLength: Long, setCookiePin: String?) {
        val sb = StringBuilder()
            .append("HTTP/1.1 200 OK\r\n")
            .append("Content-Type: text/html; charset=utf-8\r\n")
            .append("Content-Length: $contentLength\r\n")
            .append("Access-Control-Allow-Origin: *\r\n")
            .append("Cache-Control: no-store\r\n")
        if (!setCookiePin.isNullOrBlank()) {
            sb.append("Set-Cookie: hubit_pin=$setCookiePin; Path=/; SameSite=Strict\r\n")
        }
        sb.append("Connection: close\r\n\r\n")
        output.write(sb.toString().toByteArray(Charsets.UTF_8))
    }

    private fun sendJsonWithCookie(output: OutputStream, statusCode: Int, jsonBody: String, cookiePin: String) {
        val bytes = jsonBody.toByteArray(Charsets.UTF_8)
        val statusText = if (statusCode == 200) "OK" else "Error"
        val header = StringBuilder()
            .append("HTTP/1.1 $statusCode $statusText\r\n")
            .append("Content-Type: application/json; charset=utf-8\r\n")
            .append("Content-Length: ${bytes.size}\r\n")
            .append("Access-Control-Allow-Origin: *\r\n")
            .append("Set-Cookie: hubit_pin=$cookiePin; Path=/; SameSite=Strict\r\n")
            .append("Connection: close\r\n\r\n")
        output.write(header.toString().toByteArray(Charsets.UTF_8))
        output.write(bytes)
        output.flush()
    }
}
