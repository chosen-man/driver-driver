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
        if (!prefs.autoUpdate) return@withContext Result.success()
        val destination = prefs.destinationUri ?: return@withContext Result.failure()
        var count = 0

        try {
            val client = GitHubClient(GitHubAuthStore(applicationContext).token())
            val sources = prefs.enabledRepos.map { DriverSource(it, it.substringBefore('/'), "") }
            val snapshot = client.loadCatalog(sources)
            val profile = DeviceAdvisor.withOverride(DeviceAdvisor.detect(), prefs.gpuGenerationOverride)
            val failures = snapshot.failures.toMutableMap()
            snapshot.releases.filter { !prefs.stableOnly || !it.prerelease }.distinctBy { it.sourceRepo }.forEach { release ->
                release.assets.filter { !prefs.recommendedOnly || DeviceAdvisor.isAssetRecommended(release, it, profile) }.forEach { asset ->
                    if (asset.downloadUrl !in prefs.downloadedUrls && prefs.autoUpdate) try {
                        val saved = DriverDownloader(applicationContext, client)
                            .download(destination, release.sourceRepo.substringBefore('/'), asset, cancelled = { isStopped || !prefs.autoUpdate })
                        prefs.markDownloaded(asset.downloadUrl)
                        DriverLibrary(applicationContext).save(SavedDriver(asset, release.sourceRepo.substringBefore('/'), release.title,
                            release.htmlUrl, saved.uri, Instant.now().toString()), keepNotes = true)
                        count++
                    } catch (error: Exception) {
                        failures[release.sourceRepo] = error.message ?: "Download failed"
                    }
                }
            }
            prefs.lastUpdateSummary = "Checked ${Instant.now()}; downloaded $count new files." +
                if (failures.isEmpty()) "" else " ${failures.size} sources need attention: ${failures.keys.joinToString()}."
            if (failures.isEmpty()) Result.success() else Result.retry()
        } catch (error: Exception) {
            prefs.lastUpdateSummary = "Update could not finish: ${error.message ?: "Connection unavailable"}"
            Result.retry()
        }
    }
}

object UpdateScheduler {
    private const val WORK_NAME = "driver-driver-auto-update"

    fun schedule(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(if (AppPreferences(context).wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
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
