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
    private var readError: UiMessage? = null

    fun error(): UiMessage? = readError

    fun all(): List<SavedDriver> = synchronized(lock) {
        try {
            val raw = prefs.getString("entries", "[]") ?: "[]"
            if (cachedJson == raw) return@synchronized entries.value
            val rows = JSONArray(raw)
            val decoded = (0 until rows.length()).map { decode(rows.getJSONObject(it)) }
            publish(raw, decoded)
        } catch (_: Exception) {
            readError = msg(R.string.notes_unreadable)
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
        readError?.let { fail(it) }
        backup(entries)
    }

    fun importJson(value: String): Boolean = mergeImport(prepareImport(value))

    // Preview and confirmation share only sanitized rows. Re-read the local library under
    // the lock on confirmation so any newer notes or downloads always take precedence.
    internal fun mergeImport(preview: ImportPreview): Boolean = synchronized(lock) {
        val imported = preview.rows
        if (imported.isEmpty()) fail(msg(R.string.backup_empty))
        val existing = all()
        val recoveringCorruptData = readError != null
        if (recoveringCorruptData) {
            val recovery = "recovery_" + System.currentTimeMillis()
            prefs.commitStrings(R.string.save_import_failed, recovery to prefs.getString("entries", ""))
        }
        val merged = if (recoveringCorruptData) imported else mergeEntries(existing, imported)
        val raw = JSONArray(merged.map(::encode)).toString()
        prefs.commitStrings(R.string.save_import_failed, "entries" to raw)
        publish(raw, merged)
        recoveringCorruptData
    }

    fun save(entry: SavedDriver, keepNotes: Boolean = false) = synchronized(lock) {
        write(upsert(all(), entry, keepNotes))
    }

    fun setPinned(entry: SavedDriver, pinned: Boolean) = synchronized(lock) {
        val rows = all()
        val current = rows.singleOrNull { it.asset.archiveKey == entry.asset.archiveKey }
            ?: fail(msg(R.string.stale_entry))
        write(rows.map { if (it == current) it.copy(pinned = pinned) else it })
    }

    fun undoForget(entry: SavedDriver) = synchronized(lock) {
        val rows = all()
        if (rows.any { it.asset.archiveKey == entry.asset.archiveKey ||
            entry.documentUri != null && it.documentUri == entry.documentUri }) fail(msg(R.string.kept_newer))
        write(rows + entry)
    }

    fun relink(entry: SavedDriver, uri: String) = synchronized(lock) {
        val rows = all()
        if (entry !in rows || entry.checksum == null) fail(msg(R.string.stale_entry))
        if (rows.any { it != entry && it.documentUri == uri }) fail(msg(R.string.already_linked_elsewhere))
        write(rows.map { if (it == entry) entry.copy(documentUri = uri, relinked = true, removedByUser = false) else it })
    }

    fun deleteArchive(entry: SavedDriver, delete: () -> Boolean) = synchronized(lock) {
        val rows = all()
        val uri = requireNotNull(entry.documentUri)
        if (entry.pinned || entry.relinked || rows.singleOrNull { it.documentUri == uri } != entry)
            fail(msg(R.string.delete_protected))
        if (!delete()) fail(msg(R.string.delete_failed))
        try {
            write(rows.map { if (it.documentUri == uri) it.copy(documentUri = null, removedByUser = true) else it })
        } catch (_: Exception) {
            fail(msg(R.string.deleted_not_recorded))
        }
    }

    fun forget(entry: SavedDriver) = synchronized(lock) {
        val rows = all()
        if (entry.pinned || entry !in rows) fail(msg(R.string.stale_entry))
        write(rows - entry)
    }

    private fun write(entries: List<SavedDriver>) {
        readError?.let { fail(it) }
        val raw = JSONArray(entries.map(::encode)).toString()
        prefs.commitStrings(R.string.library_write_failed, "entries" to raw)
        publish(raw, entries)
    }

    internal class ImportPreview(val rows: List<SavedDriver>, val total: Int) {
        fun countNew(current: List<SavedDriver>): Int {
            val known = current.mapTo(hashSetOf()) { it.asset.archiveKey }
            return rows.count { it.asset.archiveKey !in known }
        }
    }

    companion object {
        private val lock = Any()

        const val MAX_BACKUP_CHARS = 4_000_000
        private const val MAX_BACKUP_ENTRIES = 10_000

        internal fun backup(entries: List<SavedDriver>): String {
            if (entries.isEmpty()) fail(msg(R.string.export_empty))
            if (entries.size > MAX_BACKUP_ENTRIES) fail(msg(R.string.over_driver_limit))
            val result = StringBuilder("{\"version\":1,\"entries\":[")
            entries.forEachIndexed { index, entry ->
                // Document grants belong to this installation. Keep file paths out of exported notes.
                val row = encode(entry.copy(documentUri = null, relinked = false, confirmedGpu = null)).toString()
                if (index > 0) result.append(',')
                if (row.length > MAX_BACKUP_CHARS - result.length - 2) fail(msg(R.string.over_text_limit))
                result.append(row)
            }
            return result.append("]}").toString()
        }

        internal fun upsert(entries: List<SavedDriver>, entry: SavedDriver, keepNotes: Boolean): List<SavedDriver> {
            val old = entries.firstOrNull { it.asset.archiveKey == entry.asset.archiveKey }
            // A relink can claim a candidate while its contents are being checked.
            // Only guard new links so older shared records remain editable and repairable.
            if ((old == null || keepNotes) && entry.documentUri != null && entry.documentUri != old?.documentUri &&
                entries.any { it.documentUri == entry.documentUri }) fail(msg(R.string.already_linked_elsewhere))
            if (old == null) return entries + entry
            val updated = when {
                !keepNotes -> old.copy(game = entry.game, emulator = entry.emulator, notes = entry.notes,
                    verdict = entry.verdict, results = (old.results + entry.results).distinct())
                entry.documentUri == null -> old
                else -> {
                    if (old.checksum != null && !old.checksum.equals(entry.checksum, true))
                        fail(msg(R.string.original_kept))
                    entry.copy(game = old.game, emulator = old.emulator, notes = old.notes,
                        verdict = old.verdict, pinned = old.pinned, results = old.results)
                }
            }
            return entries.map { if (it == old) updated else it }
        }

        fun importRows(value: String) = prepareImport(value).rows

        internal fun prepareImport(value: String): ImportPreview {
            val entries = backupEntries(value)
            val rows = (0 until entries.length()).asSequence()
                .mapNotNull { index -> runCatching { sanitize(decode(entries.getJSONObject(index))) }.getOrNull() }
                .distinctBy { it.asset.archiveKey }.toList()
            return ImportPreview(rows, entries.length())
        }

        private fun sanitize(row: SavedDriver): SavedDriver {
            val a = row.asset
            val repo = requireNotNull(a.repository())
            require(a.id > 0 && a.sizeBytes > 0 && a.name.length in 1..255 && DriverCatalog.isDriverAsset(a.name))
            require(a.downloadUrl.length <= 1500 && DownloadPolicy.validDigest(a))
            require(row.game.length <= 200 && row.emulator.length <= 200 && row.notes.length <= 4000)
            require(row.results.all {
                it.game.length <= 200 && it.emulator.length <= 200 && it.notes.length <= 4000 &&
                    it.gpu.length <= 200 && it.date.length <= 64
            })
            require(DownloadPolicy.validDigest(row.localSha256))
            return row.copy(documentUri = null, relinked = false, fromBackup = true, confirmedGpu = null,
                creator = repo.substringBefore('/'), releaseUrl = "", releaseTitle = row.releaseTitle.take(240))
        }

        private fun backupEntries(value: String): JSONArray {
            require(value.length <= MAX_BACKUP_CHARS)
            val root = value.trim().let { JSONObject(it) }
            if (root.optInt("version") != 1) fail(msg(R.string.backup_version))
            val entries = root.optJSONArray("entries")
                ?: fail(msg(R.string.invalid_library))
            if (entries.length() > MAX_BACKUP_ENTRIES) fail(msg(R.string.too_many_records))
            return entries
        }

        fun decodeExport(value: String): List<SavedDriver> {
            val entries = backupEntries(value)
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
            if (entry.fromBackup) put("fromBackup", true)
            entry.confirmedGpu?.let { put("confirmedGpu", it) }
            if (entry.removedByUser) put("removedByUser", true)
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
                json.optBoolean("removedByUser"),
                // Prior versions also stripped releaseUrl on restore.
                json.optBoolean("fromBackup", json.optBoolean("relinked") && json.optString("releaseUrl").isBlank()),
                json.optString("confirmedGpu").takeIf { it.isNotBlank() },
            )
            if(!json.has("results") && (record.game.isNotBlank() || record.notes.isNotBlank() || record.emulator.isNotBlank() || record.verdict!=DriverVerdict.UNTESTED))
                return record.copy(results=listOf(GameResult(record.game,record.emulator,"Legacy",record.verdict,record.notes,record.savedAt)))
            return record
        }
    }
}
