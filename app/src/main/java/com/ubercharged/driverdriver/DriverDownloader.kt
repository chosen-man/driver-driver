package com.ubercharged.driverdriver

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile

class DriverDownloader(private val context: Context, private val client: GitHubClient = GitHubClient()) {
    fun download(destination: Uri, creator: String, asset: DriverAsset): String {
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

        val name = DriverCatalog.safeFileName(asset.name)
        val existing = directory.findFile(name)
        if (existing != null && existing.length() == asset.sizeBytes && asset.sizeBytes > 0) {
            return "$creatorName/$name"
        }

        val partialName = "$name.download"
        directory.findFile(partialName)?.delete()
        val partial = directory.createFile("application/octet-stream", partialName)
            ?: error("Could not create the download file")

        val (connection, input) = client.openDownload(asset.downloadUrl)
        try {
            context.contentResolver.openOutputStream(partial.uri, "w")?.use { output ->
                input.use { it.copyTo(output, DEFAULT_BUFFER_SIZE) }
            } ?: error("Could not open the selected folder")
        } catch (error: Exception) {
            partial.delete()
            throw error
        } finally {
            connection.disconnect()
        }

        if (asset.sizeBytes > 0 && partial.length() != asset.sizeBytes) {
            val actual = partial.length()
            partial.delete()
            error("Incomplete download: expected ${asset.sizeBytes} bytes, received $actual")
        }

        existing?.delete()
        check(partial.renameTo(name)) { "Downloaded, but could not finalize $name" }
        return "$creatorName/$name"
    }
}
