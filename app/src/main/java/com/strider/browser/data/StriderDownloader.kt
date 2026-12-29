package com.strider.browser.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Base64
import android.webkit.MimeTypeMap
import android.webkit.URLUtil
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.strider.browser.model.DownloadItem
import com.strider.browser.model.DownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.util.Locale

/**
 * Lightweight built-in HTTP/HTTPS/data download engine using Scoped Storage (`MediaStore.Downloads`,
 * zero storage permissions required on Android 10+). Supports pause/resume via HTTP `Range` headers,
 * redirects across protocols, live progress & speed reporting, and atomic publish on completion.
 */
object StriderDownloader {

    private const val MAX_REDIRECTS = 6
    private const val BUFFER_SIZE = 16 * 1024
    private const val PROGRESS_INTERVAL_MS = 220L
    const val DEFAULT_FOLDER_LABEL = "Downloads"
    private const val RELATIVE_DIR = "Download"

    private fun partialDir(context: Context): File =
        File(context.cacheDir, "partial_downloads").apply { mkdirs() }

    fun partialFile(context: Context, id: String): File =
        File(partialDir(context), "$id.part")

    fun deletePartial(context: Context, id: String) {
        val deleted = runCatching { partialFile(context, id).delete() }
        if (deleted.isFailure) { /* ignore */ }
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .trimEnd('.')
        return cleaned.ifBlank { "download_${System.currentTimeMillis()}" }.take(120)
    }

    fun formatTreeUriLabel(treeUri: Uri): String {
        val raw = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return treeUri.lastPathSegment?.takeIf { it.isNotBlank() } ?: "Custom folder"
        val volume = raw.substringBefore(':', "")
        val relPath = raw.substringAfter(':', raw).trim('/')
        return when {
            relPath.isBlank() -> if (volume.equals("primary", true)) "Internal storage" else volume
            relPath.equals("Download", true) -> DEFAULT_FOLDER_LABEL
            relPath.startsWith("Download/", true) -> "$DEFAULT_FOLDER_LABEL/${relPath.substring(9)}"
            volume.equals("primary", true) -> relPath
            else -> "SD Card/$relPath"
        }
    }

    private fun extractContentDispositionFileName(contentDisposition: String?): String? {
        if (contentDisposition.isNullOrBlank()) return null
        // 1. RFC 5987 / RFC 6266: filename*=UTF-8''percent-encoded-name
        val extRegex = Regex("filename\\*\\s*=\\s*(?:[A-Za-z0-9_-]+)?'[^']*'([^;\\r\\n]+)", RegexOption.IGNORE_CASE)
        extRegex.find(contentDisposition)?.groupValues?.getOrNull(1)?.trim()?.trim('"')?.let { raw ->
            val decoded = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            if (decoded.isNotBlank()) return decoded.substringAfterLast('/').substringAfterLast('\\')
        }
        // 2. Quoted: filename="name with spaces.zip"
        val quotedRegex = Regex("filename\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
        quotedRegex.find(contentDisposition)?.groupValues?.getOrNull(1)?.trim()?.let { raw ->
            val decoded = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            if (decoded.isNotBlank()) return decoded.substringAfterLast('/').substringAfterLast('\\')
        }
        // 3. Unquoted: filename=name.zip
        val plainRegex = Regex("filename\\s*=\\s*([^;\\r\\n]+)", RegexOption.IGNORE_CASE)
        plainRegex.find(contentDisposition)?.groupValues?.getOrNull(1)?.trim()?.trim('"')?.let { raw ->
            val decoded = runCatching { URLDecoder.decode(raw, "UTF-8") }.getOrDefault(raw)
            if (decoded.isNotBlank()) return decoded.substringAfterLast('/').substringAfterLast('\\')
        }
        return null
    }

    private fun extractUrlPathFileName(url: String): String? {
        val path = runCatching { Uri.parse(url).path }.getOrNull() ?: return null
        val segment = path.substringAfterLast('/').trim()
        if (segment.isBlank()) return null
        val decoded = runCatching { URLDecoder.decode(segment, "UTF-8") }.getOrDefault(segment)
        return decoded.takeIf { it.isNotBlank() && it != "." && it != ".." }
    }

    fun guessFileName(url: String, contentDisposition: String?, mimeType: String?): String {
        if (url.startsWith("data:", ignoreCase = true)) {
            val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType ?: "") ?: "bin"
            return "file_${System.currentTimeMillis()}.$ext"
        }
        // Prefer RFC 6266 Content-Disposition filename verbatim (fixes GitHub .zip -> .bin truncation).
        extractContentDispositionFileName(contentDisposition)?.let { dispName ->
            return sanitizeFileName(dispName)
        }
        // Next prefer the full decoded URL path segment whenever it already has an extension.
        extractUrlPathFileName(url)?.let { pathName ->
            val ext = pathName.substringAfterLast('.', "")
            if (ext.isNotEmpty() && ext.length in 1..10 && ext.all { it.isLetterOrDigit() }) {
                return sanitizeFileName(pathName)
            }
        }
        val guessed = runCatching {
            URLUtil.guessFileName(url, contentDisposition, mimeType)
        }.getOrNull() ?: "download"
        return sanitizeFileName(guessed)
    }

