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

private fun GameResult.testTime(): Instant? = runCatching { Instant.parse(date) }.getOrNull()

fun workingSetups(entries: List<SavedDriver>, title: String, gpu: String): List<WorkingSetup> {
    if (title.isBlank()) return emptyList()
    // A later failed test supersedes success for that archive and emulator only.
    val game = title.trim()
    val model = gpu.trim()
    return entries.flatMap { entry ->
        entry.currentSuccesses().mapNotNull {
            if (it.game.trim().equals(game, true) && it.gpu.trim().equals(model, true))
                WorkingSetup(entry, it) to it.testTime() else null
        }
    }.sortedByDescending { it.second }.map { it.first }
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
    DISCONNECTED(R.string.storage_disconnected, true),
    UNREADABLE(R.string.unreadable, true)
}

fun checkArchive(context: Context, entry: SavedDriver, deep: Boolean = true, cancelled: () -> Boolean = { false }): FileCheck {
    val file = entry.documentUri?.toUri() ?: return FileCheck.MISSING
    return try {
        val info = context.fileInfo(file)
        when {
            info == null -> if (context.disconnected(file)) FileCheck.DISCONNECTED else FileCheck.MISSING
            info.size != null && info.size != entry.asset.sizeBytes -> FileCheck.CHANGED
            !deep && info.size != null && entry.checksum != null -> FileCheck.PRESENT
            entry.checksum == null -> if (info.size == null) FileCheck.UNREADABLE else FileCheck.NO_HASH
            !DriverDownloader(context).verify(file, entry.asset.copy(sha256 = entry.checksum), cancelled, info.size) -> FileCheck.CHANGED
            entry.fromBackup -> FileCheck.BACKUP_MATCH
            entry.asset.sha256 == null -> FileCheck.LOCAL_MATCH
            else -> FileCheck.VERIFIED
        }
    } catch (cancelled: java.util.concurrent.CancellationException) {
        throw cancelled
    } catch (_: Exception) {
        if (runCatching { context.disconnected(file) }.getOrDefault(false)) FileCheck.DISCONNECTED
        else FileCheck.UNREADABLE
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

internal fun recentlyTestedGames(library: List<SavedDriver>): List<String> {
    // Keep only the five visible titles. Parse each timestamp once. Equal dates preserve input
    // order, and a missing or unparseable date sorts after every dated result.
    data class Recent(val name: String, val key: String, val date: Instant?)
    val top = ArrayList<Recent>(6)
    for (entry in library) for (result in entry.results) {
        if (result.verdict == DriverVerdict.UNTESTED || result.game.isBlank()) continue
        val time = result.testTime()
        if (top.size == 5 && compareValues(time, top.last().date) <= 0) continue
        val name = result.game.trim()
        val key = name.lowercase()
        val existing = top.indexOfFirst { it.key == key }
        if (existing >= 0) {
            if (compareValues(time, top[existing].date) <= 0) continue
            top.removeAt(existing)
        }
        val position = top.indexOfFirst { compareValues(time, it.date) > 0 }
        top.add(if (position < 0) top.size else position, Recent(name, key, time))
        if (top.size > 5) top.removeAt(5)
    }
    return top.map { it.name }
}
