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
        val imported = importRows(value)
        require(imported.isNotEmpty()) { "The backup is empty" }
        val existing = all()
        val recoveringCorruptData = readError != null
        if (recoveringCorruptData) check(prefs.edit().putString("recovery_"+System.currentTimeMillis(),prefs.getString("entries","")).commit())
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
            documentUri = entry.documentUri ?: old.documentUri, pinned = old.pinned, results = old.results,
        ) else if (old != null) old.copy(game=entry.game, emulator=entry.emulator, notes=entry.notes, verdict=entry.verdict,
            results=entry.results, pinned=entry.pinned) else entry
        write(entries.filterNot { it.asset.downloadUrl == entry.asset.downloadUrl } + updated)
    }

    fun detach(uri:String) = synchronized(lock) {
        write(all().map { if(it.documentUri==uri) it.copy(documentUri=null) else it })
    }

    fun forget(url: String) = synchronized(lock) { write(all().filterNot { it.asset.downloadUrl == url }) }

    private fun write(entries: List<SavedDriver>) {
        check(readError == null) { readError ?: "Saved driver notes could not be read." }
        prefs.edit().putString("entries", JSONArray(entries.map(::encode)).toString()).apply()
    }

    companion object {
        private val lock = Any()

        fun importRows(value:String):List<SavedDriver> = decodeExport(value).mapNotNull { row ->
            runCatching {
                val a=row.asset
                val url=java.net.URI(a.downloadUrl)
                require(url.scheme=="https" && url.host=="github.com" && url.port == -1 && url.userInfo==null &&
                    url.query==null && url.fragment==null && url.normalize()==url && url.path.matches(Regex("/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+/releases/download/.+/.+")))
                require(a.id>0 && a.sizeBytes>0 && a.name.length in 1..255 && DriverCatalog.isDriverAsset(a.name))
                require(a.downloadUrl.length<=1500 && (a.sha256==null || a.sha256.matches(Regex("[a-fA-F0-9]{64}"))))
                require(row.game.length<=200 && row.emulator.length<=200 && row.notes.length<=4000)
                require(row.results.all { it.game.length<=200 && it.emulator.length<=200 && it.notes.length<=4000 && it.gpu.length<=200 && it.date.length<=64 })
                row.copy(documentUri=null,creator=url.path.split('/')[1],releaseUrl="",releaseTitle=row.releaseTitle.take(240))
            }.getOrNull()
        }.distinctBy { it.asset.downloadUrl }

        fun decodeExport(value: String): List<SavedDriver> {
            val root = value.trim().let { JSONObject(it) }
            check(root.optInt("version") == 1) { "Unsupported driver library export version" }
            val entries = root.optJSONArray("entries")
                ?: error("The selected file is not a Driver Driver library export")
            require(entries.length()<=10000) { "Too many records to import" }
            return (0 until entries.length()).mapNotNull { runCatching { decode(entries.getJSONObject(it)) }.getOrNull() }
        }

        fun mergeEntries(existing: List<SavedDriver>, imported: List<SavedDriver>): List<SavedDriver> =
            (existing + imported).distinctBy { it.asset.downloadUrl }

        fun encode(entry: SavedDriver): JSONObject = JSONObject().apply {
            put("asset", JSONObject().apply {
                put("id", entry.asset.id); put("name", entry.asset.name); put("url", entry.asset.downloadUrl)
                put("size", entry.asset.sizeBytes); put("count", entry.asset.downloadCount)
                put("sha256", entry.asset.sha256)
            })
            put("pinned",entry.pinned)
            put("results",JSONArray(entry.results.map { r -> JSONArray(listOf(r.game,r.emulator,r.gpu,r.verdict.name,r.notes,r.date)) }))
            put("creator", entry.creator); put("title", entry.releaseTitle); put("releaseUrl", entry.releaseUrl)
            put("uri", entry.documentUri); put("savedAt", entry.savedAt); put("game", entry.game)
            put("emulator", entry.emulator); put("notes", entry.notes); put("verdict", entry.verdict.name)
        }

        fun decode(json: JSONObject): SavedDriver {
            val asset = json.getJSONObject("asset")
            val record = SavedDriver(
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
                json.optBoolean("pinned"),
                json.optJSONArray("results")?.let { rows -> List(rows.length()) {
                    val r=rows.getJSONArray(it)
                    GameResult(r.getString(0),r.getString(1),r.getString(2),DriverVerdict.valueOf(r.getString(3)),r.getString(4),r.getString(5))
                }}.orEmpty(),
            )
            if(!json.has("results") && (record.game.isNotBlank() || record.notes.isNotBlank() || record.emulator.isNotBlank() || record.verdict!=DriverVerdict.UNTESTED))
                return record.copy(results=listOf(GameResult(record.game,record.emulator,"Legacy",record.verdict,record.notes,record.savedAt)))
            return record
        }
    }
}
