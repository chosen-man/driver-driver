package com.ubercharged.driverdriver

import android.content.Context
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.net.toUri
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject

// Inspect only. No extraction, native loading or changes to the original archive.
@StringRes
internal fun emulatorPackageIssue(input: InputStream, sdk: Int, page: Int = 0, checkActive: () -> Unit = {}): Int? {
    val seen = mutableSetOf<String>()
    val libraries = mutableSetOf<String>()
    val wrongPage = mutableSetOf<String>()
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
                    '\\' in path || ".." in path.split('/')) return R.string.invalid_package
                val manifest = if (path == "meta.json") ByteArrayOutputStream() else null
                val inspect = page == 16384 && path.endsWith(".so") && '/' !in path
                val header = if (inspect) ByteArrayOutputStream(DriverElf.PREFIX) else null
                var size = 0
                while (true) {
                    checkActive()
                    val n = zip.read(buffer)
                    if (n < 0) break
                    remaining -= n
                    size += n
                    if (remaining < 0 || manifest != null && size > 65536) return R.string.invalid_package
                    manifest?.write(buffer, 0, n)
                    if (header != null && header.size() < DriverElf.PREFIX)
                        header.write(buffer, 0, minOf(n, DriverElf.PREFIX - header.size()))
                }
                if (header != null && DriverElf.needsLargerPages(header.toByteArray(), size.toLong()))
                    wrongPage += path
                if (manifest != null) metadata = JSONObject(manifest.toString("UTF-8"))
                if (size > 0 && '/' !in path && path.endsWith(".so")) libraries += path
            }
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) { return R.string.invalid_package }
    val info = metadata ?: return if (libraries.isNotEmpty() && libraries == seen) R.string.raw_import else R.string.invalid_package
    if (info.optString("libraryName") !in libraries) return R.string.invalid_package
    val minimum = info.optInt("minApi", -1)
    return when {
        minimum <= 0 -> R.string.invalid_package
        minimum > sdk -> R.string.newer_android
        info.optString("libraryName") in wrongPage -> R.string.eden_page_size
        else -> null
    }
}

@get:StringRes
internal val DriverAsset.importAction: Int
    get() = if (repository().equals(DriverCatalog.MESA_LIBRARY, true)) R.string.package_details else R.string.install_guide

internal data class InstallCheck(val file: String, @StringRes val issue: Int? = null, val directory: String? = null)

@get:StringRes
internal val FileCheck.importMessage: Int
    get() = when (this) {
        FileCheck.CHANGED -> R.string.copy_changed
        FileCheck.DISCONNECTED -> R.string.storage_disconnected
        FileCheck.NO_HASH -> R.string.no_checksum_copy
        else -> R.string.unreadable_file
    }

internal suspend fun checkForImport(context: Context, entry: SavedDriver): InstallCheck {
    val uri = entry.documentUri?.toUri() ?: return InstallCheck(entry.asset.name, R.string.unreadable_file)
    val job = currentCoroutineContext()
    return try {
        val file = context.fileInfo(uri)?.name ?: entry.asset.name
        val health = checkArchive(context, entry) { job.ensureActive(); false }
        job.ensureActive()
        if (!health.verified()) return InstallCheck(file, health.importMessage)
        val directory = if (Build.VERSION.SDK_INT >= 29 && uri.isDownloadItem() && !entry.relinked)
            DownloadsDirectory(context, entry.creator).directoryFor(uri) else null
        val input = context.contentResolver.openInputStream(uri) ?: return InstallCheck(file, R.string.unreadable_file)
        InstallCheck(file, emulatorPackageIssue(input, Build.VERSION.SDK_INT, DriverElf.pageSize()) { job.ensureActive() }, directory)
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: Exception) { InstallCheck(entry.asset.name, R.string.unreadable_file) }
}
