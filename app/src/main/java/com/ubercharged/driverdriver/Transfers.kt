package com.ubercharged.driverdriver

import android.content.Context
import android.app.NotificationManager
import android.app.NotificationChannel
import android.app.Notification
import android.app.PendingIntent
import androidx.work.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class ArchiveWorker(context:Context, params:WorkerParameters):CoroutineWorker(context,params) {
    override suspend fun doWork():Result = withContext(Dispatchers.IO) {
        val prefs = AppPreferences(applicationContext)
        val destination = prefs.destinationUri
        try {
            check(destination!=null && destination.toString()==inputData.getString("folder")) { "Choose a download folder again" }
            val entry=DriverLibrary.decode(org.json.JSONObject(inputData.getString("entry")!!))
            val client=GitHubClient(GitHubAuthStore(applicationContext).token())
            val asset=if(entry.releaseUrl.isBlank()) client.resolve(entry.asset) else entry.asset
            val file=DriverDownloader(applicationContext,client).download(destination,entry.creator,asset,inputData.getBoolean("force",false),
                { isStopped || destination!=prefs.destinationUri }, { setProgressAsync(workDataOf("bytes" to it)) })
            try { DriverLibrary(applicationContext).save(entry.copy(asset=asset,documentUri=file.uri,savedAt=java.time.Instant.now().toString()),true) } catch(e:Exception) {
                error("File saved to ${file.path}, but the library could not be updated. Restore a backup in My drivers.")
            }
            prefs.markDownloaded(asset.downloadUrl,destination)
            Result.success(workDataOf("message" to "Saved ${file.path}"))
        } catch(e:Exception) {
            Result.failure(workDataOf("message" to (e.message?:"Download failed").take(240)))
        }
    }
}

fun notifyUpdate(context:Context,release:DriverRelease) {
    val manager=context.getSystemService(NotificationManager::class.java)
    if(!manager.areNotificationsEnabled()) return
    manager.createNotificationChannel(NotificationChannel("drivers","Driver releases",NotificationManager.IMPORTANCE_DEFAULT))
    val open=PendingIntent.getActivity(context,0,android.content.Intent(context,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
    manager.notify(release.sourceRepo.hashCode(),Notification.Builder(context,"drivers")
        .setSmallIcon(R.drawable.driver_mark).setContentTitle(release.sourceName+" update")
        .setContentText(release.title).setContentIntent(open).setAutoCancel(true).build())
}