    fun resolveMimeType(fileName: String, rawMime: String?): String {
        val clean = rawMime?.substringBefore(';')?.trim()?.lowercase(Locale.ROOT)
        if (!clean.isNullOrBlank() && clean != "application/octet-stream" && clean != "binary/octet-stream") {
            return clean
        }
        val ext = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext.isNotEmpty()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
        }
        return "application/octet-stream"
    }

    suspend fun download(
        context: Context,
        item: DownloadItem,
        customTreeUri: String = "",
        onProgress: (downloaded: Long, total: Long, speedBytesPerSec: Long, mime: String, fileName: String) -> Unit,
    ): DownloadItem {
        // Handle inline data: URLs immediately without network access.
        if (item.url.startsWith("data:", ignoreCase = true)) {
            val saved = saveDataUrl(context, item, customTreeUri)
            return if (saved != null) saved else item.copy(
                status = DownloadStatus.FAILED,
                speedBytesPerSec = 0L,
                errorMessage = "Invalid data URL",
            )
        }

        val partFile = partialFile(context, item.id)
        var existingBytes = if (partFile.exists()) partFile.length() else 0L
        var currentUrl = item.url
        var conn: HttpURLConnection? = null

        try {
            var hops = 0
            while (hops < MAX_REDIRECTS) {
                currentCoroutineContext().ensureActive()
                conn?.disconnect()
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    if (item.userAgent.isNotBlank()) setRequestProperty("User-Agent", item.userAgent)
                    if (item.cookie.isNotBlank()) setRequestProperty("Cookie", item.cookie)
                    if (item.referer.isNotBlank()) setRequestProperty("Referer", item.referer)
                    if (existingBytes > 0L) setRequestProperty("Range", "bytes=$existingBytes-")
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location") ?: break
                    currentUrl = URL(URL(currentUrl), location).toString()
                    hops++
                    continue
                }
                break
            }

            val finalConn = conn ?: return item.copy(
                status = DownloadStatus.FAILED,
                speedBytesPerSec = 0L,
                errorMessage = "Could not open connection",
            )
            val code = finalConn.responseCode

            // If server doesn't accept Range for the saved offset, restart cleanly from 0.
            if (code == 416 && existingBytes > 0L) {
                finalConn.disconnect()
                partFile.delete()
                return download(context, item.copy(downloadedBytes = 0L), customTreeUri, onProgress)
            }

            if (code !in 200..299) {
                return item.copy(
                    status = DownloadStatus.FAILED,
                    speedBytesPerSec = 0L,
                    errorMessage = "HTTP $code ${finalConn.responseMessage.orEmpty()}".trim(),
                )
            }

            val isResume = code == 206 && existingBytes > 0L
            if (!isResume) {
                existingBytes = 0L
                if (partFile.exists()) partFile.delete()
            }

            val contentLength = finalConn.contentLengthLong
            val totalBytes = when {
                isResume && contentLength > 0L -> existingBytes + contentLength
                !isResume && contentLength > 0L -> contentLength
                else -> item.totalBytes
            }

            val headerMime = finalConn.contentType
            val disposition = finalConn.getHeaderField("Content-Disposition")
            val resolvedName = when {
                !disposition.isNullOrBlank() -> guessFileName(currentUrl, disposition, headerMime)
                item.fileName.endsWith(".bin", true) -> {
                    val fromFinal = guessFileName(currentUrl, null, headerMime)
                    if (!fromFinal.endsWith(".bin", true)) fromFinal else item.fileName
                }
                else -> item.fileName
            }
            val resolvedMime = resolveMimeType(resolvedName, headerMime ?: item.mimeType)

            var downloaded = existingBytes
            var lastTick = System.currentTimeMillis()
            var bytesSinceTick = 0L
            val buffer = ByteArray(BUFFER_SIZE)

            finalConn.inputStream.use { input ->
                FileOutputStream(partFile, isResume).use { output ->
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        bytesSinceTick += read

                        val now = System.currentTimeMillis()
                        val elapsed = now - lastTick
                        if (elapsed >= PROGRESS_INTERVAL_MS) {
                            val speed = (bytesSinceTick * 1000L) / elapsed.coerceAtLeast(1L)
                            onProgress(downloaded, totalBytes, speed, resolvedMime, resolvedName)
                            lastTick = now
                            bytesSinceTick = 0L
                        }
                    }
                    output.flush()
                }
            }

            onProgress(downloaded, totalBytes.takeIf { it > 0L } ?: downloaded, 0L, resolvedMime, resolvedName)
            val publishedUri = publishFile(context, partFile, resolvedName, resolvedMime, customTreeUri)
            partFile.delete()

            return if (publishedUri != null) {
                item.copy(
                    fileName = resolvedName,
                    mimeType = resolvedMime,
                    downloadedBytes = downloaded,
                    totalBytes = if (totalBytes > 0L) totalBytes else downloaded,
                    speedBytesPerSec = 0L,
                    status = DownloadStatus.COMPLETED,
                    uriString = publishedUri.toString(),
                    errorMessage = "",
                )
            } else {
                item.copy(
                    fileName = resolvedName,
                    mimeType = resolvedMime,
                    downloadedBytes = downloaded,
                    totalBytes = totalBytes,
                    speedBytesPerSec = 0L,
                    status = DownloadStatus.FAILED,
                    errorMessage = "Could not save file to Downloads",
                )
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            return item.copy(
                downloadedBytes = if (partFile.exists()) partFile.length() else item.downloadedBytes,
                speedBytesPerSec = 0L,
                status = DownloadStatus.FAILED,
                errorMessage = t.localizedMessage ?: "Download failed",
            )
        } finally {
            conn?.disconnect()
        }
    }

    private fun saveDataUrl(context: Context, item: DownloadItem, customTreeUri: String): DownloadItem? {
        return runCatching {
            val comma = item.url.indexOf(',')
            if (comma < 0) return null
            val meta = item.url.substring(5, comma)
            val payload = item.url.substring(comma + 1)
            val mime = resolveMimeType(item.fileName, meta.substringBefore(';'))
            val bytes = if (meta.contains(";base64", ignoreCase = true)) {
                Base64.decode(payload, Base64.DEFAULT)
            } else {
                URLDecoder.decode(payload, "UTF-8").toByteArray(Charsets.UTF_8)
            }
            val tmp = partialFile(context, item.id)
            tmp.writeBytes(bytes)
            val uri = publishFile(context, tmp, item.fileName, mime, customTreeUri) ?: return null
            tmp.delete()
            item.copy(
                mimeType = mime,
                downloadedBytes = bytes.size.toLong(),
                totalBytes = bytes.size.toLong(),
                speedBytesPerSec = 0L,
                status = DownloadStatus.COMPLETED,
                uriString = uri.toString(),
                errorMessage = "",
            )
        }.getOrNull()
    }

    private fun publishFile(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String,
        customTreeUri: String,
    ): Uri? {
        if (customTreeUri.isNotBlank()) {
            publishToTreeUri(context, sourceFile, fileName, mimeType, Uri.parse(customTreeUri))?.let {
                return it
            }
        }
        return publishToMediaStore(context, sourceFile, fileName, mimeType)
    }

    private fun publishToTreeUri(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String,
        treeUri: Uri,
    ): Uri? {
        val resolver = context.contentResolver
        return runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            val createdUri = DocumentsContract.createDocument(
                resolver,
                parentDocUri,
                mimeType.ifBlank { "application/octet-stream" },
                sanitizeFileName(fileName),
            ) ?: return null
            runCatching {
                resolver.openOutputStream(createdUri)?.use { out ->
                    FileInputStream(sourceFile).use { input ->
                        input.copyTo(out, BUFFER_SIZE)
                    }
                } ?: error("Output stream unavailable")
                createdUri
            }.onFailure {
                runCatching { DocumentsContract.deleteDocument(resolver, createdUri) }
            }.getOrNull()
        }.getOrNull()
    }

    private fun publishToMediaStore(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String,
    ): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, sanitizeFileName(fileName))
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, RELATIVE_DIR)
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        return runCatching {
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(out, BUFFER_SIZE)
                }
            } ?: error("Output stream unavailable")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri
        }.onFailure {
            runCatching { resolver.delete(uri, null, null) }
        }.getOrNull()
    }

    fun deleteMediaEntry(context: Context, uriString: String) {
        if (uriString.isBlank()) return
        val uri = Uri.parse(uriString)
        val deleted = runCatching {
            if (DocumentsContract.isDocumentUri(context, uri)) {
                DocumentsContract.deleteDocument(context.contentResolver, uri)
            } else {
                context.contentResolver.delete(uri, null, null)
            }
        }
        if (deleted.isFailure) { /* ignore */ }
    }

    fun openFile(context: Context, item: DownloadItem): Boolean {
        if (item.uriString.isBlank()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(item.uriString), item.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun shareFile(context: Context, item: DownloadItem): Boolean {
        if (item.uriString.isBlank()) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = item.mimeType.ifBlank { "*/*" }
                putExtra(Intent.EXTRA_STREAM, Uri.parse(item.uriString))
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share ${item.fileName}").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format(Locale.US, "%.2f GB", bytes / gb)
            bytes >= mb -> String.format(Locale.US, "%.1f MB", bytes / mb)
            bytes >= kb -> String.format(Locale.US, "%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun formatSpeed(bytesPerSec: Long): String = "${formatBytes(bytesPerSec)}/s"
}

/**
 * Android system notifications for active, completed, and failed downloads.
 * Uses a low-importance channel for silent live progress and a default-importance
 * channel when a download finishes (with tap-to-open) or fails.
 */
object DownloadNotifications {
    private const val CHANNEL_PROGRESS = "strider_downloads_progress"
    private const val CHANNEL_DONE = "strider_downloads_done"

    private fun notificationId(downloadId: String): Int = 0x53440000 xor downloadId.hashCode()

    private fun canNotify(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
            ) {
                return false
            }
        }
        return true
    }

    private fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_PROGRESS) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_PROGRESS, "Active downloads", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shows progress while files are downloading."
                    setShowBadge(false)
                },
            )
        }
        if (nm.getNotificationChannel(CHANNEL_DONE) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_DONE, "Completed downloads", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "Notifies when a download finishes or fails."
                },
            )
        }
    }

    fun showProgress(context: Context, fileName: String, downloadId: String, downloaded: Long, total: Long, speed: Long) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val hasTotal = total > 0L
        val max = 100
        val current = if (hasTotal) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
        val statusText = buildString {
            append(StriderDownloader.formatBytes(downloaded))
            if (hasTotal) {
                append(" / ")
                append(StriderDownloader.formatBytes(total))
            }
            if (speed > 0L) {
                append(" · ")
                append(StriderDownloader.formatSpeed(speed))
            }
        }
        val notif = NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(fileName.ifBlank { "Downloading..." })
            .setContentText(statusText)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setProgress(max, current, !hasTotal)
            .build()
        runCatching { nm.notify(notificationId(downloadId), notif) }
    }

    fun showCompleted(context: Context, item: DownloadItem) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val openPending = if (item.uriString.isNotBlank()) {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(Uri.parse(item.uriString), item.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PendingIntent.getActivity(
                context,
                notificationId(item.id),
                viewIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        } else {
            null
        }
        val sizeText = if (item.totalBytes > 0L) "Download complete · ${StriderDownloader.formatBytes(item.totalBytes)}" else "Download complete"
        val notif = NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle(item.fileName)
            .setContentText(sizeText)
            .setAutoCancel(true)
            .setOngoing(false)
            .apply { if (openPending != null) setContentIntent(openPending) }
            .build()
        runCatching { nm.notify(notificationId(item.id), notif) }
    }

    fun showFailed(context: Context, item: DownloadItem) {
        if (!canNotify(context)) return
        ensureChannels(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val notif = NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("Download failed: ${item.fileName}")
            .setContentText(item.errorMessage.ifBlank { "Tap to retry in Downloads" })
            .setAutoCancel(true)
            .setOngoing(false)
            .build()
        runCatching { nm.notify(notificationId(item.id), notif) }
    }

    fun cancel(context: Context, downloadId: String) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        runCatching { nm.cancel(notificationId(downloadId)) }
    }
}
