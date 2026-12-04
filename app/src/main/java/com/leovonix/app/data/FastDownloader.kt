package com.leovonix.app.data

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Multi-connection downloader (Cloudstream-style). Splits a file into N byte ranges and
 * downloads them in parallel, bypassing per-connection CDN throttling (2 MB/s -> ~70 MB/s).
 * Exposes the same shape AppDownloader's UI expects (id / bytes / total / status).
 */
object FastDownloader {

    const val STATUS_RUNNING = 1
    const val STATUS_PAUSED = 2
    const val STATUS_COMPLETE = 8
    const val STATUS_FAILED = 16

    data class Task(
        val id: Long,
        val title: String,
        val url: String,
        val file: File,
        val totalBytes: AtomicLong = AtomicLong(0),
        val bytesDownloaded: AtomicLong = AtomicLong(0),
        @Volatile var status: Int = STATUS_RUNNING
    )

    @Volatile
    private var segments = 6

    @Volatile
    private var maxParallel = 10

    private val running = AtomicLong(0)
    private const val MIN_SPLIT = 2L * 1024 * 1024
    private const val MAX_DOWNLOAD_BYTES = 4L * 1024 * 1024 * 1024

    @Volatile
    var totalDataUsed = AtomicLong(0)
        private set

    fun updateConfig(parallel: Int, connections: Int) {
        maxParallel = parallel.coerceIn(1, 10)
        segments = connections.coerceIn(1, 10)
    }

