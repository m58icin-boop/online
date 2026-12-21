package com.example.network

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Lightweight thread-safe ring buffer for live runtime diagnostics and network errors.
 */
object DebugLogBuffer {
    private const val MAX_LINES = 18
    private val lock = Any()
    private val lines = ArrayDeque<String>(MAX_LINES)
    private val fmt = SimpleDateFormat("HH:mm:ss", Locale.US)

    fun log(tag: String, message: String) {
        val safe = message.replace('\n', ' ').take(160)
        val entry = synchronized(lock) {
            val ts = fmt.format(Date())
            val line = "[$ts] $tag: $safe"
            if (lines.size >= MAX_LINES) lines.removeFirst()
            lines.addLast(line)
            line
        }
        runCatching { android.util.Log.d("KesifDebug", entry) }
    }

    fun snapshot(): List<String> = synchronized(lock) { lines.toList() }

    fun clear() = synchronized(lock) { lines.clear() }
}
