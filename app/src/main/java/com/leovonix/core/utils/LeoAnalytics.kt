package com.leovonix.core.utils

import android.content.Context
import android.os.Build
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object LeoAnalytics {
    private const val ENDPOINT = "https://leovonix.vercel.app/api/ping"
    private const val PREFS_NAME = "leovonix_telemetry"
    private const val KEY_DEVICE_ID = "device_id"
    private const val KEY_FIRST_PING_SENT = "first_ping_sent"

    private val started = AtomicBoolean(false)
    private val scheduler = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "LeoAnalyticsPing").apply { isDaemon = true }
    }

    fun start(context: Context) {
        if (!started.compareAndSet(false, true)) return
        val appContext = context.applicationContext

        // Send immediately on launch, then heartbeat every 4 minutes for Live Online count
        scheduler.scheduleWithFixedDelay(
            { sendPing(appContext) },
            1L,
            240L,
            TimeUnit.SECONDS
        )
    }

    private fun sendPing(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            var deviceId = prefs.getString(KEY_DEVICE_ID, null)
            if (deviceId.isNullOrBlank()) {
                deviceId = UUID.randomUUID().toString()
                prefs.edit().putString(KEY_DEVICE_ID, deviceId).apply()
            }

            val isNew = !prefs.getBoolean(KEY_FIRST_PING_SENT, false)
            val version = try {
                context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "1.1"
            } catch (_: Exception) {
                "1.0"
            }
            val model = (Build.MODEL ?: "Android").replace("\"", "")

            val payload =
                """{"deviceId":"$deviceId","version":"$version","model":"$model","isNew":$isNew}"""

            val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
                connectTimeout = 5000
                readTimeout = 5000
            }

            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            conn.disconnect()

            if (code in 200..299 && isNew) {
                prefs.edit().putBoolean(KEY_FIRST_PING_SENT, true).apply()
            }
        } catch (_: Exception) {
            // Fail silently when offline
        }
    }
}
