package com.leovonix.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

object Network {
    const val USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36 LEOVONIX/1.0"

    private const val MAX_RETRIES = 1
    private const val BASE_DELAY_MS = 500L

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(5, 2, TimeUnit.MINUTES))
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
        .build()

    suspend fun getText(url: String, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) { getTextWithRetry(url, headers, 0) }

    suspend fun getTextWithRetry(url: String, headers: Map<String, String>, attempt: Int): String {
        val reqBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "*/*")
            .header("Accept-Language", "en-US,en;q=0.9")
            .header("Cache-Control", "no-cache")
        headers.forEach { (key, value) -> reqBuilder.header(key, value) }

        val call = client.newCall(reqBuilder.build())
        return try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val code = response.code
                    if (attempt < MAX_RETRIES && (code == 429 || code >= 500 || code == 0)) {
                        throw IOException("HTTP $code for $url")
                    }
                    throw IOException("HTTP $code for $url")
                }
                response.body?.string().orEmpty()
            }
        } catch (e: Exception) {
            if (attempt < MAX_RETRIES) {
                val delay = BASE_DELAY_MS * (2L shl attempt) + (Math.random() * 200).toLong()
                delay(delay)
                return getTextWithRetry(url, headers, attempt + 1)
            }
            throw e
        }
    }

    suspend fun postJson(url: String, jsonBody: String, headers: Map<String, String> = emptyMap()): String =
        withContext(Dispatchers.IO) { postJsonWithRetry(url, jsonBody, headers, 0) }

    suspend fun postJsonWithRetry(url: String, jsonBody: String, headers: Map<String, String>, attempt: Int): String {
        val mediaType = "application/json; charset=utf-8".toMediaType()
        val body = jsonBody.toRequestBody(mediaType)
        val reqBuilder = Request.Builder()
            .url(url)
            .post(body)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json; charset=utf-8")
        headers.forEach { (key, value) -> reqBuilder.header(key, value) }

        val call = client.newCall(reqBuilder.build())
        return try {
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    val code = response.code
                    if (attempt < MAX_RETRIES && (code == 429 || code >= 500 || code == 0)) {
                        throw IOException("HTTP $code for $url")
                    }
                    throw IOException("HTTP $code for $url")
                }
                response.body?.string().orEmpty()
            }
        } catch (e: Exception) {
            if (attempt < MAX_RETRIES) {
                val delay = BASE_DELAY_MS * (2L shl attempt) + (Math.random() * 200).toLong()
                delay(delay)
                return postJsonWithRetry(url, jsonBody, headers, attempt + 1)
            }
            throw e
        }
    }
}