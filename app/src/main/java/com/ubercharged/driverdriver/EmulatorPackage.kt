package com.ubercharged.driverdriver

import android.content.Context
import android.os.Build
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject

private const val INVALID = "This file doesn’t look like a standalone Android emulator driver."
private const val UNREADABLE = "Can’t read the saved file. Check folder access or download another copy."

// Inspect only. No extraction, native loading or changes to the original archive.
internal fun emulatorPackageIssue(input: InputStream, sdk: Int, checkActive: () -> Unit = {}): String? {
    val seen = mutableSetOf<String>()
    val libraries = mutableSetOf<String>()
    var metadata: JSONObject? = null
    val buffer = ByteArray(32 * 1024)
    var remaining = 128 * 1024 * 1024
    try {
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                checkActive()
                val entry = zip.nextEntry ?: break
                val path = entry.name
                if (seen.size >= 128 || !seen.add(path) || path.startsWith('/') ||
                    '\\' in path || ".." in path.split('/')) return INVALID
                val manifest = if (path == "meta.json") ByteArrayOutputStream() else null
                var size = 0
                while (true) {
                    checkActive()
                    val n = zip.read(buffer)
                    if (n < 0) break
                    remaining -= n
                    size += n
                    if (remaining < 0 || manifest != null && size > 65536) return INVALID
                    manifest?.write(buffer, 0, n)
                }
                if (manifest != null) metadata = JSONObject(manifest.toString("UTF-8"))
                if (size > 0 && '/' !in path && path.endsWith(".so")) libraries += path
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) { return INVALID }
    val info = metadata ?: return INVALID
    if (info.optString("libraryName") !in libraries) return INVALID
    val minimum = info.optInt("minApi", -1)
    return when {
        minimum <= 0 -> INVALID
        minimum > sdk -> "This driver needs a newer version of Android. Keep using System or try another driver."
        else -> null
    }
}

internal data class InstallCheck(val file: String, val issue: String? = null)

internal suspend fun checkForImport(context: Context, entry: SavedDriver): InstallCheck {
    val uri = entry.documentUri?.toUri() ?: return InstallCheck(entry.asset.name, UNREADABLE)
    val job = currentCoroutineContext()
    return try {
        val file = DocumentFile.fromSingleUri(context, uri)?.name ?: entry.asset.name
        val health = checkArchive(context, entry) { job.ensureActive(); false }
        job.ensureActive()
        if (!health.verified()) return InstallCheck(file, when (health) {
            FileCheck.CHANGED -> "This copy has changed. Download a new copy before installing."
            FileCheck.NO_HASH -> "There’s no checksum to verify this file. Download a new copy."
            else -> UNREADABLE
        })
        val input = context.contentResolver.openInputStream(uri) ?: return InstallCheck(file, UNREADABLE)
        InstallCheck(file, emulatorPackageIssue(input, Build.VERSION.SDK_INT) { job.ensureActive() })
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) { InstallCheck(entry.asset.name, UNREADABLE) }
}
