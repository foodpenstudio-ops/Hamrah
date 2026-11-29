package com.hamrah.app

import android.content.Context
import com.hamrah.app.network.ChatMessage
import com.hamrah.app.network.ChatSummary
import com.hamrah.app.network.ConnectedDevice

object ChatReadStore {
    private const val FILE = "hamrah_chat_read"

    fun loadAll(context: Context): Map<String, Long> {
        val result = mutableMapOf<String, Long>()
        val all = context.getSharedPreferences(FILE, Context.MODE_PRIVATE).all
        for ((key, value) in all) {
            if (value is Long) result[key] = value
        }
        return result
    }

    fun markRead(context: Context, peerKey: String, time: Long) {
        if (peerKey.isEmpty()) return
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
            .edit()
            .putLong(peerKey, time)
            .apply()
    }
}

private fun looksLikeId(key: String): Boolean {
    return key.length == 32 && key.all { c -> c.isDigit() || c in 'a'..'f' }
}

fun normalizePeerKey(rawKey: String, peerNames: Map<String, String>): String {
    if (peerNames.containsKey(rawKey)) return rawKey
    val matching: String? = peerNames.entries
        .firstOrNull { entry -> entry.value == rawKey }
        ?.key
    return matching ?: rawKey
}

fun buildChatSummaries(
    messages: List<ChatMessage>,
    connected: List<ConnectedDevice>,
    peerNames: Map<String, String>,
    readTimes: Map<String, Long>
): List<ChatSummary> {
    val groups: Map<String, List<ChatMessage>> = messages
        .filter { m -> m.peerName.isNotEmpty() }
        .groupBy { m -> normalizePeerKey(m.peerName, peerNames) }

    val summaries = mutableListOf<ChatSummary>()
    for ((key, list) in groups) {
        val last: ChatMessage = list.maxByOrNull { m -> m.timestamp } ?: continue
        val device: ConnectedDevice? = connected.firstOrNull { d ->
            normalizePeerKey(d.peerKey.ifEmpty { d.name }, peerNames) == key
        }
        val title: String = device?.name
            ?: peerNames[key]
            ?: (if (looksLikeId(key)) "Unknown phone" else key)
        val lastRead: Long = readTimes[key] ?: 0L
        val unread: Int = list.count { m -> !m.mine && m.timestamp > lastRead }
        val prefix: String = if (last.mine) "You: " else ""

        summaries.add(
            ChatSummary(
                peerKey = key,
                title = title,
                lastText = prefix + last.text,
                lastTime = last.timestamp,
                connected = device != null,
                unread = unread
            )
        )
    }
    return summaries.sortedByDescending { s -> s.lastTime }
}