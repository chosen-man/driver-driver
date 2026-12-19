package com.ubercharged.driverdriver

import android.content.Context
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import java.time.Instant

data class WorkingSetup(val entry: SavedDriver, val result: GameResult)

/** Tests are appended in order. Untested notes do not override a completed test. */
fun SavedDriver.currentSuccesses(): List<GameResult> =
    results.asReversed().asSequence()
        .filter { it.verdict != DriverVerdict.UNTESTED }
        .distinctBy { Triple(it.game.trim().lowercase(), it.emulator.trim().lowercase(), it.gpu.trim().lowercase()) }
        .filter { it.verdict == DriverVerdict.WORKS }
        .toList()

fun SavedDriver.matchesSearch(query: String, successesOnly: List<GameResult>? = null): Boolean {
    if (successesOnly != null && successesOnly.isEmpty()) return false
    if (query.isBlank()) return true
    if (listOf(asset.name, creator, releaseTitle).any { it.contains(query, true) }) return true
    if (successesOnly == null && listOf(game, emulator, notes).any { it.contains(query, true) }) return true
    return (successesOnly ?: results).any { result ->
        result.game.contains(query, true) || result.emulator.contains(query, true) ||
            result.gpu.contains(query, true) || result.notes.contains(query, true) ||
            result.verdict.label.contains(query, true) || result.date.contains(query, true)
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

enum class FileCheck(val label: String) {
    VERIFIED("Checksum matches"), NO_HASH("Size matches • no published checksum"),
    MISSING("File unavailable • check folder access"), CHANGED("File differs from saved archive"),
    UNREADABLE("Could not read file")
}

fun checkArchive(context: Context, entry: SavedDriver, cancelled: () -> Boolean): FileCheck {
    val uri = entry.documentUri ?: return FileCheck.MISSING
    return try {
        val doc = DocumentFile.fromSingleUri(context, uri.toUri())
        when {
            doc == null || !doc.exists() -> FileCheck.MISSING
            !doc.isFile || !doc.canRead() -> FileCheck.UNREADABLE
            doc.length() != entry.asset.sizeBytes -> FileCheck.CHANGED
            entry.asset.sha256 == null -> FileCheck.NO_HASH
            DriverDownloader(context).verify(doc, entry.asset, cancelled) -> FileCheck.VERIFIED
            else -> FileCheck.CHANGED
        }
    } catch (_: Exception) {
        FileCheck.UNREADABLE
    }
}

fun validArchiveName(name:String, asset:DriverAsset):Boolean {
    val base=DriverCatalog.safeFileName(asset.name)
    if(name==base) return true
    if(!name.startsWith("${asset.id}-")) return false
    val tail=name.removePrefix("${asset.id}-")
    return tail==base || (tail.substringBefore('-').toIntOrNull()?.let { it>0 }==true && tail.substringAfter('-', "")==base)
}
