package com.leovonix.app.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import java.io.File
import java.util.Locale

data class DownloadedItem(
    val id: String,
    val title: String,
    val file: File,
    val sizeFormatted: String,
    val lastModified: Long
)

data class ActiveDownload(
    val id: Long,
    val title: String,
    val bytesDownloaded: Long,
    val totalBytes: Long,
    val status: Int
) {
    val progressFraction: Float
        get() = if (totalBytes > 0) (bytesDownloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progressFraction * 100).toInt()
}

object AppDownloader {

    fun enqueueDownload(context: Context, url: String, title: String): Long {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val lower = url.lowercase()
        val ext = when {
            ".mkv" in lower -> ".mkv"
            ".webm" in lower -> ".webm"
            ".ts" in lower -> ".ts"
            else -> ".mp4"
        }
        val cleanTitle = title.replace(Regex("[^a-zA-Z0-9.-]"), "_").trim('_').ifBlank { "LEOVONIX_Video" }
        val fileName = "${cleanTitle}_${System.currentTimeMillis() % 10000}$ext"

        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "LEOVONIX")
        if (!dir.exists()) dir.mkdirs()

        val request = DownloadManager.Request(Uri.parse(url))
            .setTitle(title)
            .setDescription("LEOVONIX High-Speed Download")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "LEOVONIX/$fileName")
            .setAllowedOverMetered(true)
            .setAllowedOverRoaming(true)

        val streamHeaders = MediaRegistry.getStreamHeaders(url)
        val mergedHeaders = buildMap {
            put("User-Agent", streamHeaders["User-Agent"] ?: Network.USER_AGENT)
            streamHeaders.forEach { (k, v) -> if (v.isNotBlank()) put(k, v) }
            if (!containsKey("Cookie")) {
                val cookie = Network.cookiesForUrl(url)
                if (cookie.isNotBlank()) put("Cookie", cookie)
            }
        }
        mergedHeaders.forEach { (k, v) -> request.addRequestHeader(k, v) }

        return dm.enqueue(request)
    }

    fun getDownloadedItems(context: Context): List<DownloadedItem> {
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "LEOVONIX")
        if (!dir.exists() || !dir.isDirectory) return emptyList()

        val videoExtensions = setOf("mp4", "mkv", "webm", "avi", "ts")
        val files = dir.listFiles { file ->
            file.isFile && file.length() > 0 && file.extension.lowercase() in videoExtensions
        } ?: return emptyList()

        return files.map { file ->
            val rawName = file.nameWithoutExtension.substringBeforeLast("_")
            val displayTitle = if (rawName.isNotBlank()) rawName.replace("_", " ") else file.name
            DownloadedItem(
                id = "file:${file.absolutePath.hashCode()}",
                title = displayTitle,
                file = file,
                sizeFormatted = formatFileSize(file.length()),
                lastModified = file.lastModified()
            )
        }.sortedByDescending { it.lastModified }
    }

    fun getActiveDownloads(context: Context): List<ActiveDownload> {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val query = DownloadManager.Query().setFilterByStatus(
            DownloadManager.STATUS_RUNNING or DownloadManager.STATUS_PENDING or DownloadManager.STATUS_PAUSED
        )
        val list = mutableListOf<ActiveDownload>()
        runCatching {
            dm.query(query)?.use { cursor ->
                val idIdx = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
                val titleIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE)
                val bytesIdx = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalIdx = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val statusIdx = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)

                while (cursor.moveToNext()) {
                    val id = if (idIdx >= 0) cursor.getLong(idIdx) else 0L
                    val title = if (titleIdx >= 0) cursor.getString(titleIdx).orEmpty() else "Downloading..."
                    val bytes = if (bytesIdx >= 0) cursor.getLong(bytesIdx) else 0L
                    val total = if (totalIdx >= 0) cursor.getLong(totalIdx) else 0L
                    val status = if (statusIdx >= 0) cursor.getInt(statusIdx) else 0

                    list += ActiveDownload(
                        id = id,
                        title = title,
                        bytesDownloaded = bytes,
                        totalBytes = total,
                        status = status
                    )
                }
            }
        }
        return list
    }

    fun cancelDownload(context: Context, id: Long) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.remove(id)
    }

    fun deleteDownloadedItem(item: DownloadedItem): Boolean {
        return item.file.delete()
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
            bytes < 1024L * 1024L * 1024L -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.US, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }
}
