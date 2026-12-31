package com.ubercharged.driverdriver

import android.content.Context
import org.json.JSONObject

private val edenTitleId = Regex("[0-9A-F]{16}")
private val edenChip = Regex("[A-Za-z0-9][A-Za-z0-9 _+.-]{1,63}")
private val edenGpu = Regex("Adreno [678][0-9]{2}")
private val edenZipName = Regex("""(?i)[a-z0-9][a-z0-9._()+ -]{0,179}\.zip""")

internal fun validEdenArchiveName(name: String) = name.matches(edenZipName) && ".." !in name

/** Only the fields needed for a game match. Never keep the clipboard, path or developer. */
internal data class EdenTitle(val name: String, val id: String, val revision: String) {
    companion object {
        private val unsafe = Regex("""[\p{Cc}\p{Cf}\\]|://""")
        private val version = Regex("""[a-zA-Z0-9][a-zA-Z0-9 ._+()-]{0,47}""")
        private val inputId = Regex("[0-9a-fA-F]{16}")
        fun validName(value: String) = value.trim().let {
            it.length in 1..160 && !unsafe.containsMatchIn(it) && !it.startsWith("/")
        }
        fun validId(value: String) = value.trim().let { inputId.matches(it) && it.any { ch -> ch != '0' } }
        fun validRevision(value: String) = value.trim().let { version.matches(it) && it.any { ch -> ch in '0'..'9' } }

        fun create(name: String, id: String, revision: String): EdenTitle? {
            // Validate before case folding. A Unicode ligature can expand into multiple ASCII digits.
            if (!validName(name) || !validId(id) || !validRevision(revision)) return null
            return EdenTitle(name.trim(), id.trim().uppercase(), revision.trim())
        }

        // The standard Eden build localizes all four labels. Match their layout, never the path.
        fun parse(text: String): EdenTitle? {
            if (text.length > 8192) return null
            val lines = text.trim().lines().map { it.trim() }
            if (lines.size != 5 || !lines.drop(1).all { " - " in it || it.endsWith(" -") }) return null
            return create(lines[0], lines[2].substringAfter(" - ", ""), lines[4].substringAfter(" - ", ""))
        }
    }
}

internal data class EdenDevice(
    val chip: String, val gpu: String, val os: String, val eden: String,
    val sdk: Int, val page: Int, val arm64: Boolean,
) {
    val supportsCustom get() = arm64 && sdk >= 31 && page in setOf(4096, 16384) &&
        chip.matches(edenChip) &&
        chip.lowercase() !in setOf("unknown", "none", "null", "generic", "unavailable") &&
        os.isNotBlank() && !os.equals("unknown", true) &&
        gpu.matches(edenGpu) && eden.isNotBlank()
}

// A picker result may arrive in a new process before the library or GPU probe has loaded.
// Bind the request to an exact test, without saving a path or permission to an Eden document.
internal fun edenPickerKey(game: EdenTitle, device: EdenDevice, file: SavedDriver?, folder: Boolean): String =
    listOf(if (folder) "folder" else "settings", game.id, game.revision, device.eden, device.os,
        device.chip, device.gpu, device.page.toString(), device.sdk.toString(), device.arm64.toString(),
        file?.asset?.archiveKey.orEmpty(), file?.asset?.name.orEmpty(), file?.savedAt.orEmpty())
        .joinToString("") { "${it.length}:$it" }

internal enum class EdenTestStatus { READY, STALE, NEEDS_COPY, MISMATCH }

// A completed check that contradicts a choice applies to the whole game until a new
// selection is confirmed. Navigating back and picking the ZIP again is not a recheck.
internal fun EdenSelection.updateGameChecks(
    checks: List<String>, id: String, filename: String?, key: String,
): ArrayList<String> = ArrayList(checks.filterNot { it.startsWith("$id:") }).apply {
    // Keep only a key already owned by DD. Never retain a path from the user's INI.
    add("$id:" + if (confirms(filename)) key else "")
}

internal fun edenTestStatus(
    title: EdenTitle, device: EdenDevice, chosen: String?, file: SavedDriver?, system: Boolean, checks: List<String>,
    verifiedCopy: String? = null,
): EdenTestStatus = when {
    system != (file == null) || chosen != edenPickerKey(title, device, file, folder = false) -> EdenTestStatus.STALE
    // An INI identifies a filename, never the bytes in it. A failed or cancelled
    // folder selection cannot prove that the copy inside Eden is this archive.
    !system && verifiedCopy != chosen -> EdenTestStatus.NEEDS_COPY
    checks.any { it.startsWith(title.id + ":") && it != title.id + ":" + chosen } -> EdenTestStatus.MISMATCH
    else -> EdenTestStatus.READY
}

/** A new download, including a replacement using the old URL, needs its own test. */
internal data class EdenChoice(val archive: String, val name: String, val downloaded: String) {
    // Existing records use DriverAsset.archiveKey (id:size:sha256:url). A publisher
    // can ship identical bytes under another filename, asset ID or release URL.
    val publishedDigest: String?
        get() {
            val fields = archive.split(':', limit = 4)
            if (fields.size != 4) return null
            return fields[2].takeIf { DownloadPolicy.validDigest(it) }
        }

