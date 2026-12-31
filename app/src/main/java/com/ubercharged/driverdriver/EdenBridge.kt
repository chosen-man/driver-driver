package com.ubercharged.driverdriver

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract as Documents
import android.provider.DocumentsContract.Document as Document
import androidx.core.net.toUri
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal val edenProfilesAvailable: Boolean
    get() = Build.VERSION.SDK_INT >= 30

/** A narrowly scoped, user-directed handoff to the standard Eden 0.2.1 Android build. */
internal object EdenBridge {
    const val PACKAGE = "dev.eden.eden_emulator"
    private const val AUTHORITY = "$PACKAGE.user"
    private const val FOLDER = "root/gpu_drivers"
    private const val CUSTOM = "root/config/custom"
    private const val SIGNER = "7fca26483b2d1b3dc3e6d9bb836e2fee18f09dc644353befd2fce8606bd2a40a"
    private val copying = Mutex()

    @Suppress("DEPRECATION")
    fun identity(context: Context): String? {
        if (Build.VERSION.SDK_INT < 30) return null
        return try {
            val pm = context.packageManager
            val info = pm.getPackageInfo(PACKAGE, PackageManager.GET_SIGNING_CERTIFICATES)
            val signer = info.signingInfo?.apkContentsSigners?.singleOrNull() ?: return null
            val hash = MessageDigest.getInstance("SHA-256").digest(signer.toByteArray()).joinToString("") { "%02x".format(it) }
            val provider = pm.resolveContentProvider(AUTHORITY, 0)
            if (info.longVersionCode != 32873047L || info.versionName != "1f6734c" || hash != SIGNER ||
                provider?.packageName != PACKAGE || !provider.exported || !provider.grantUriPermissions ||
                pm.getLaunchIntentForPackage(PACKAGE) == null) return null
            "$PACKAGE/$hash/" + info.longVersionCode + "/" + info.lastUpdateTime
        } catch (_: PackageManager.NameNotFoundException) { null }
        catch (_: RuntimeException) { null }
    }

    fun detect(context: Context): EdenDevice {
        val api = Build.VERSION.SDK_INT
        // Never trust a user-selected family or a board-name fallback as an exact GPU.
        val gpu = Hardware.identify(runCatching { Hardware.renderer() }.getOrNull(), null, null)
        val chip = if (Build.VERSION.SDK_INT >= 31) Build.SOC_MODEL else ""
        return EdenDevice(chip.trim(), gpu.label, Build.FINGERPRINT, identity(context).orEmpty(), api,
            DriverElf.pageSize(),
            "arm64-v8a" in Build.SUPPORTED_64_BIT_ABIS)
    }

    fun launch(context: Context, device: EdenDevice) {
        if (identity(context) != device.eden) fail(msg(R.string.eden_unsupported))
        val intent = context.packageManager.getLaunchIntentForPackage(PACKAGE) ?: fail(msg(R.string.eden_unsupported))
        context.startActivity(intent) // Normal launcher only. No title launch, settings or file arguments.
    }

    // Transient grants only. No broad file access and no URI stored in history or backups.
    fun chooseFolder() = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        .putExtra(Documents.EXTRA_INITIAL_URI, Documents.buildDocumentUri(AUTHORITY, FOLDER))

