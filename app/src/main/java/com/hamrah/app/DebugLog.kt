package com.hamrah.app

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DebugLog {
    private const val MAX_LINES = 150
    private val lines = ArrayDeque<String>()
    private val format = SimpleDateFormat("dd MMM HH:mm:ss", Locale.US)

    @Synchronized
    fun add(text: String) {
        lines.addLast(format.format(Date()) + "  " + text)
        while (lines.size > MAX_LINES) {
            lines.removeFirst()
        }
    }

    @Synchronized
    fun dump(): String {
        return lines.joinToString("\n")
    }

    @Synchronized
    fun size(): Int {
        return lines.size
    }

    @Synchronized
    fun clear() {
        lines.clear()
    }
}