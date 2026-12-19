package com.ubercharged.driverdriver

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** Local records only. Notes and game names are never sent to GitHub. */
class DriverLibrary(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("driver_library", Context.MODE_PRIVATE)
    private val library = MutableStateFlow<List<SavedDriver>>(emptyList())
    val entries = library.asStateFlow()
    private var cachedJson: String? = null
    @Volatile
    private var readError: String? = null

    fun error(): String? = readError

    fun all(): List<SavedDriver> = synchronized(lock) {
        try {
            val raw = prefs.getString("entries", "[]") ?: "[]"
            if (cachedJson == raw) return@synchronized entries.value
            val rows = JSONArray(raw)
            val decoded = (0 until rows.length()).map { decode(rows.getJSONObject(it)) }
            publish(raw, decoded)
        } catch (_: Exception) {
            readError = "Saved driver notes could not be read. They have been left untouched."
            cachedJson = null
            library.value = emptyList()
            emptyList()
        }
    }

    private fun publish(raw: String, rows: List<SavedDriver>): List<SavedDriver> {
        readError = null
        cachedJson = raw
        library.value = rows.sortedByDescending { it.savedAt }
        return library.value
    }

    fun exportJson(): String = synchronized(lock) {
        val entries = all()
        check(readError == null) { readError ?: "Saved driver notes could not be read." }
        backup(entries)
    }

    fun importJson(value: String): Boolean = synchronized(lock) {
        val imported = importRows(value)
        require(imported.isNotEmpty()) { "The backup is empty" }
        val existing = all()
        val recoveringCorruptData = readError != null
        if (recoveringCorruptData) check(prefs.edit().putString("recovery_"+System.currentTimeMillis(),prefs.getString("entries","")).commit())
        val merged = if (recoveringCorruptData) imported else mergeEntries(existing, imported)
        val raw = JSONArray(merged.map(::encode)).toString()
        check(prefs.edit().putString("entries", raw).commit()) {
            "Could not save the imported driver library"
        }
        publish(raw, merged)
        recoveringCorruptData
    }

    fun save(entry: SavedDriver, keepNotes: Boolean = false) = synchronized(lock) {
        write(upsert(all(), entry, keepNotes))
    }

    fun relink(entry: SavedDriver, uri: String) = synchronized(lock) {
        val rows = all()
        check(entry in rows && entry.checksum != null) { "Entry changed. Review your saved driver and try again." }
        check(rows.none { it != entry && it.documentUri == uri }) { "This file is already linked to another driver." }
        write(rows.map { if (it == entry) entry.copy(documentUri = uri, relinked = true) else it })
    }

    fun deleteArchive(entry: SavedDriver, delete: () -> Boolean) = synchronized(lock) {
        val rows = all()
        val uri = requireNotNull(entry.documentUri)
        check(!entry.pinned && !entry.relinked && rows.singleOrNull { it.documentUri == uri } == entry) {
            "File shared, pinned or changed. Refresh the library."
        }
        check(delete()) { "Could not delete this file" }
        try {
            write(rows.map { if (it.documentUri == uri) it.copy(documentUri = null) else it })
        } catch (_: Exception) {
            error("File deleted. Couldn’t save the change to My drivers. Check available storage.")
        }
    }

    fun forget(entry: SavedDriver) = synchronized(lock) {
        val rows = all()
        check(!entry.pinned && entry in rows) { "Entry changed. Review it before trying again." }
        write(rows - entry)
    }

    private fun write(entries: List<SavedDriver>) {
        check(readError == null) { readError ?: "Saved driver notes could not be read." }
        val raw = JSONArray(entries.map(::encode)).toString()
        check(prefs.edit().putString("entries", raw).commit()) { "Could not save My drivers. Check available storage." }
        publish(raw, entries)
    }

    companion object {
        private val lock = Any()

        const val MAX_BACKUP_CHARS = 4_000_000
        private const val MAX_BACKUP_ENTRIES = 10_000

        internal fun backup(entries: List<SavedDriver>): String {
            check(entries.isNotEmpty()) { "Save a driver before exporting your library." }
            check(entries.size <= MAX_BACKUP_ENTRIES) { "This library exceeds the 10,000 driver restore limit. No backup written." }
            val result = StringBuilder("{\"version\":1,\"entries\":[")
            entries.forEachIndexed { index, entry ->
                // Document grants belong to this installation. Keep file paths out of exported notes.
                val row = encode(entry.copy(documentUri = null, relinked = false)).toString()
                if (index > 0) result.append(',')
                check(row.length <= MAX_BACKUP_CHARS - result.length - 2) {
                    "This library exceeds the 4 million character restore limit. No backup written."
                }
                result.append(row)
            }
            return result.append("]}").toString()
        }

        internal fun upsert(entries: List<SavedDriver>, entry: SavedDriver, keepNotes: Boolean): List<SavedDriver> {
            val old = entries.firstOrNull { it.asset.archiveKey == entry.asset.archiveKey }
                ?: return entries + entry
            val updated = when {
                !keepNotes -> old.copy(game = entry.game, emulator = entry.emulator, notes = entry.notes,
                    verdict = entry.verdict, results = entry.results, pinned = entry.pinned)
                entry.documentUri == null -> old
                else -> {
                    check(old.checksum == null || old.checksum.equals(entry.checksum, true)) {
                        "File contents changed. Your original record was kept."
                    }
                    entry.copy(game = old.game, emulator = old.emulator, notes = old.notes,
                        verdict = old.verdict, pinned = old.pinned, results = old.results)
                }
            }
            return entries.map { if (it == old) updated else it }
        }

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
                require(row.localSha256 == null || row.localSha256.matches(Regex("[a-fA-F0-9]{64}")))
                row.copy(documentUri=null,relinked=false,creator=url.path.split('/')[1],releaseUrl="",releaseTitle=row.releaseTitle.take(240))
            }.getOrNull()
        }.distinctBy { it.asset.archiveKey }

        fun decodeExport(value: String): List<SavedDriver> {
            require(value.length <= MAX_BACKUP_CHARS) { "Backup exceeds 4 million characters" }
            val root = value.trim().let { JSONObject(it) }
            check(root.optInt("version") == 1) { "Unsupported driver library export version" }
            val entries = root.optJSONArray("entries")
                ?: error("The selected file is not a Driver Driver library export")
            require(entries.length() <= MAX_BACKUP_ENTRIES) { "Too many records to import" }
            return (0 until entries.length()).mapNotNull { runCatching { decode(entries.getJSONObject(it)) }.getOrNull() }
        }

        fun mergeEntries(existing: List<SavedDriver>, imported: List<SavedDriver>): List<SavedDriver> =
            (existing + imported).distinctBy { it.asset.archiveKey }

        fun encode(entry: SavedDriver): JSONObject = JSONObject().apply {
            put("asset", JSONObject().apply {
                put("id", entry.asset.id); put("name", entry.asset.name); put("url", entry.asset.downloadUrl)
                put("size", entry.asset.sizeBytes); put("count", entry.asset.downloadCount)
                put("sha256", entry.asset.sha256)
            })
            put("pinned",entry.pinned)
            put("localSha256", entry.localSha256)
            put("relinked", entry.relinked)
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
                json.optString("localSha256").takeIf { it.isNotBlank() && it != "null" },
                json.optBoolean("relinked"),
            )
            if(!json.has("results") && (record.game.isNotBlank() || record.notes.isNotBlank() || record.emulator.isNotBlank() || record.verdict!=DriverVerdict.UNTESTED))
                return record.copy(results=listOf(GameResult(record.game,record.emulator,"Legacy",record.verdict,record.notes,record.savedAt)))
            return record
        }
    }
}