    fun chooseSettings() = Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*")
        .addCategory(Intent.CATEGORY_OPENABLE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        .putExtra(Documents.EXTRA_INITIAL_URI, Documents.buildDocumentUri(AUTHORITY, CUSTOM))

    fun isFolder(uri: Uri) = uri == Documents.buildTreeDocumentUri(AUTHORITY, FOLDER)
    fun isSettings(uri: Uri, title: EdenTitle) = uri == Documents.buildDocumentUri(AUTHORITY, "$CUSTOM/" + title.id + ".ini")

    fun readSelection(context: Context, device: EdenDevice, title: EdenTitle, uri: Uri): EdenSelection {
        if (!isSettings(uri, title)) fail(msg(R.string.eden_wrong_ini, title.id))
        if (identity(context) != device.eden) fail(msg(R.string.eden_unsupported))
        val data = context.contentResolver.openInputStream(uri)?.readApiText(256 * 1024)
            ?: fail(msg(R.string.unreadable_file))
        // Only compare the profile's path. Access still goes through Eden's scoped provider.
        @Suppress("DEPRECATION")
        val storage = Environment.getExternalStorageDirectory().absolutePath
        return EdenSelection.parse(data, storage)
    }

    // Only bytes that matched the published digest are inspected or exposed to Eden.
    private suspend fun <T> withVerifiedZip(
        context: Context, entry: SavedDriver, device: EdenDevice, block: (File, String, () -> Boolean) -> T,
    ): T {
        if (!edenCanReview(entry, device)) fail(msg(R.string.different_gpu_warning))
        if (device.eden.isBlank() || identity(context) != device.eden)
            fail(msg(R.string.eden_unsupported))
        val current = (context.applicationContext as DriverDriverApp).library.all()
        if (current.singleOrNull { it.asset.archiveKey == entry.asset.archiveKey } != entry)
            fail(msg(R.string.stale_entry))
        val job = currentCoroutineContext()
        val cancelled = { job.ensureActive(); false }
        val asset = entry.asset
        val tmp = File.createTempFile("eden-", ".tmp", context.cacheDir)
        try {
            val input = context.contentResolver.openInputStream(requireNotNull(entry.documentUri).toUri())
                ?: fail(msg(R.string.unreadable_file))
            input.use { data -> tmp.outputStream().use { out ->
                DownloadTransfer.copy(data, out, asset.sizeBytes, cancelled, {}, requireNotNull(asset.sha256))
            } }
            val label = EdenArchive.inspect(tmp, device.sdk, device.page) { job.ensureActive() }
            job.ensureActive()
            return block(tmp, label, cancelled)
        } finally {
            tmp.delete()
        }
    }

    suspend fun inspect(context: Context, entry: SavedDriver, device: EdenDevice): String =
        withVerifiedZip(context, entry, device) { _, label, _ -> label }

    // The picker grant can expire, or a different ZIP can be put under the
    // same name after the handoff. Saving a result must never create or repair a file.
    suspend fun checkCopy(context: Context, entry: SavedDriver, device: EdenDevice) = copying.withLock {
        if (!edenCanReview(entry, device)) fail(msg(R.string.stale_entry))
        if (identity(context) != device.eden) fail(msg(R.string.eden_unsupported))
        val tree = Documents.buildTreeDocumentUri(AUTHORITY, FOLDER)
        val destination = Documents.buildDocumentUriUsingTree(tree, "$FOLDER/${entry.asset.name}")
        val job = currentCoroutineContext()
        try {
            if (!DriverDownloader(context).verify(destination, entry.asset, { job.ensureActive(); false }))
                fail(msg(R.string.eden_conflict))
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (issue: AppFailure) {
            throw issue
        } catch (error: Exception) {
            fail(msg(error.storageIssue()?.label ?: R.string.eden_recheck_copy))
        }
    }

    data class Copy(val label: String, val alreadyPresent: Boolean)

    suspend fun prepare(context: Context, entry: SavedDriver, device: EdenDevice, tree: Uri): Copy =
        copying.withLock {
            if (!isFolder(tree)) fail(msg(R.string.eden_wrong_folder))
            withVerifiedZip(context, entry, device) { temp, label, cancelled ->
                val resolver = context.contentResolver
                val filename = entry.asset.name
                val parent = Documents.buildDocumentUriUsingTree(tree, FOLDER)
                val destination = Documents.buildDocumentUriUsingTree(tree, "$FOLDER/$filename")
                val children = Documents.buildChildDocumentsUriUsingTree(tree, FOLDER)
                val downloader = DriverDownloader(context)
                val columns = arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_DOCUMENT_ID)
                val exists = resolver.query(children, columns, null, null, null)?.use { cursor ->
                    var found = false
                    while (cursor.moveToNext()) {
                        cancelled()
                        val name = cursor.getString(0)
                        if (!filename.equals(name, true)) continue
                        if (found || filename != name || cursor.getString(1) != "$FOLDER/$filename")
                            fail(msg(R.string.eden_conflict))
                        found = true
                    }
                    found
                } ?: fail(msg(R.string.open_folder_failed))
                if (exists) {
                    if (!downloader.verify(destination, entry.asset, cancelled)) fail(msg(R.string.eden_conflict))
                    return@withVerifiedZip Copy(label, true)
                }
                cancelled()
                // This provider creates a fresh file on collision. Never rename over another ZIP.
                val created = Documents.createDocument(resolver, parent, "application/zip", filename)
                    ?: fail(msg(R.string.create_failed))
                var verified = false
                try {
                    if (created != destination) fail(msg(R.string.eden_conflict))
                    val output = resolver.openOutputStream(created, "w") ?: fail(msg(R.string.create_failed))
                    output.use { out -> temp.inputStream().use { input ->
                        DownloadTransfer.copy(input, out, entry.asset.sizeBytes, cancelled, {}, entry.asset.sha256)
                    } }
                    verified = downloader.verify(created, entry.asset, cancelled)
                    if (!verified) fail(msg(R.string.checksum_changed))
                    Copy(label, false)
                } finally {
                    // Clean up only the document just created through this grant.
                    if (!verified) runCatching { Documents.deleteDocument(resolver, created) }
                }
            }
        }
}

/** Read only the scoped driver section. Never treat an inherited setting as "System". */
internal data class EdenSelection(val kind: Kind, val filename: String? = null) {
    enum class Kind { INHERITED, SYSTEM, FILE, UNKNOWN }
    fun confirms(file: String?): Boolean = when (kind) {
        Kind.SYSTEM -> file == null
        Kind.FILE -> file != null && file == filename
        else -> false
    }
    companion object {
        fun parse(raw: String, storage: String): EdenSelection {
            val unknown = EdenSelection(Kind.UNKNOWN)
            val lines = raw.lines().map(String::trim)
            if (lines.count { it.equals("[GpuDriver]", true) } != 1) return unknown
            val start = lines.indexOf("[GpuDriver]")
            if (start == -1) return unknown
            val section = lines.drop(start + 1).takeWhile { !it.startsWith('[') }
                .filter { it.isNotBlank() && !it.startsWith(';') && !it.startsWith('#') }
            val fields = section.associate { it.substringBefore('=') to it.substringAfter('=', "") }
            if (fields.size != section.size || section.any { '=' !in it }) return unknown
            if (fields == mapOf("driver_path\\use_global" to "true")) return EdenSelection(Kind.INHERITED)
            if (fields.keys != setOf("driver_path\\use_global", "driver_path\\default", "driver_path") ||
                fields["driver_path\\use_global"] != "false") return unknown
            val path = fields.getValue("driver_path")
            if (path.isEmpty() && fields["driver_path\\default"] in setOf("true","false"))
                return EdenSelection(Kind.SYSTEM)
            if (fields["driver_path\\default"] != "false") return unknown
            if (!Regex("""/storage/emulated/(0|[1-9][0-9]*)""").matches(storage)) return unknown
            val prefix = "$storage/Android/data/${EdenBridge.PACKAGE}/files/gpu_drivers/"
            if (!path.startsWith(prefix)) return unknown
            val name = path.removePrefix(prefix).takeIf(::validEdenArchiveName) ?: return unknown
            return EdenSelection(Kind.FILE, name)
        }
    }
}
