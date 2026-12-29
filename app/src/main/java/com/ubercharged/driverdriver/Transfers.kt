package com.ubercharged.driverdriver

import android.content.Context
import android.app.NotificationManager
import android.app.NotificationChannel
import android.app.Notification
import android.app.PendingIntent
import androidx.work.*
import androidx.core.net.toUri
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ArchiveWorker(context:Context, params:WorkerParameters):CoroutineWorker(context,params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        DriverDownloader.transferLock.withLock { transfer() }
    }

    private fun transfer(): Result {
        val prefs = AppPreferences(applicationContext)
        val destination = prefs.destinationUri
        val localized = applicationContext.forAppLanguage()
        return try {
            if (destination == null || destination.toString() != inputData.getString("folder"))
                fail(msg(R.string.choose_download_again))
            val entry=DriverLibrary.decode(org.json.JSONObject(inputData.getString("entry")!!))
            val client=GitHubClient(GitHubAuthStore(applicationContext).token(), applicationContext)
            val library = (applicationContext as DriverDriverApp).library
            val rows = library.all()
            if (library.error() != null) fail(msg(R.string.restore_before))
            val previous = rows.firstOrNull { it.asset.archiveKey == entry.asset.archiveKey }
            val explicit = inputData.getBoolean("force", false)
            if (!explicit && previous?.documentUri != null && !previous.relinked &&
                entry.asset.archiveKey in prefs.downloadMarkers &&
                checkArchive(applicationContext, previous) { isStopped }.verified()) {
                return Result.success(workDataOf("message" to localized.getString(R.string.already_downloaded, entry.asset.name)))
            }
            val force = explicit || previous?.documentUri != null ||
                requiresReview(entry.asset, rows, null)
            val asset = if (force || entry.releaseUrl.isBlank()) client.resolve(entry.asset) else entry.asset
            val file = DriverDownloader(applicationContext, client).download(
                destination, entry.creator, asset, force, { isStopped || destination != prefs.destinationUri },
                { setProgressAsync(workDataOf("bytes" to it)) }, previous?.checksum,
            )
            try {
                library.save(entry.copy(asset = asset, documentUri = file.uri, savedAt = java.time.Instant.now().toString(),
                    localSha256 = file.sha256.takeIf { asset.sha256 == null }), keepNotes = true)
            } catch(e:Exception) {
                fail(msg(R.string.file_saved_library_failed, file.path))
            }
            if (previous?.relinked == true) previous.documentUri?.let { link ->
                runCatching {
                    applicationContext.contentResolver.releasePersistableUriPermission(
                        link.toUri(), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
            prefs.markDownloaded(asset.archiveKey, destination)
            Result.success(workDataOf("message" to localized.getString(R.string.saved_path, file.path)))
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(workDataOf("message" to localized.render(downloadFailure(error).message)))
        }
    }
}

internal fun downloadFailure(error: Exception): Problem = when (error) {
    is AppFailure -> error.problem
    is java.net.SocketTimeoutException -> Problem(msg(R.string.transfer_timeout), retryable = true)
    is java.net.UnknownHostException, is java.net.ConnectException ->
        Problem(msg(R.string.github_connection), retryable = true)
    is SecurityException, is java.io.FileNotFoundException -> Problem(msg(R.string.cannot_open_download))
    is java.io.InterruptedIOException -> Problem(msg(R.string.download_stopped))
    is java.io.IOException -> if (error.message?.contains("ENOSPC") == true)
        Problem(msg(R.string.storage_full)) else Problem(msg(R.string.transfer_failed), retryable = true)
    is IllegalStateException -> Problem(msg(R.string.save_driver_failed))
    else -> Problem(msg(R.string.download_failed))
}

internal fun NotificationManager.channelEnabled(channel: String): Boolean =
    areNotificationsEnabled() && (getNotificationChannel(channel)?.importance ?: 0) > NotificationManager.IMPORTANCE_NONE

internal fun NotificationManager.postIfAllowed(channel: String, id: Int, alert: Notification): Boolean {
    if (!channelEnabled(channel)) return false
    return try {
        notify(channel, id, alert)
        true
    } catch (_: SecurityException) {
        // The user may revoke notification permission during a background check.
        false
    }
}

fun notifyUpdate(context: Context, release: DriverRelease): Boolean {
    val localized = context.forAppLanguage()
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel("drivers", localized.getString(R.string.driver_releases), NotificationManager.IMPORTANCE_DEFAULT))
    val open = PendingIntent.getActivity(context, 0, android.content.Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    val alert = Notification.Builder(context, "drivers")
        .setSmallIcon(R.drawable.driver_mark)
        .setContentTitle(localized.getString(R.string.creator_update, release.sourceName))
        .setContentText(release.title)
        .setContentIntent(open)
        .setAutoCancel(true)
        .build()
    return manager.postIfAllowed("drivers", release.sourceRepo.hashCode(), alert)
}
