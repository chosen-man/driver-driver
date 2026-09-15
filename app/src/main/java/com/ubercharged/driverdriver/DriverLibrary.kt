package com.ubercharged.driverdriver

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local records only. Notes and game names are never sent to GitHub. */
class DriverLibrary(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("driver_library", Context.MODE_PRIVATE)

    fun all(): List<SavedDriver> = synchronized(lock) {
        runCatching {
            val entries = JSONArray(prefs.getString("entries", "[]"))
            (0 until entries.length()).map { decode(entries.getJSONObject(it)) }.sortedByDescending { it.savedAt }
        }.getOrDefault(emptyList())
    }

    fun save(entry: SavedDriver, keepNotes: Boolean = false) = synchronized(lock) {
        val entries = all()
        val old = entries.firstOrNull { it.asset.downloadUrl == entry.asset.downloadUrl }
        val updated = if (keepNotes && old != null) entry.copy(
            game = old.game, emulator = old.emulator, notes = old.notes, verdict = old.verdict,
            documentUri = entry.documentUri ?: old.documentUri,
        ) else entry
        write(entries.filterNot { it.asset.downloadUrl == entry.asset.downloadUrl } + updated)
    }

    fun forget(url: String) = synchronized(lock) { write(all().filterNot { it.asset.downloadUrl == url }) }

    private fun write(entries: List<SavedDriver>) {
        prefs.edit().putString("entries", JSONArray(entries.map(::encode)).toString()).apply()
    }

    companion object {
        private val lock = Any()
        fun encode(entry: SavedDriver): JSONObject = JSONObject().apply {
            put("asset", JSONObject().apply {
                put("id", entry.asset.id); put("name", entry.asset.name); put("url", entry.asset.downloadUrl)
                put("size", entry.asset.sizeBytes); put("count", entry.asset.downloadCount)
            })
            put("creator", entry.creator); put("title", entry.releaseTitle); put("releaseUrl", entry.releaseUrl)
            put("uri", entry.documentUri); put("savedAt", entry.savedAt); put("game", entry.game)
            put("emulator", entry.emulator); put("notes", entry.notes); put("verdict", entry.verdict.name)
        }

        fun decode(json: JSONObject): SavedDriver {
            val asset = json.getJSONObject("asset")
            return SavedDriver(
                DriverAsset(asset.getLong("id"), asset.getString("name"), asset.getString("url"), asset.getLong("size"), asset.optInt("count")),
                json.getString("creator"), json.optString("title"), json.optString("releaseUrl"),
                json.optString("uri").takeIf { it.isNotBlank() && it != "null" }, json.optString("savedAt"),
                json.optString("game"), json.optString("emulator"), json.optString("notes"),
                DriverVerdict.entries.firstOrNull { it.name == json.optString("verdict") } ?: DriverVerdict.UNTESTED,
            )
        }
    }
}