    companion object {
        fun of(entry: SavedDriver) = EdenChoice(entry.asset.archiveKey, entry.asset.name, entry.savedAt)
    }
}

// A digest can veto a fallback. It never transfers a successful test to a new download.
private fun EdenChoice?.sameDriverAs(other: EdenChoice?): Boolean {
    if (this == null || other == null) return this == other
    if (archive == other.archive) return true
    val digest = publishedDigest ?: return false
    return digest.equals(other.publishedDigest, ignoreCase = true)
}

internal data class EdenRecord(
    val title: EdenTitle, val device: EdenDevice, val choice: EdenChoice?,
    val verdict: DriverVerdict, val testedAt: Long,
) {
    fun matches(game: EdenTitle, current: EdenDevice) = title.id == game.id &&
        title.revision == game.revision && device == current && device.eden.isNotBlank() &&
        verdict == DriverVerdict.WORKS && (choice == null || current.supportsCustom)

    fun lastFile(entries: List<SavedDriver>, game: EdenTitle, current: EdenDevice): SavedDriver? {
        if (title.id != game.id || title.revision != game.revision || device != current || choice == null) return null
        return entries.singleOrNull { EdenChoice.of(it) == choice }?.takeIf { edenCanReview(it, current) }
    }

    fun resolve(entries: List<SavedDriver>, game: EdenTitle, current: EdenDevice): SavedDriver? {
        if (!matches(game, current) || choice == null) return null
        val file = lastFile(entries, game, current) ?: return null
        if (entries.count { it.asset.downloadUrl == file.asset.downloadUrl } != 1 ||
            !edenEligible(file, current) || file.verdict == DriverVerdict.ISSUES) return null
        val last = file.results.lastOrNull {
            it.game.equals(title.name, true) && it.emulator.startsWith("Eden", true) &&
                it.gpu == current.gpu && it.verdict != DriverVerdict.UNTESTED
        }
        if (last?.verdict == DriverVerdict.ISSUES) return null
        return file
    }

    fun encode() = JSONObject().apply {
        put("game", title.name); put("id", title.id); put("revision", title.revision)
        put("chip", device.chip); put("gpu", device.gpu); put("os", device.os); put("eden", device.eden)
        put("sdk", device.sdk); put("page", device.page); put("arm64", device.arm64)
        put("system", choice == null)
        choice?.let { put("file", it.archive); put("name", it.name); put("downloaded", it.downloaded) }
        put("result", verdict.name); put("at", testedAt)
    }.toString()

    companion object {
        fun decode(raw: String): EdenRecord? = runCatching {
            val row = JSONObject(raw)
            with(row) {
                val title = EdenTitle.create(getString("game"), getString("id"), getString("revision")) ?: return null
                val device = EdenDevice(getString("chip"), getString("gpu"), getString("os"), getString("eden"),
                    getInt("sdk"), getInt("page"), getBoolean("arm64"))
                val choice = if (getBoolean("system")) null else
                    EdenChoice(getString("file"), getString("name"), getString("downloaded"))
                EdenRecord(title, device, choice, DriverVerdict.valueOf(getString("result")), getLong("at"))
            }
        }.getOrNull()
    }
}

/** Never import a suggestion from a backup, shared link or free-form note. */
internal fun edenLocalFile(entry: SavedDriver): Boolean {
    val asset = entry.asset
    val repo = asset.repository() ?: return false
    return entry.documentUri?.startsWith("content://") == true && !entry.fromBackup && !entry.relinked &&
        !entry.removedByUser && entry.savedAt.isNotBlank() && asset.id > 0 && asset.sha256 != null &&
        DownloadPolicy.validDigest(asset) && asset.sizeBytes in 1..(64L shl 20) &&
        validEdenArchiveName(asset.name) &&
        DriverCatalog.curated.any { it.repo.equals(repo, true) } &&
        (repo == DriverCatalog.DROID || runCatching {
            java.net.URI(asset.downloadUrl).path.substringAfterLast('/') == asset.name
        }.getOrDefault(false))
}

// Evaluate the full publisher record before it becomes a library entry. Never invent a stable
// release from a filename, a saved URL, a user-selected GPU family or a restored note.
internal fun confirmedGpuForEden(
    release: DriverRelease?, asset: DriverAsset, detected: DeviceProfile, sdk: Int,
): String? {
    if (release == null || asset.sha256 == null || !detected.label.matches(edenGpu) ||
        release.assets.singleOrNull { it.id == asset.id || it.name == asset.name } != asset ||
        DriverCatalog.curated.none { it.repo == release.sourceRepo }) return null
    val match = DeviceAdvisor.match(release, asset, detected)
    return detected.label.takeIf { DownloadPolicy.automatic(release, asset, match, sdk) }
}

