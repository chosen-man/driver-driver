package com.ubercharged.driverdriver

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

class DriverDownloader(private val context: Context, private val client: GitHubClient = GitHubClient()) {
    data class SavedFile(val path: String, val uri: String)
    fun download(destination: Uri, creator: String, asset: DriverAsset, cancelled: () -> Boolean = { false }, progress: (Long) -> Unit = {}): SavedFile = synchronized(lock) {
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
        var existing = directory.findFile(name)
        if (existing != null && existing.length() == asset.sizeBytes && asset.sizeBytes > 0) {
            return SavedFile("$creatorName/$name", existing.uri.toString())
        }

        // Preserve older files when creators reuse the same name for a different asset.
        if (existing != null) {
            name = "${asset.id}-$name"
            var suffix = 1
            while (directory.findFile(name) != null) { name = "${asset.id}-${suffix++}-${DriverCatalog.safeFileName(asset.name)}" }
        }

        val partialName = "$name.${java.util.UUID.randomUUID()}.download"
        val partial = directory.createFile("application/octet-stream", partialName)
            ?: error("Could not create the download file")

        try {
            val (connection, input) = client.openDownload(asset.downloadUrl)
            try {
                input.use { stream ->
                    context.contentResolver.openOutputStream(partial.uri, "w")?.use { output ->
                        DownloadTransfer.copy(
                            stream,
                            output,
                            asset.sizeBytes,
                            cancelled,
                            progress,
                            asset.sha256,
                        )
                    } ?: error("Could not open the selected folder")
                }
            } finally { connection.disconnect() }
            check(partial.renameTo(name)) { "Could not finalize $name" }
            val finalized = directory.findFile(name)
                ?: error("Could not locate the completed download")
            return SavedFile("$creatorName/$name", finalized.uri.toString())
        } catch (error: Exception) {
            partial.delete()
            throw error
        }
    }
    companion object { private val lock = Any() }
}
