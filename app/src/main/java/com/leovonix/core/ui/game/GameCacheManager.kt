package com.leovonix.core.ui.game

import android.content.Context
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import com.lagradost.nicehttp.Requests
import com.lagradost.nicehttp.ignoreAllSSLErrors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient

/**
 * Smart cache manager for games data
 * - Caches games JSON locally
 * - Only re-downloads when GitHub file is updated (checks commit hash)
 * - Works offline with cached data
 */
object GameCacheManager {
    private const val PREFS_NAME = "leovonix_games_cache_v2"
    private const val KEY_CACHED_GAMES = "cached_games_json"
    private const val KEY_LAST_COMMIT = "last_commit_hash"
    private const val KEY_CACHE_TIMESTAMP = "cache_timestamp"
    private const val BUNDLED_GAMES_ASSET = "games/games.json"
    
    private const val GAMES_JSON_URL = "https://raw.githubusercontent.com/devanshudara0-cpu/leovonix-extensions/main/assets/games.json"
    private const val GITHUB_API_URL = "https://api.github.com/repos/devanshudara0-cpu/leovonix-extensions/commits?path=assets/games.json&per_page=1"
    
    private val objectMapper = jacksonObjectMapper()
    private val client = Requests().apply {
        baseClient = OkHttpClient.Builder()
            .followRedirects(true)
            .followSslRedirects(true)
            .ignoreAllSSLErrors()
            .build()
    }
    
    /**
     * Fetch games with smart caching and instant bundled offline fallback.
     */
    suspend fun fetchGamesWithCache(context: Context): GameResponse {
        return withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            
            try {
                val hasCache = prefs.contains(KEY_CACHED_GAMES)
                
                if (hasCache) {
                    val hasUpdate = checkForUpdates(prefs)
                    if (hasUpdate) {
                        try {
                            downloadAndCacheGames(context, prefs)
                        } catch (e: Exception) {
                            android.util.Log.w("GameCacheManager", "Failed to update cache, using local data: ${e.message}")
                        }
                    }
                    getCachedGames(context) ?: loadBundledGames(context)
                        ?: throw Exception("Failed to load games")
                } else {
                    try {
                        downloadAndCacheGames(context, prefs)
                        getCachedGames(context) ?: loadBundledGames(context)
                            ?: throw Exception("Failed to load games")
                    } catch (_: Exception) {
                        loadBundledGames(context) ?: throw Exception("Failed to load bundled games")
                    }
                }
            } catch (e: Exception) {
                loadBundledGames(context) ?: throw Exception("Failed to load games: ${e.message}")
            }
        }
    }

    private fun loadBundledGames(context: Context): GameResponse? {
        return try {
            val json = context.assets.open(BUNDLED_GAMES_ASSET).bufferedReader().use { it.readText() }
            val gameResponse = objectMapper.readValue<GameResponse>(json)
            val gamesList = gameResponse.getGameList()
            gameResponse.copy(hits = gamesList)
        } catch (_: Exception) {
            null
        }
    }
    
    /**
     * Check if there's a new commit on GitHub
     */
    private suspend fun checkForUpdates(prefs: android.content.SharedPreferences): Boolean {
        return try {
            val response = client.get(GITHUB_API_URL)
            if (response.code in 200..299) {
                val json = response.text
                val commits = objectMapper.readValue<List<GitHubCommit>>(json)
                
                if (commits.isNotEmpty()) {
                    val latestCommit = commits[0].sha
                    val lastCommit = prefs.getString(KEY_LAST_COMMIT, null)
                    
                    // If no cached commit or different commit, there's an update
                    if (lastCommit == null || lastCommit != latestCommit) {
                        return true
                    }
                }
            }
            false
        } catch (e: Exception) {
            // If can't check for updates, use cached data
            false
        }
    }
    
    /**
     * Download games and cache it
     */
    private suspend fun downloadAndCacheGames(
        context: Context,
        prefs: android.content.SharedPreferences
    ) {
        try {
            android.util.Log.d("GameCacheManager", "Downloading games from GitHub...")
            
            // Download games JSON
            val response = client.get(GAMES_JSON_URL)
            if (response.code in 200..299) {
                val gamesJson = response.text
                android.util.Log.d("GameCacheManager", "Successfully downloaded games JSON (${gamesJson.length} bytes)")
                
                // Get latest commit hash (optional, don't fail if this fails)
                var latestCommit = ""
                try {
                    val commitResponse = client.get(GITHUB_API_URL)
                    if (commitResponse.code in 200..299) {
                        val commits = objectMapper.readValue<List<GitHubCommit>>(commitResponse.text)
                        if (commits.isNotEmpty()) {
                            latestCommit = commits[0].sha
                            android.util.Log.d("GameCacheManager", "Latest commit: $latestCommit")
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.w("GameCacheManager", "Failed to get commit info: ${e.message}")
                }
                
                // Cache the data
                prefs.edit().apply {
                    putString(KEY_CACHED_GAMES, gamesJson)
                    putString(KEY_LAST_COMMIT, latestCommit)
                    putLong(KEY_CACHE_TIMESTAMP, System.currentTimeMillis())
                    apply()
                    android.util.Log.d("GameCacheManager", "Games cached successfully")
                }
            } else {
                throw Exception("HTTP ${response.code}: Failed to download games")
            }
        } catch (e: Exception) {
            android.util.Log.e("GameCacheManager", "Download failed: ${e.message}")
            throw Exception("Failed to download games: ${e.message}")
        }
    }
    
    /**
     * Get cached games from local storage
     */
    private fun getCachedGames(context: Context): GameResponse? {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val cachedJson = prefs.getString(KEY_CACHED_GAMES, null)
            
            if (cachedJson != null) {
                val gameResponse = objectMapper.readValue<GameResponse>(cachedJson)
                val gamesList = gameResponse.getGameList()
                gameResponse.copy(hits = gamesList)
            } else {
                null
            }
        } catch (e: Exception) {
            null
        }
    }
    
    /**
     * Clear cache (force refresh)
     */
    fun clearCache(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
    }
    
    /**
     * Check if cache exists
     */
    fun hasCache(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.contains(KEY_CACHED_GAMES)
    }
    
    /**
     * Get cache info
     */
    fun getCacheInfo(context: Context): CacheInfo {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val timestamp = prefs.getLong(KEY_CACHE_TIMESTAMP, 0)
        val lastCommit = prefs.getString(KEY_LAST_COMMIT, "Unknown") ?: "Unknown"
        val hasData = prefs.contains(KEY_CACHED_GAMES)
        
        return CacheInfo(
            hasCache = hasData,
            lastUpdateTimestamp = timestamp,
            lastCommitHash = lastCommit
        )
    }
    
    data class CacheInfo(
        val hasCache: Boolean,
        val lastUpdateTimestamp: Long,
        val lastCommitHash: String
    )
}

/**
 * GitHub commit response model
 */
data class GitHubCommit(
    val sha: String,
    val commit: CommitInfo? = null
)

data class CommitInfo(
    val message: String? = null,
    val author: CommitAuthor? = null
)

data class CommitAuthor(
    val date: String? = null
)
