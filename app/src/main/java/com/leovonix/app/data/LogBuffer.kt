package com.leovonix.app.data

import android.util.Log
import java.util.concurrent.ConcurrentLinkedDeque

/**
 * In-app log buffer. Wraps android.util.Log (so logcat still works) AND keeps a
 * ring buffer of recent entries, viewable from Settings -> Logs. Lets the user
 * see the ACTUAL error (ClassNotFoundException vs timeout vs Cloudflare) without
 * needing adb.
 */
object LogBuffer {
    data class Entry(
        val level: String,
        val tag: String,
        val msg: String,
        val time: Long
    )

    private const val MAX_ENTRIES = 500
    private val entries = ConcurrentLinkedDeque<Entry>()

    private fun add(level: String, tag: String, msg: String) {
        entries.addLast(Entry(level, tag, msg, System.currentTimeMillis()))
        while (entries.size > MAX_ENTRIES) {
            entries.pollFirst()
        }
    }

    fun d(tag: String, msg: String) {
        Log.d(tag, msg)
        add("D", tag, msg)
    }

    fun i(tag: String, msg: String) {
        Log.i(tag, msg)
        add("I", tag, msg)
    }

    fun w(tag: String, msg: String) {
        Log.w(tag, msg)
        add("W", tag, msg)
    }

    fun w(tag: String, msg: String, t: Throwable?) {
        Log.w(tag, msg, t)
        val suffix = t?.let { " (${it.javaClass.simpleName}: ${it.message})" } ?: ""
        add("W", tag, msg + suffix)
    }

    fun e(tag: String, msg: String, t: Throwable? = null) {
        Log.e(tag, msg, t)
        val suffix = t?.let { " (${it.javaClass.simpleName}: ${it.message})" } ?: ""
        add("E", tag, msg + suffix)
    }

    fun entries(): List<Entry> = entries.toList()

    fun clear() {
        entries.clear()
    }
}