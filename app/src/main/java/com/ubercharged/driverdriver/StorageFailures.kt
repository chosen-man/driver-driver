package com.ubercharged.driverdriver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Environment
import android.os.storage.StorageManager
import android.os.storage.StorageVolume
import androidx.core.content.IntentCompat
import android.system.ErrnoException
import android.system.OsConstants
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InterruptedIOException
import java.net.SocketException
import java.net.UnknownHostException
import java.util.concurrent.CancellationException

// A few document providers flatten ErrnoException into an IOException across Binder.
// Only trust a standalone errno or the syscall format. A filename can contain "EIO".
private val storageCode = Regex(
    """(?:^|(?:^|[\s:])(?:open(?:at)?|read|write|close|fsync|fdatasync|mkdir|rename|ftruncate|stat|lseek|pread|pwrite) failed:\s+)(ENOSPC|EDQUOT|EROFS|EIO|ENODEV|ENXIO|ESTALE|ENOMEDIUM)(?=$|[\s(,:])"""
)

internal fun Exception.storageIssue(): BackgroundIssue? {
    var cause: Throwable? = this
    // Never surface provider text or loop on a malformed exception chain.
    repeat(8) {
        val error = cause ?: return null
        when (error) {
            is AppFailure -> return when (error.problem.message.id) {
                R.string.storage_full -> BackgroundIssue.FULL
                R.string.storage_read_only -> BackgroundIssue.READ_ONLY
                R.string.storage_unavailable, R.string.downloads_locked -> BackgroundIssue.UNAVAILABLE
                else -> null
            }
            is CancellationException, is UnknownHostException, is SocketException, is InterruptedIOException -> return null
            is ErrnoException -> return when (error.errno) {
                OsConstants.ENOSPC, OsConstants.EDQUOT -> BackgroundIssue.FULL
                OsConstants.EROFS -> BackgroundIssue.READ_ONLY
                OsConstants.EIO, OsConstants.ENODEV, OsConstants.ENXIO, OsConstants.ESTALE -> BackgroundIssue.UNAVAILABLE
                else -> null
            }
            is IOException -> when (storageCode.find(error.message.orEmpty())?.groupValues?.get(1)) {
                "ENOSPC", "EDQUOT" -> return BackgroundIssue.FULL
                "EROFS" -> return BackgroundIssue.READ_ONLY
                "EIO", "ENODEV", "ENXIO", "ESTALE", "ENOMEDIUM" -> return BackgroundIssue.UNAVAILABLE
            }
        }
        cause = error.cause
    }
    return null
}

/** Only called in the file transfer stage. A missing GitHub release has its own AppFailure. */
internal fun Exception.destinationIssue(): BackgroundIssue? = storageIssue() ?: when (this) {
    is SecurityException, is FileNotFoundException -> BackgroundIssue.FOLDER
    is AppFailure -> when (problem.message.id) {
        R.string.lost_folder, R.string.open_folder_failed, R.string.downloads_unreadable,
        R.string.cannot_open_download, R.string.choose_writable, R.string.create_directory_failed,
        R.string.create_failed, R.string.downloads_create_failed, R.string.downloads_publish_failed,
        R.string.finalize_failed -> BackgroundIssue.FOLDER
        R.string.persisted_mismatch, R.string.completed_missing, R.string.unreadable_file -> BackgroundIssue.UNAVAILABLE
        else -> null
    }
    else -> null
}

internal fun mountedStorageIssue(state: String): BackgroundIssue? = when (state) {
    Environment.MEDIA_MOUNTED -> null
    Environment.MEDIA_MOUNTED_READ_ONLY -> BackgroundIssue.READ_ONLY
    else -> BackgroundIssue.UNAVAILABLE
}

private const val STORAGE_PROVIDER = "com.android.externalstorage.documents"

private fun Uri.volumeId(): String? {
    if (isDownloadsFolder() || isDownloadItem()) return "primary"
    if (scheme != "content" || authority != STORAGE_PROVIDER) return null
    val parts = pathSegments
    if (parts.size < 2 || (parts[0] != "tree" && parts[0] != "document")) return null
    val id = parts[1].substringBefore(':', "").takeIf { it.isNotBlank() } ?: return null
    return if (id == "home") "primary" else id
}

internal fun Uri.affectedByStorageChange(id: String?): Boolean {
    val local = volumeId() ?: return false
    return id == null || id.equals(local, ignoreCase = true)
}

// Drop only a banner describing the old state. Leave unrelated errors and Undo intact.
internal fun Context.withFolderStatus(state: DriverUiState, ready: Boolean, issue: UiMessage?): DriverUiState {
    val old = state.destinationProblem?.let(::render)
    val saved = state.destinationName?.let { getString(R.string.save_destination, it) }
    return state.copy(destinationProblem = issue, message = state.message?.takeUnless {
        (!ready && it == saved) || (it == old && state.destinationProblem != issue)
    })
}

/** Only a hint to re-check access. Never trust or open a path supplied by a broadcast. */
internal class MediaChangeReceiver(private val changed: (String?, Boolean) -> Unit) : BroadcastReceiver() {
    val filter = IntentFilter().apply {
        addDataScheme("file")
        addAction(Intent.ACTION_MEDIA_MOUNTED)
        addAction(Intent.ACTION_MEDIA_UNMOUNTED)
        addAction(Intent.ACTION_MEDIA_REMOVED)
        addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
        addAction(Intent.ACTION_MEDIA_UNMOUNTABLE)
        addAction(Intent.ACTION_MEDIA_EJECT)
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (!filter.hasAction(intent.action) || intent.scheme != "file") return
        val volume = IntentCompat.getParcelableExtra(intent, StorageVolume.EXTRA_STORAGE_VOLUME, StorageVolume::class.java)
        val id = if (volume?.isPrimary == true) "primary" else volume?.uuid
        changed(id, intent.action == Intent.ACTION_MEDIA_MOUNTED)
    }
}

/** Only query the system on the I/O thread. Unknown volume IDs and third-party
 * providers keep their own access rules. A read-only card can still be read. */
private fun Context.volumeIssue(uri: Uri): BackgroundIssue? {
    val id = uri.volumeId() ?: return null
    val state = if (id.equals("primary", true)) Environment.getExternalStorageState()
    else try {
        getSystemService(StorageManager::class.java).storageVolumes
            .firstOrNull { it.uuid?.equals(id, true) == true }?.state ?: return null
    } catch (_: SecurityException) {
        return null
    }
    return mountedStorageIssue(state)
}

internal fun Context.disconnected(uri: Uri): Boolean = volumeIssue(uri) == BackgroundIssue.UNAVAILABLE

/** Android can still expose a writable-looking document tree after a card goes read-only. */
internal fun Context.checkDestinationVolume(destination: Uri) {
    volumeIssue(destination)?.let { issue ->
        if (issue == BackgroundIssue.UNAVAILABLE && destination.isDownloadsFolder()) fail(msg(R.string.downloads_locked))
        fail(msg(issue.label))
    }
}
