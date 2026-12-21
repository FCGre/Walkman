package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Dedicated compact ring buffer capturing CyberPlaybackService lifecycle transitions,
 * decoder errors, and DAC/Bluetooth route changes for fast OEM diagnostics export.
 */
object ServiceLifecycleLog {
    private const val MAX_ENTRIES = 64
    private val lock = Any()
    private val entries = ArrayDeque<String>(MAX_ENTRIES)

    fun record(event: String, detail: String = "") {
        val ts = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date(System.currentTimeMillis()))
        val line = if (detail.isBlank()) "[$ts] $event" else "[$ts] $event :: $detail"
        synchronized(lock) {
            if (entries.size >= MAX_ENTRIES) entries.removeFirst()
            entries.addLast(line)
        }
    }

    fun snapshot(): List<String> = synchronized(lock) { entries.toList() }

    fun clear() = synchronized(lock) { entries.clear() }
}
