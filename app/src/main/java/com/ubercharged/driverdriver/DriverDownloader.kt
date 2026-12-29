package com.ubercharged.driverdriver

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.documentfile.provider.DocumentFile
import java.io.InterruptedIOException
import java.security.MessageDigest
import java.util.UUID
import kotlinx.coroutines.sync.Mutex

class DriverDownloader internal constructor(
    private val context: Context,
    private val open: (DriverAsset) -> java.io.InputStream,
) {
    constructor(context: Context, client: GitHubClient = GitHubClient()) : this(context, client::openDownload)

    fun verify(uri: Uri, asset: DriverAsset, cancelled: () -> Boolean = { false }): Boolean {
        val expected = asset.sha256 ?: return false
        val digest = MessageDigest.getInstance("SHA-256")
        var total = 0L
        context.contentResolver.openInputStream(uri)?.use {
            val buf = ByteArray(64 * 1024)
            while (true) {
                if (cancelled()) throw InterruptedIOException("Download cancelled")
                val n = it.read(buf)
                if (n < 0) break
                total += n
                if (total > asset.sizeBytes) return false
                digest.update(buf, 0, n)
            }
        } ?: return false
        return total == asset.sizeBytes && digest.digest().joinToString("") { "%02x".format(it) }.equals(expected, true)
    }

    data class SavedFile(val path: String, val uri: String, val sha256: String)

    // Both workers hold transferLock until the saved URI and download marker are recorded.
    internal fun download(
        destination: Uri, creator: String, asset: DriverAsset, force: Boolean = false,
        cancelled: () -> Boolean = { false }, progress: (Long) -> Unit = {}, previousChecksum: String? = null,
    ): SavedFile {
        fun checkActive() {
            if (cancelled()) throw InterruptedIOException("Download cancelled")
        }
        checkActive()
        if (asset.sizeBytes <= 0) fail(msg(R.string.missing_size))
        val resolver = context.contentResolver
        val creatorName = DriverCatalog.safeFileName(creator)
        val expected = asset.sha256 ?: previousChecksum
        val downloads = if (Build.VERSION.SDK_INT >= 29 && destination.isDownloadsFolder())
            DownloadsDirectory(context, creatorName) else null
        val directory = if (downloads == null) creatorFolder(destination, creatorName) else null
        val existing = if (Build.VERSION.SDK_INT >= 29 && downloads != null) downloads.files()
            else context.documentsIn(requireNotNull(directory), ::checkActive)
        if (!force && expected != null) {
            for ((name, uri) in existing) {
                if (!validArchiveName(name, asset)) continue
                val info = context.fileInfo(uri) ?: continue
                if ((info.size == null || info.size == asset.sizeBytes) &&
                    verify(uri, asset.copy(sha256 = expected), cancelled)) {
                    checkActive()
                    return SavedFile("$creatorName/$name", uri.toString(), expected)
                }
            }
        }
        val name = availableArchiveName(asset, existing::containsKey)
        checkActive()
        val partial: DocumentFile?
        val uri: Uri
        if (Build.VERSION.SDK_INT >= 29 && downloads != null) {
            partial = null
            uri = downloads.create(name)
        } else {
            partial = requireNotNull(directory).createFile("application/octet-stream", "${UUID.randomUUID()}.download")
                ?: fail(msg(R.string.create_failed))
            uri = partial.uri
        }
        var published = false
        try {
            var checksum: String? = null
            open(asset).use { stream ->
                resolver.openOutputStream(uri, "w")?.use { output ->
                    DownloadTransfer.copy(stream, output, asset.sizeBytes, cancelled, progress, expected,
                        onVerified = { checksum = it })
                } ?: fail(msg(R.string.open_folder_failed))
            }
            checkActive()
            val hash = requireNotNull(checksum)
            // Verify what storage persisted, not just what arrived over the connection.
            if (!verify(uri, asset.copy(sha256 = hash), cancelled)) fail(msg(R.string.persisted_mismatch))
            checkActive()
            val finalUri = if (Build.VERSION.SDK_INT >= 29 && downloads != null) {
                downloads.publish(uri)
                uri
            } else {
                if (name in context.documentsIn(requireNotNull(directory), ::checkActive)) fail(msg(R.string.file_appeared))
                if (!requireNotNull(partial).renameTo(name)) fail(msg(R.string.finalize_failed, name))
                partial.uri
            }
            val actualName = context.fileInfo(finalUri)?.name?.ifBlank { null }
                ?: fail(msg(R.string.completed_missing))
            published = true
            return SavedFile("$creatorName/$actualName", finalUri.toString(), hash)
        } finally {
            if (!published) runCatching {
                if (partial != null) partial.delete() else resolver.delete(uri, null, null)
            }
        }
    }

    private fun creatorFolder(destination: Uri, creator: String): DocumentFile {
        val root = DocumentFile.fromTreeUri(context, destination)
        if (root == null || !root.isDirectory || !root.canRead() || !root.canWrite()) fail(msg(R.string.lost_folder))
        val previous = root.findFile(creator)
        if (previous != null && !previous.isDirectory) fail(msg(R.string.name_taken, creator))
        return previous ?: root.createDirectory(creator) ?: fail(msg(R.string.create_directory_failed, creator))
    }

    companion object {
        internal val transferLock = Mutex()
    }
}
