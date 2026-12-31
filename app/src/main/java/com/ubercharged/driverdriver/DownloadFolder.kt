package com.ubercharged.driverdriver

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import androidx.annotation.RequiresApi
import androidx.core.net.toUri

internal val downloadsDirectory = if (BuildConfig.IS_PREVIEW_BUILD) "Driver Driver Preview" else "Driver Driver"
internal const val DOWNLOADS_LABEL = "Downloads → Driver Driver"

@RequiresApi(29)
internal fun downloadsFolder(): Uri = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

internal fun Uri.isDownloadsFolder(): Boolean =
    Build.VERSION.SDK_INT >= 29 && this == downloadsFolder()

internal fun Uri.isDownloadItem(): Boolean =
    Build.VERSION.SDK_INT >= 29 && lastPathSegment?.toLongOrNull()?.let { id ->
        id > 0 && this == ContentUris.withAppendedId(downloadsFolder(), id)
    } == true

internal fun downloadsPath(creator: String, directory: String = downloadsDirectory) =
    "${Environment.DIRECTORY_DOWNLOADS}/$directory/${DriverCatalog.safeFileName(creator)}/"

internal data class FileInfo(val name: String, val size: Long?)

// OpenableColumns works for both DocumentsProvider and MediaStore. Some cloud
// providers don't return a size, in which case verify the bytes while reading.
internal fun Context.fileInfo(uri: Uri): FileInfo? {
    val cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
        ?: fail(msg(R.string.unreadable_file))
    return cursor.use {
        // An empty result means missing. A null cursor means the provider could not answer.
        if (!it.moveToFirst()) return null
        val name = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        val size = it.getColumnIndex(OpenableColumns.SIZE)
        FileInfo(if (name < 0) "" else it.getString(name).orEmpty(),
            if (size < 0 || it.isNull(size)) null else it.getLong(size).takeIf { length -> length >= 0 })
    }
}

/** Only files owned by this installation under the selected creator directory. */
@RequiresApi(29)
internal class DownloadsDirectory(private val context: Context, private val creator: String) {
    private val resolver = context.contentResolver
    private val path = downloadsPath(creator)
    private val root = downloadsFolder()
    private val columns = arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME,
        MediaStore.MediaColumns.RELATIVE_PATH, MediaStore.MediaColumns.OWNER_PACKAGE_NAME, MediaStore.MediaColumns.IS_PENDING)

    fun files(): Map<String, Uri> = buildMap {
        resolver.query(root, columns, "${MediaStore.MediaColumns.RELATIVE_PATH} = ?", arrayOf(path), null)?.use {
            while (it.moveToNext()) {
                if (it.getString(2) == path && it.getString(3) == context.packageName && it.getInt(4) == 0) {
                    put(it.getString(1), ContentUris.withAppendedId(root, it.getLong(0)))
                }
            }
        } ?: fail(msg(R.string.downloads_unreadable))
    }

    fun create(name: String): Uri = resolver.insert(root, ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, name)
        put(MediaStore.MediaColumns.RELATIVE_PATH, path)
        put(MediaStore.MediaColumns.MIME_TYPE, if (name.endsWith(".zip", true)) "application/zip" else "application/octet-stream")
        put(MediaStore.MediaColumns.IS_PENDING, 1)
    }) ?: fail(msg(R.string.downloads_create_failed))

    fun publish(uri: Uri) {
        if (resolver.update(uri, ContentValues().apply {
            put(MediaStore.MediaColumns.IS_PENDING, 0)
        }, null, null) != 1) fail(msg(R.string.downloads_publish_failed))
    }

    // A 0.9.4 preview may own files in the regular directory. Check that individual ID only.
    // Never enumerate or reuse the old directory for new downloads.
    fun directoryFor(uri: Uri): String? {
        if (!uri.isDownloadItem()) return null
        return resolver.query(uri, columns, null, null, null)?.use {
            if (!it.moveToFirst() || it.getString(3) != context.packageName || it.getInt(4) != 0) return@use null
            when (it.getString(2)) {
                path -> downloadsDirectory
                downloadsPath(creator, "Driver Driver") -> if (BuildConfig.IS_PREVIEW_BUILD) "Driver Driver" else null
                else -> null
            }
        }
    }

    fun delete(entry: SavedDriver): Boolean {
        val uri = requireNotNull(entry.documentUri).toUri()
        check(uri.isDownloadItem() && !entry.relinked && !entry.pinned && entry.checksum != null)
        val info = context.fileInfo(uri) ?: fail(msg(R.string.downloads_missing))
        val directory = directoryFor(uri) ?: fail(msg(R.string.file_protected))
        if (entry.creator != creator || !validArchiveName(info.name, entry.asset) ||
            !checkArchive(context, entry).verified()) fail(msg(R.string.file_protected))
        return resolver.delete(uri, "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
            arrayOf(downloadsPath(creator, directory), info.name)) == 1
    }
}

/** Fetch names and IDs in one provider query instead of a separate IPC for each file. */
internal fun Context.documentsIn(
    folder: DocumentFile, checkActive: () -> Unit = {},
): Map<String, Uri> = buildMap {
    val parent = folder.uri
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(parent, DocumentsContract.getDocumentId(parent))
    val projection = arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_DOCUMENT_ID)
    contentResolver.query(children, projection, null, null, null)?.use { rows ->
        while (rows.moveToNext()) {
            checkActive()
            val name = rows.getString(0) ?: continue
            val id = rows.getString(1) ?: continue
            put(name, DocumentsContract.buildDocumentUriUsingTree(parent, id))
        }
    } ?: fail(msg(R.string.open_folder_failed))
}

// Reserve room for a numeric GitHub ID and collision suffix, measured in bytes, not UTF-16 units.
internal fun archiveBaseName(name: String): String {
    val safe = DriverCatalog.safeFileName(name)
    val budget = 222
    if (safe.toByteArray().size <= budget) return safe
    val suffix = listOf(".adpkg.zip", ".adpkg", ".zip").firstOrNull { safe.endsWith(it, true) }
        ?.let { safe.takeLast(it.length) }.orEmpty()
    val bytes = safe.toByteArray()
    var cut = budget - suffix.length
    while (cut > 0 && (bytes[cut].toInt() and 0xc0) == 0x80) cut--
    return String(bytes, 0, cut, Charsets.UTF_8) + suffix
}

internal fun availableArchiveName(asset: DriverAsset, exists: (String) -> Boolean): String {
    val base = archiveBaseName(asset.name)
    if (!exists(base)) return base
    val first = "${asset.id}-$base"
    if (!exists(first)) return first
    var suffix = 1
    while (true) {
        val name = "${asset.id}-${suffix++}-$base"
        if (!exists(name)) return name
    }
}
