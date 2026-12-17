package com.ubercharged.driverdriver

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.time.Instant

data class WorkingSetup(val entry: SavedDriver, val result: GameResult)

fun workingSetups(entries: List<SavedDriver>, title: String, gpu: String): List<WorkingSetup> {
    if (title.isBlank()) return emptyList()
    // A later failed test supersedes success for that archive and emulator only.
    return entries.flatMap { entry ->
        entry.results.asReversed().filter {
            it.game.trim().equals(title.trim(), true) && it.gpu.equals(gpu, true) &&
                it.verdict != DriverVerdict.UNTESTED
        }.distinctBy { it.emulator.trim().lowercase() }
            .filter { it.verdict == DriverVerdict.WORKS }
            .map { WorkingSetup(entry, it) }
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
        val doc = DocumentFile.fromSingleUri(context, Uri.parse(uri))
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
