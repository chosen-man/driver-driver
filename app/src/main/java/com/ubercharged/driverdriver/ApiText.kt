package com.ubercharged.driverdriver

import java.io.InputStream
import org.json.JSONException

/** Bound decoded content even when the server compresses a response or omits its size. */
internal fun InputStream.readApiText(limit: Int = 2 * 1024 * 1024): String =
    bufferedReader(Charsets.UTF_8).use { reader ->
        val value = StringBuilder()
        val chunk = CharArray(DEFAULT_BUFFER_SIZE)
        while (true) {
            val count = reader.read(chunk)
            if (count == -1) break
            if (count > limit - value.length) throw JSONException("Response exceeds text limit")
            value.append(chunk, 0, count)
        }
        value.toString()
    }

/** Budget report pages by size as well as count. Only serialized data is shared across threads. */
internal class ReportCache(
    private val maxEntries: Int = 40,
    private val maxChars: Int = 2 * 1024 * 1024,
    private val ttlMillis: Long = 15L * 60 * 1000,
) {
    private val entries = LinkedHashMap<String, Pair<Long, String>>(16, 0.75f, true)
    private var chars = 0

    @Synchronized fun get(key: String, now: Long = System.currentTimeMillis()): String? {
        val (time, value) = entries[key] ?: return null
        if (now - time in 0L until ttlMillis) return value
        remove(key)
        return null
    }

    @Synchronized fun put(key: String, value: String, now: Long = System.currentTimeMillis()) {
        remove(key)
        if (value.length > maxChars) return
        entries[key] = now to value
        chars += value.length
        while (entries.size > maxEntries || chars > maxChars) remove(entries.keys.first())
    }

    private fun remove(key: String) {
        chars -= entries.remove(key)?.second?.length ?: 0
    }
}
