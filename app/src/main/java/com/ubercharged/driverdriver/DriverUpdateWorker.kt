package com.ubercharged.driverdriver

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Instant
import java.util.concurrent.TimeUnit

class DriverUpdateWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = AppPreferences(applicationContext)
        val destination = prefs.destinationUri ?: return@withContext Result.failure()
        val downloaded = prefs.downloadedUrls.toMutableSet()
        var count = 0

        try {
            prefs.enabledRepos.forEach { repo ->
                GitHubClient(GitHubAuthStore(applicationContext).token()).loadLatestAssets(repo).forEach { asset ->
                    if (asset.downloadUrl !in downloaded) {
                        DriverDownloader(applicationContext, GitHubClient(GitHubAuthStore(applicationContext).token()))
                            .download(destination, repo.substringBefore('/'), asset)
                        downloaded += asset.downloadUrl
                        prefs.downloadedUrls = downloaded
                        count++
                    }
                }
            }
            prefs.lastUpdateSummary = "Checked ${Instant.now()}; downloaded $count new file${if (count == 1) "" else "s"}."
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }
}

object UpdateScheduler {
    private const val WORK_NAME = "driver-driver-auto-update"

    fun schedule(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<DriverUpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
    }
}
