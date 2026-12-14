package com.ubercharged.driverdriver

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Local records only. Notes and game names are never sent to GitHub. */
class DriverLibrary(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("driver_library", Context.MODE_PRIVATE)
    @Volatile
    private var readError: String? = null

    fun error(): String? = readError

    fun all(): List<SavedDriver> = synchronized(lock) {
        try {
            val entries = JSONArray(prefs.getString("entries", "[]"))
            val decoded = (0 until entries.length()).map { decode(entries.getJSONObject(it)) }
            readError = null
            decoded.sortedByDescending { it.savedAt }
        } catch (_: Exception) {
            readError = "Saved driver notes could not be read. They have been left untouched."
            emptyList()
        }
    }

    fun exportJson(): String = synchronized(lock) {
        val entries = all()
        check(readError == null) { readError ?: "Saved driver notes could not be read." }
        JSONObject().put("version", 1).put("entries", JSONArray(entries.map(::encode))).toString(2)
    }

    fun importJson(value: String): Boolean = synchronized(lock) {
        val imported = decodeExport(value)
        val existing = all()
        val recoveringCorruptData = readError != null
        val merged = if (recoveringCorruptData) imported else mergeEntries(existing, imported)
        check(prefs.edit().putString("entries", JSONArray(merged.map(::encode)).toString()).commit()) {
            "Could not save the imported driver library"
        }
        readError = null
        recoveringCorruptData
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
        check(readError == null) { readError ?: "Saved driver notes could not be read." }
        prefs.edit().putString("entries", JSONArray(entries.map(::encode)).toString()).apply()
    }

    companion object {
        private val lock = Any()

        fun decodeExport(value: String): List<SavedDriver> {
            val root = value.trim().let { JSONObject(it) }
            check(root.optInt("version") == 1) { "Unsupported driver library export version" }
            val entries = root.optJSONArray("entries")
                ?: error("The selected file is not a Driver Driver library export")
            return (0 until entries.length()).map { decode(entries.getJSONObject(it)) }
        }

        fun mergeEntries(existing: List<SavedDriver>, imported: List<SavedDriver>): List<SavedDriver> =
            (existing + imported).distinctBy { it.asset.downloadUrl }

        fun encode(entry: SavedDriver): JSONObject = JSONObject().apply {
            put("asset", JSONObject().apply {
                put("id", entry.asset.id); put("name", entry.asset.name); put("url", entry.asset.downloadUrl)
                put("size", entry.asset.sizeBytes); put("count", entry.asset.downloadCount)
                put("sha256", entry.asset.sha256)
            })
            put("creator", entry.creator); put("title", entry.releaseTitle); put("releaseUrl", entry.releaseUrl)
            put("uri", entry.documentUri); put("savedAt", entry.savedAt); put("game", entry.game)
            put("emulator", entry.emulator); put("notes", entry.notes); put("verdict", entry.verdict.name)
        }

        fun decode(json: JSONObject): SavedDriver {
            val asset = json.getJSONObject("asset")
            return SavedDriver(
                DriverAsset(
                    asset.getLong("id"),
                    asset.getString("name"),
                    asset.getString("url"),
                    asset.getLong("size"),
                    asset.optInt("count"),
                    asset.optString("sha256").takeIf { it.isNotBlank() && it != "null" },
                ),
                json.getString("creator"), json.optString("title"), json.optString("releaseUrl"),
                json.optString("uri").takeIf { it.isNotBlank() && it != "null" }, json.optString("savedAt"),
                json.optString("game"), json.optString("emulator"), json.optString("notes"),
                DriverVerdict.entries.firstOrNull { it.name == json.optString("verdict") } ?: DriverVerdict.UNTESTED,
            )
        }
    }
}
