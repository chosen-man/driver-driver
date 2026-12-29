package com.ubercharged.driverdriver

import android.content.Context
import androidx.core.net.toUri
import java.time.Instant

data class WorkingSetup(val entry: SavedDriver, val result: GameResult)

/** Tests are appended in order. Untested notes do not override a completed test. */
fun SavedDriver.currentSuccesses(): List<GameResult> =
    results.asReversed().asSequence()
        .filter { it.verdict != DriverVerdict.UNTESTED }
        .distinctBy { Triple(it.game.trim().lowercase(), it.emulator.trim().lowercase(), it.gpu.trim().lowercase()) }
        .filter { it.verdict == DriverVerdict.WORKS }
        .toList()

fun SavedDriver.matchesSearch(
    query: String, successesOnly: List<GameResult>? = null,
    verdictLabel: (DriverVerdict) -> String = { it.name },
): Boolean {
    if (successesOnly != null && successesOnly.isEmpty()) return false
    if (query.isBlank()) return true
    if (listOf(asset.name, creator, releaseTitle).any { it.contains(query, true) }) return true
    if (successesOnly == null && listOf(game, emulator, notes).any { it.contains(query, true) }) return true
    return (successesOnly ?: results).any { result ->
        result.game.contains(query, true) || result.emulator.contains(query, true) ||
            result.gpu.contains(query, true) || result.notes.contains(query, true) ||
            verdictLabel(result.verdict).contains(query, true) || result.date.contains(query, true)
    }
}

fun workingSetups(entries: List<SavedDriver>, title: String, gpu: String): List<WorkingSetup> {
    if (title.isBlank()) return emptyList()
    // A later failed test supersedes success for that archive and emulator only.
    return entries.flatMap { entry ->
        entry.currentSuccesses().filter {
            it.game.trim().equals(title.trim(), true) && it.gpu.trim().equals(gpu.trim(), true)
        }.map { WorkingSetup(entry, it) }
    }.sortedByDescending { runCatching { Instant.parse(it.result.date) }.getOrNull() }
        .distinctBy { it.result.emulator.trim().lowercase() }
}

enum class FileCheck(@androidx.annotation.StringRes val label: Int, val problem: Boolean = false) {
    PRESENT(R.string.file_found),
    VERIFIED(R.string.matches_github),
    BACKUP_MATCH(R.string.matches_backup),
    LOCAL_MATCH(R.string.matches_local),
    NO_HASH(R.string.matches_size),
    MISSING(R.string.unavailable_file, true),
    CHANGED(R.string.file_differs, true),
    UNREADABLE(R.string.unreadable, true)
}

fun checkArchive(context: Context, entry: SavedDriver, deep: Boolean = true, cancelled: () -> Boolean = { false }): FileCheck {
    val uri = entry.documentUri ?: return FileCheck.MISSING
    return try {
        val file = uri.toUri()
        val info = context.fileInfo(file)
        when {
            info == null -> FileCheck.MISSING
            info.size != null && info.size != entry.asset.sizeBytes -> FileCheck.CHANGED
            !deep && info.size != null && entry.checksum != null -> FileCheck.PRESENT
            entry.checksum == null -> if (info.size == null) FileCheck.UNREADABLE else FileCheck.NO_HASH
            !DriverDownloader(context).verify(file, entry.asset.copy(sha256 = entry.checksum), cancelled) -> FileCheck.CHANGED
            entry.fromBackup -> FileCheck.BACKUP_MATCH
            entry.asset.sha256 == null -> FileCheck.LOCAL_MATCH
            else -> FileCheck.VERIFIED
        }
    } catch (cancelled: java.util.concurrent.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        FileCheck.UNREADABLE
    }
}

internal fun FileCheck.verified() = this == FileCheck.VERIFIED || this == FileCheck.LOCAL_MATCH || this == FileCheck.BACKUP_MATCH

/** A missing release on a short or offline page is not evidence that GitHub replaced it. */
internal fun replacements(entries: List<SavedDriver>, releases: List<DriverRelease>): Map<String, Pair<DriverRelease, DriverAsset>> {
    val byUrl = releases.flatMap { release -> release.assets.map { it.downloadUrl to (release to it) } }.toMap()
    return entries.mapNotNull { entry ->
        val current = byUrl[entry.asset.downloadUrl] ?: return@mapNotNull null
        if (current.second.archiveKey == entry.asset.archiveKey) null else entry.asset.archiveKey to current
    }.toMap()
}

internal fun requiresReview(asset: DriverAsset, entries: List<SavedDriver>, check: FileCheck?): Boolean {
    if (check?.problem == true) return true
    if (entries.any { it.asset.archiveKey == asset.archiveKey && it.verdict == DriverVerdict.ISSUES }) return true
    return entries.any { it.asset.downloadUrl == asset.downloadUrl && it.asset.archiveKey != asset.archiveKey } &&
        entries.none { it.asset.archiveKey == asset.archiveKey && it.documentUri != null }
}

fun validArchiveName(name: String, asset: DriverAsset): Boolean {
    val base = archiveBaseName(asset.name)
    val original = DriverCatalog.safeFileName(asset.name)
    fun matches(candidate: String) = candidate == base || candidate == original
    if (matches(name)) return true
    if (!name.startsWith("${asset.id}-")) return false
    val tail = name.removePrefix("${asset.id}-")
    return matches(tail) || (tail.substringBefore('-').toIntOrNull()?.let { it > 0 } == true &&
        matches(tail.substringAfter('-', "")))
}

internal fun recentlyTestedGames(library: List<SavedDriver>): List<String> =
    library.asSequence().flatMap { it.results }
        .filter { it.verdict != DriverVerdict.UNTESTED && it.game.isNotBlank() }
        .sortedByDescending { runCatching { Instant.parse(it.date) }.getOrNull() }
        .map { it.game.trim() }
        .distinctBy { it.lowercase() }
        .take(5)
        .toList()
