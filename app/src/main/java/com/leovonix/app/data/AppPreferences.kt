package com.leovonix.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("leovonix_prefs", Context.MODE_PRIVATE)

    init {
        cachedMedia().forEach(MediaRegistry::register)
    }

    var audioLanguage by mutableStateOf(prefs.getString(KEY_AUDIO, "original") ?: "original")
        private set

    var subtitleLanguage by mutableStateOf(prefs.getString(KEY_SUBTITLE, "off") ?: "off")
        private set

    var autoplayNext by mutableStateOf(prefs.getBoolean(KEY_AUTOPLAY, true))
        private set

    var dataSaver by mutableStateOf(prefs.getBoolean(KEY_DATA_SAVER, false))
        private set

    var bypassCloudflare by mutableStateOf(prefs.getBoolean(KEY_BYPASS_CF, false))
        private set

    var forceRefreshExtensions by mutableStateOf(prefs.getBoolean(KEY_FORCE_REFRESH, false))
        private set

    var hideDeadResults by mutableStateOf(prefs.getBoolean(KEY_HIDE_DEAD, false))
        private set

    var parallelDownloads by mutableStateOf(prefs.getInt(KEY_PARALLEL_DL, 10))
        private set

    var concurrentConnections by mutableStateOf(prefs.getInt(KEY_CONN_CONN, 6))
        private set

    var sleepTimerMinutes by mutableStateOf(prefs.getInt(KEY_SLEEP_TIMER, 0))
        private set

    var downloadScheduleTime by mutableStateOf(prefs.getString(KEY_SCHEDULE, "") ?: "")
        private set

    // === Binge Streak + Stats (local) ===
    private val watchDates: Set<String>
        get() = prefs.getStringSet(KEY_WATCH_DATES, emptySet()) ?: emptySet()

    var totalWatchMs by mutableStateOf(prefs.getLong(KEY_TOTAL_WATCH, 0L))
        private set

    fun recordWatchDay() {
        val today = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Date())
        if (today !in watchDates) {
            prefs.edit().putStringSet(KEY_WATCH_DATES, watchDates + today).apply()
        }
    }

    fun addWatchTime(ms: Long) {
        if (ms <= 0L) return
        totalWatchMs += ms
        prefs.edit().putLong(KEY_TOTAL_WATCH, totalWatchMs).apply()
        if (ms >= 10 * 60_000L) recordWatchDay()
    }

    /** Consecutive days (ending today or yesterday) with >= 10 min watch. */
    fun streakCount(): Int {
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        val cal = java.util.Calendar.getInstance()
        var streak = 0
        if (fmt.format(cal.time) !in watchDates) cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        while (fmt.format(cal.time) in watchDates) {
            streak++
            cal.add(java.util.Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    init {
        Network.bypassCloudflareEnabled = bypassCloudflare
        Network.hideDeadResults = hideDeadResults
        FastDownloader.updateConfig(parallelDownloads, concurrentConnections)
    }

    var watchlist by mutableStateOf(
        (prefs.getStringSet(KEY_WATCHLIST, emptySet()) ?: emptySet()).toSet()
    )
        private set

    var progressRevision by mutableIntStateOf(0)
        private set

    var watchHistoryRevision by mutableIntStateOf(0)
        private set

    fun updateAudioLanguage(language: String) {
        audioLanguage = language
        prefs.edit().putString(KEY_AUDIO, language).apply()
    }

    fun updateSubtitleLanguage(language: String) {
        subtitleLanguage = language
        prefs.edit().putString(KEY_SUBTITLE, language).apply()
    }

    fun updateAutoplayNext(enabled: Boolean) {
        autoplayNext = enabled
        prefs.edit().putBoolean(KEY_AUTOPLAY, enabled).apply()
    }

    fun updateDataSaver(enabled: Boolean) {
        dataSaver = enabled
        prefs.edit().putBoolean(KEY_DATA_SAVER, enabled).apply()
    }

    fun updateBypassCloudflare(enabled: Boolean) {
        bypassCloudflare = enabled
        Network.bypassCloudflareEnabled = enabled
        prefs.edit().putBoolean(KEY_BYPASS_CF, enabled).apply()
    }

    fun updateForceRefreshExtensions(enabled: Boolean) {
        forceRefreshExtensions = enabled
        prefs.edit().putBoolean(KEY_FORCE_REFRESH, enabled).apply()
    }

    fun updateHideDeadResults(enabled: Boolean) {
        hideDeadResults = enabled
        Network.hideDeadResults = enabled
        prefs.edit().putBoolean(KEY_HIDE_DEAD, enabled).apply()
    }

    fun updateParallelDownloads(value: Int) {
        parallelDownloads = value.coerceIn(1, 10)
        prefs.edit().putInt(KEY_PARALLEL_DL, parallelDownloads).apply()
        FastDownloader.updateConfig(parallelDownloads, concurrentConnections)
    }

    fun updateConcurrentConnections(value: Int) {
        concurrentConnections = value.coerceIn(1, 10)
        prefs.edit().putInt(KEY_CONN_CONN, concurrentConnections).apply()
        FastDownloader.updateConfig(parallelDownloads, concurrentConnections)
    }

    fun updateSleepTimer(minutes: Int) {
        sleepTimerMinutes = minutes.coerceIn(0, 180)
        prefs.edit().putInt(KEY_SLEEP_TIMER, sleepTimerMinutes).apply()
    }

    fun updateDownloadScheduleTime(time: String) {
        downloadScheduleTime = time
        prefs.edit().putString(KEY_SCHEDULE, time).apply()
    }

    fun toggleWatchlist(id: String) {
        watchlist = if (id in watchlist) watchlist - id else watchlist + id
        prefs.edit().putStringSet(KEY_WATCHLIST, watchlist).apply()
    }

    fun isInWatchlist(id: String): Boolean = id in watchlist

    fun clearWatchlist() {
        watchlist = emptySet()
        prefs.edit().remove(KEY_WATCHLIST).apply()
    }

    /** Export ALL preferences (watchlist, history, progress, cached media) as JSON. */
    fun exportBackup(): String {
        val obj = JSONObject()
        for ((k, v) in prefs.all) {
            when (v) {
                is String -> obj.put(k, v)
                is Long -> obj.put(k, v)
                is Boolean -> obj.put(k, v)
                is Int -> obj.put(k, v)
                is Float -> obj.put(k, v)
                is Set<*> -> obj.put(k, JSONArray(v.filterIsInstance<String>()))
            }
        }
        return obj.toString()
    }

    /** Restore preferences from a JSON backup. Returns true on success. */
    fun importBackup(json: String): Boolean = runCatching {
        val obj = JSONObject(json)
        val editor = prefs.edit()
        for (key in obj.keys()) {
            when (val v = obj.get(key)) {
                is String -> editor.putString(key, v)
                is Long -> editor.putLong(key, v)
                is Boolean -> editor.putBoolean(key, v)
                is Int -> editor.putInt(key, v)
                is Float -> editor.putFloat(key, v)
                is JSONArray -> {
                    val set = (0 until v.length()).mapNotNull { i -> v.optString(i) }.toSet()
                    editor.putStringSet(key, set)
                }
            }
        }
        editor.apply()
        // Refresh in-memory state.
        watchlist = (prefs.getStringSet(KEY_WATCHLIST, emptySet()) ?: emptySet()).toSet()
        memoryCachedMedia = null
        progressRevision++
        true
    }.getOrDefault(false)

    fun cacheMedia(media: Media) {
        MediaRegistry.register(media)
        val current = cachedMedia().filterNot { it.id == media.id } + media
        val array = JSONArray()
        current.forEach { array.put(mediaToJson(it)) }
        prefs.edit().putString(KEY_CACHED_MEDIA, array.toString()).apply()
        memoryCachedMedia = current
    }

    fun uncacheMedia(id: String) {
        val current = cachedMedia().filterNot { it.id == id }
        val array = JSONArray()
        current.forEach { array.put(mediaToJson(it)) }
        prefs.edit().putString(KEY_CACHED_MEDIA, array.toString()).apply()
        memoryCachedMedia = current
    }

    private var memoryCachedMedia: List<Media>? = null

    fun cachedMedia(): List<Media> {
        memoryCachedMedia?.let { return it }
        val raw = prefs.getString(KEY_CACHED_MEDIA, null) ?: return emptyList()
        val result = runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(jsonToMedia(item))
                }
            }
        }.getOrDefault(emptyList())
        memoryCachedMedia = result
        return result
    }

    fun saveProgress(id: String, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0L) return
        prefs.edit()
            .putLong("progress_$id", positionMs.coerceAtLeast(0L))
            .putLong("duration_$id", durationMs)
            .apply()
        progressRevision++
    }

    fun progressFor(id: String): Float {
        val position = prefs.getLong("progress_$id", 0L)
        val duration = prefs.getLong("duration_$id", 0L)
        if (duration <= 0L) return 0f
        return (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    }

    fun addToWatchHistory(media: Media) {
        val current = watchHistory().filterNot { it.id == media.id }
        val updated = listOf(media) + current.take(49)
        val array = JSONArray()
        updated.forEach { array.put(mediaToJson(it)) }
        prefs.edit().putString(KEY_WATCH_HISTORY, array.toString()).apply()
        watchHistoryRevision++
    }

    fun watchHistory(): List<Media> {
        val raw = prefs.getString(KEY_WATCH_HISTORY, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(jsonToMedia(item))
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun mediaToJson(media: Media): JSONObject = JSONObject().apply {
        put("id", media.id)
        put("title", media.title)
        put("year", media.year)
        put("rating", media.rating)
        put("durationMinutes", media.durationMinutes)
        put("genres", JSONArray(media.genres))
        put("synopsis", media.synopsis)
        put("posterUrl", media.posterUrl)
        put("backdropUrl", media.backdropUrl)
        put("videoUrl", media.videoUrl)
        put("source", media.source)
        put("isNew", media.isNew)
        put("isLive", media.isLive)
        put("providerId", media.providerId.orEmpty())
        put("providerItemId", media.providerItemId.orEmpty())
    }

    private fun jsonToMedia(item: JSONObject): Media {
        val genresJson = item.optJSONArray("genres") ?: JSONArray()
        val genres = buildList {
            for (index in 0 until genresJson.length()) {
                genresJson.optString(index).takeIf { it.isNotBlank() }?.let(::add)
            }
        }
        return Media(
            id = item.optString("id"),
            title = item.optString("title", "Untitled"),
            year = item.optInt("year", 0),
            rating = item.optDouble("rating", 7.0),
            durationMinutes = item.optInt("durationMinutes", 0),
            genres = genres,
            synopsis = item.optString("synopsis"),
            posterUrl = item.optString("posterUrl"),
            backdropUrl = item.optString("backdropUrl"),
            videoUrl = item.optString("videoUrl"),
            source = item.optString("source", "Extension"),
            isNew = item.optBoolean("isNew", false),
            isLive = item.optBoolean("isLive", false),
            providerId = item.optString("providerId").ifBlank { null },
            providerItemId = item.optString("providerItemId").ifBlank { null }
        )
    }

    private companion object {
        const val KEY_AUDIO = "audio_language"
        const val KEY_SUBTITLE = "subtitle_language"
        const val KEY_AUTOPLAY = "autoplay_next"
        const val KEY_DATA_SAVER = "data_saver"
        const val KEY_BYPASS_CF = "bypass_cloudflare"
        const val KEY_FORCE_REFRESH = "force_refresh_extensions"
        const val KEY_HIDE_DEAD = "hide_dead_results"
        const val KEY_PARALLEL_DL = "parallel_downloads"
        const val KEY_CONN_CONN = "concurrent_connections"
        const val KEY_SLEEP_TIMER = "sleep_timer"
        const val KEY_SCHEDULE = "download_schedule"
        const val KEY_WATCH_DATES = "watch_dates"
        const val KEY_TOTAL_WATCH = "total_watch_ms"
        const val KEY_WATCHLIST = "watchlist"
        const val KEY_CACHED_MEDIA = "cached_media"
        const val KEY_WATCH_HISTORY = "watch_history"
    }
}