private fun edenAssessment(entry: SavedDriver, device: EdenDevice): DeviceAdvisor.Match? {
    if (!edenLocalFile(entry) || !device.arm64) return null
    val file = entry.asset
    val repo = file.repository() ?: return null
    if (repo == DriverCatalog.MESA_LIBRARY || repo == DriverCatalog.PANVK || repo == DriverCatalog.ARMS) return null
    // Avoid inferring GPU support from the release title or a sibling file.
    val release = DriverRelease(repo, entry.creator, file.downloadUrl.substringBeforeLast('/').substringAfterLast('/'),
        entry.releaseTitle, "", entry.releaseUrl, false, listOf(file), originalAssetCount = 2)
    val gpu = Hardware.identify(device.gpu, null, null)
    return DeviceAdvisor.match(release, file, gpu)
}

internal fun edenCanReview(entry: SavedDriver, device: EdenDevice): Boolean {
    val match = edenAssessment(entry, device) ?: return false
    return match != DeviceAdvisor.Match.MISMATCH && match != DeviceAdvisor.Match.OTHER
}

internal fun edenEligible(entry: SavedDriver, device: EdenDevice): Boolean {
    if (!device.supportsCustom || entry.confirmedGpu != device.gpu || !edenCanReview(entry, device)) return false
    val repo = entry.asset.repository() ?: return false
    return !DriverCatalog.isManual(repo) && repo != DriverCatalog.BANNER &&
        DownloadPolicy.requirement(repo, entry.asset.name)?.met(device.sdk, device.arm64) != false
}

/** Keep one earlier success for the exact setup. Never revive the failed choice,
 * including a second download of the same archive or a stale record from another build. */
internal fun EdenRecord.recoveryFrom(previous: EdenRecord?, older: EdenRecord?): EdenRecord? {
    if (previous == null || previous.title.id != title.id || previous.device != device ||
        previous.title.revision != title.revision) return null
    return listOfNotNull(previous, older).firstOrNull { candidate ->
        candidate.matches(title, device) && candidate.testedAt in 1L..testedAt &&
            !candidate.choice.sameDriverAs(choice) &&
            (previous.verdict != DriverVerdict.ISSUES || !candidate.choice.sameDriverAs(previous.choice))
    }
}

internal data class EdenWorkingSetup(val file: SavedDriver?)

internal data class EdenTests(
    val recent: List<EdenRecord> = emptyList(),
    val recovery: Map<String, EdenRecord> = emptyMap(),
) {
    fun workingSetup(game: EdenTitle, device: EdenDevice, library: List<SavedDriver>): EdenWorkingSetup? {
        val last = recent.singleOrNull { it.title.id == game.id } ?: return null
        val candidate = when (last.verdict) {
            DriverVerdict.WORKS -> last
            DriverVerdict.ISSUES -> last.recoveryFrom(recovery[game.id], null)
            else -> null
        } ?: return null
        if (!candidate.matches(game, device)) return null
        if (candidate.choice == null) return EdenWorkingSetup(null)
        return candidate.resolve(library, game, device)?.let(::EdenWorkingSetup)
    }
}

internal class EdenHistory(context: Context) {
    private val prefs = context.getSharedPreferences("eden_results_v1", Context.MODE_PRIVATE)

    // The original keys remain readable by beta.3. A recovery entry never creates a
    // second game in the list and cannot survive without its corresponding latest test.
    fun snapshot(): EdenTests = synchronized(lock) {
        val data = prefs.all
        val recent = data.mapNotNull { (key, raw) ->
            if (!edenTitleId.matches(key)) null else (raw as? String)?.let(EdenRecord::decode)?.takeIf { it.title.id == key }
        }.sortedByDescending { it.testedAt }
        val recovery = buildMap {
            for (row in recent) {
                val raw = data["previous:" + row.title.id] as? String ?: continue
                val previous = EdenRecord.decode(raw) ?: continue
                row.recoveryFrom(previous, null)?.let { put(row.title.id, it) }
            }
        }
        EdenTests(recent, recovery)
    }

    fun all() = snapshot().recent

    private fun get(id: String) = prefs.getString(id, null)?.let(EdenRecord::decode)

    fun remember(record: EdenRecord) = synchronized(lock) { remember(record, get(record.title.id)) }

    // A device rotation or a second window can outlive the test it started with.
    fun remember(record: EdenRecord, expected: EdenRecord?) = synchronized(lock) {
        require(record.verdict != DriverVerdict.UNTESTED && record.device.eden.isNotBlank())
        val id = record.title.id
        val current = get(id)
        if (current != expected || current == null && prefs.contains(id)) fail(msg(R.string.stale_entry))
        val older = record.recoveryFrom(current, get("previous:$id"))
        save(id, record, older)
    }

    fun forget(record: EdenRecord) = synchronized(lock) {
        if (get(record.title.id) == record) save(record.title.id, null, null)
    }

    private fun save(id: String, latest: EdenRecord?, older: EdenRecord?) {
        prefs.commitStrings(R.string.eden_save_failed, id to latest?.encode(), "previous:$id" to older?.encode())
    }

    private companion object { val lock = Any() }
}
