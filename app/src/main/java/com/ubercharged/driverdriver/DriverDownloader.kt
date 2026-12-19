package com.ubercharged.driverdriver

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

class DriverDownloader(private val context: Context, private val client: GitHubClient = GitHubClient()) {
    fun verify(doc:DocumentFile,asset:DriverAsset,cancelled:()->Boolean={false}):Boolean {
        if (asset.sha256 == null || doc.length()!=asset.sizeBytes || !doc.isFile) return false
        val digest=java.security.MessageDigest.getInstance("SHA-256")
        context.contentResolver.openInputStream(doc.uri)?.use {
            val buf=ByteArray(65536)
            while(true) {
                if(cancelled()) throw java.io.InterruptedIOException("Download cancelled")
                val n=it.read(buf)
                if(n<0) break
                digest.update(buf,0,n)
            }
        } ?: return false
        return digest.digest().joinToString("") { "%02x".format(it) }.equals(asset.sha256,true)
    }
    data class SavedFile(val path: String, val uri: String, val sha256: String)
    fun download(destination: Uri, creator: String, asset: DriverAsset, force:Boolean = false, cancelled: () -> Boolean = { false }, progress: (Long) -> Unit = {}, previousChecksum: String? = null): SavedFile = synchronized(lock) {
        if (cancelled()) throw java.io.InterruptedIOException("Download cancelled")
        val rootDirectory = DocumentFile.fromTreeUri(context, destination)
            ?: error("The selected folder is no longer available")
        check(rootDirectory.canWrite()) { "The selected folder is read-only" }

        val creatorName = DriverCatalog.safeFileName(creator)
        val existingCreatorEntry = rootDirectory.findFile(creatorName)
        check(existingCreatorEntry == null || existingCreatorEntry.isDirectory) {
            "$creatorName already exists but is not a folder"
        }
        val directory = existingCreatorEntry ?: rootDirectory.createDirectory(creatorName)
            ?: error("Could not create the $creatorName folder")

        var name = DriverCatalog.safeFileName(asset.name)
        fun verified(doc:DocumentFile) = !force && verify(doc,asset,cancelled)
        val existing = directory.findFile(name)
        if (existing != null && verified(existing)) {
            return SavedFile("$creatorName/$name", existing.uri.toString(), requireNotNull(asset.sha256))
        }

        // Preserve older files when creators reuse the same name for a different asset.
        if (existing != null) {
            name = "${asset.id}-$name"
            var suffix = 1
            while (true) {
                val collision=directory.findFile(name) ?: break
                if(verified(collision)) return SavedFile("$creatorName/$name",collision.uri.toString(),requireNotNull(asset.sha256))
                name = "${asset.id}-${suffix++}-${DriverCatalog.safeFileName(asset.name)}" }
        }

        val partialName = "$name.${java.util.UUID.randomUUID()}.download"
        val partial = directory.createFile("application/octet-stream", partialName)
            ?: error("Could not create the download file")

        var renamed=false
        try {
            var checksum: String? = null
            val (connection, input) = client.openDownload(asset)
            try {
                input.use { stream ->
                    context.contentResolver.openOutputStream(partial.uri, "w")?.use { output ->
                        DownloadTransfer.copy(
                            stream,
                            output,
                            asset.sizeBytes,
                            cancelled,
                            progress,
                            asset.sha256 ?: previousChecksum,
                            onVerified = { checksum = it },
                        )
                    } ?: error("Could not open the selected folder")
                }
            } finally { connection.disconnect() }
            if(cancelled()) throw java.io.InterruptedIOException("Download cancelled")
            check(partial.renameTo(name)) { "Could not finalize $name" }
            renamed=true
            val finalized = partial.takeIf { it.isFile && it.name==name } ?: directory.findFile(name)
                ?: error("Could not locate the completed download")
            return SavedFile("$creatorName/$name", finalized.uri.toString(), requireNotNull(checksum))
        } catch (error: Exception) {
            if (!renamed) partial.delete()
            throw error
        }
    }
    companion object { private val lock = Any() }
}