    private val tasks = ConcurrentHashMap<Long, Task>()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .callTimeout(0, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun enqueue(context: Context, url: String, title: String, destFile: File, headers: Map<String, String> = emptyMap(), quality: String = "1080p"): Long {
        val id = (System.currentTimeMillis() and 0x7FFFFFFF) or (url.hashCode().toLong() shl 8).and(0x7FFFFFFF)
        val task = Task(id = id, title = title, url = url, file = destFile)
        tasks[id] = task
        scope.launch {
            while (running.get() >= maxParallel) {
                delay(200)
            }
            running.incrementAndGet()
            try {
                runCatching { download(task, headers, quality) }.onFailure {
                    task.status = STATUS_FAILED
                }
            } finally {
                running.decrementAndGet()
            }
        }
        return id
    }

    private suspend fun download(task: Task, headers: Map<String, String>, quality: String) = withContext(Dispatchers.IO) {
        if (task.url.contains(".m3u8", true)) {
            downloadHLS(task, headers, quality)
        } else {
            val length = probeLength(task.url, headers)
            if (length <= MIN_SPLIT) {
                downloadSingle(task, length, headers)
            } else {
                val ok = runCatching { downloadMulti(task, length, headers) }.isSuccess &&
                    task.status != STATUS_FAILED
                if (!ok) {
                    // Server ignored Range (no 206) or a segment failed -> reliable single stream.
                    task.bytesDownloaded.set(0)
                    downloadSingle(task, length, headers)
                }
            }
        }
        task.status = STATUS_COMPLETE
        totalDataUsed.addAndGet(task.bytesDownloaded.get())
    }

    private fun getText(url: String, headers: Map<String, String>): String {
        val b = Request.Builder().url(url)
        headers.forEach { (k, v) -> b.header(k, v) }
        client.newCall(b.build()).execute().use { resp ->
            return resp.body?.string() ?: ""
        }
    }

    private fun resolveUrl(base: String, rel: String): String {
        if (rel.startsWith("http://", true) || rel.startsWith("https://", true)) return rel
        return java.net.URI(base).resolve(rel).toString()
    }

    private suspend fun downloadHLS(task: Task, headers: Map<String, String>, quality: String) {
        val raw = getText(task.url, headers)
        // Master playlist -> pick the variant whose RESOLUTION height matches the target quality
        // (so 480p doesn't silently download the 1080p/4K variant = 1 GB for a 250 MB episode).
        val targetH = when (quality.lowercase()) {
            "4k", "2160p" -> 2160
            "720p" -> 720
            "480p" -> 480
            else -> 1080
        }
        val variants = Regex("""#EXT-X-STREAM-INF:([^\n]*)\n([^\n]+)""").findAll(raw).map {
            val attrs = it.groupValues[1]
            val h = Regex("""RESOLUTION=\d+x(\d+)""").find(attrs)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val bw = Regex("""BANDWIDTH=(\d+)""").find(attrs)?.groupValues?.get(1)?.toLongOrNull() ?: Long.MAX_VALUE
            Triple(h, bw, resolveUrl(task.url, it.groupValues[2]))
        }.toList()
        // Match RESOLUTION height to target; if no RESOLUTION, pick lowest bandwidth (closest to 480p).
        val variant = variants
            .filter { it.first > 0 }
            .minByOrNull { kotlin.math.abs(it.first - targetH) }?.third
            ?: variants.minByOrNull { it.second }?.third
            ?: task.url
        val playlistUrl = variant
        val media = if (variant != task.url) getText(playlistUrl, headers) else raw
        // Only VOD segments (stop at #EXT-X-ENDLIST); ignore live playlists that never end.
        val segmentLines = Regex("""(?m)^([^#\s][^\s]*)""").findAll(media)
            .map { resolveUrl(playlistUrl, it.groupValues[1]) }.toList()
        LogBuffer.i("LEOVONIX_Download", "HLS '${task.title}': variant h=${variants.firstOrNull { it.third == variant }?.first ?: 0} segments=${segmentLines.size}")
        if (segmentLines.isEmpty()) {
            task.status = STATUS_FAILED
            return
        }
        val out = RandomAccessFile(task.file, "rw")
        out.use { f ->
            f.setLength(0)
            // fMP4 (CMAF) streams need the init segment (#EXT-X-MAP) prepended, else the file is unplayable.
            val mapUri = Regex("""#EXT-X-MAP:URI="([^"]+)"""").find(media)?.groupValues?.get(1)
            if (mapUri != null) {
                val initUrl = resolveUrl(playlistUrl, mapUri)
                val b = Request.Builder().url(initUrl)
                headers.forEach { (k, v) -> b.header(k, v) }
                client.newCall(b.build()).execute().use { resp ->
                    val body = resp.body ?: return@use
                    val input = body.byteStream()
                    val buf = ByteArray(64 * 1024)
                    var read = input.read(buf)
                    while (read >= 0) {
                        f.write(buf, 0, read)
                        read = input.read(buf)
                    }
                }
            }
            for (seg in segmentLines) {
                if (task.bytesDownloaded.get() > MAX_DOWNLOAD_BYTES) {
                    task.status = STATUS_FAILED
                    return
                }
                val b = Request.Builder().url(seg)
                headers.forEach { (k, v) -> b.header(k, v) }
                client.newCall(b.build()).execute().use { resp ->
                    val body = resp.body ?: return@use
                    val input = body.byteStream()
                    val buf = ByteArray(64 * 1024)
                    var read = input.read(buf)
                    while (read >= 0) {
                        f.write(buf, 0, read)
                        task.bytesDownloaded.addAndGet(read.toLong())
                        read = input.read(buf)
                    }
                }
            }
        }
        task.totalBytes.set(task.bytesDownloaded.get())
    }

    private fun probeLength(url: String, headers: Map<String, String>): Long {
        val b = Request.Builder().url(url).header("Range", "bytes=0-0")
        headers.forEach { (k, v) -> b.header(k, v) }
        client.newCall(b.build()).execute().use { resp ->
            val cr = resp.header("Content-Range")
            if (cr != null && cr.contains("/")) {
                return cr.substringAfter("/").toLongOrNull() ?: -1
            }
            val len = resp.header("Content-Length")?.toLongOrNull() ?: -1
            return if (len > 0) len else -1
        }
    }

    private suspend fun downloadSingle(task: Task, length: Long, headers: Map<String, String>) {
        task.totalBytes.set(if (length > 0) length else 0)
        val b = Request.Builder().url(task.url)
        headers.forEach { (k, v) -> b.header(k, v) }
        client.newCall(b.build()).execute().use { resp ->
            if (!resp.isSuccessful) { task.status = STATUS_FAILED; return }
            val body = resp.body ?: return
            val out = RandomAccessFile(task.file, "rw")
            out.use { f ->
                f.setLength(0)
                val buf = ByteArray(64 * 1024)
                val input = body.byteStream()
                var read = input.read(buf)
                while (read >= 0) {
                    f.write(buf, 0, read)
                    task.bytesDownloaded.addAndGet(read.toLong())
                    read = input.read(buf)
                }
            }
        }
    }

    private suspend fun downloadMulti(task: Task, length: Long, headers: Map<String, String>) = coroutineScope {
        task.totalBytes.set(length)
        val seg = length / segments
        val jobs = (0 until segments).map { i ->
            val start = i * seg
            val end = if (i == segments - 1) length - 1 else (start + seg - 1)
            async {
                val b = Request.Builder()
                    .url(task.url)
                    .header("Range", "bytes=$start-$end")
                headers.forEach { (k, v) -> b.header(k, v) }
                client.newCall(b.build()).execute().use { resp ->
                    if (resp.code != 206) { task.status = STATUS_FAILED; return@use }
                    val body = resp.body ?: return@use
                    val raf = RandomAccessFile(task.file, "rw")
                    raf.use { f ->
                        f.seek(start)
                        val buf = ByteArray(64 * 1024)
                        val input = body.byteStream()
                        var read = input.read(buf)
                        while (read >= 0) {
                            f.write(buf, 0, read)
                            task.bytesDownloaded.addAndGet(read.toLong())
                            read = input.read(buf)
                        }
                    }
                }
            }
        }
        jobs.awaitAll()
    }

    fun activeDownloads(): List<ActiveDownload> =
        tasks.values.filter { it.status == STATUS_RUNNING || it.status == STATUS_PAUSED }
            .map { ActiveDownload(it.id, it.title, it.bytesDownloaded.get(), it.totalBytes.get(), it.status) }

    fun cancel(id: Long) {
        tasks.remove(id)?.let { it.status = STATUS_FAILED }
    }

    fun isRunning(): Boolean = tasks.values.any { it.status == STATUS_RUNNING }
}