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
            val client = GitHubClient(GitHubAuthStore(applicationContext).token(),applicationContext).apply { allowStale=false }
            val sources = prefs.enabledRepos.filter { prefs.rule(it)!="Off" }.map { DriverSource(it, it.substringBefore('/'), "") }
            val snapshot = client.loadCatalog(sources)
            val profile = DeviceAdvisor.withOverride(DeviceAdvisor.detect(), prefs.gpuGenerationOverride)
            val failures = snapshot.failures.toMutableMap()
            DeviceAdvisor.eligible(snapshot.releases,profile,prefs.stableOnly,prefs.recommendedOnly,true).forEach { release ->
                val rule=prefs.rule(release.sourceRepo)
                if(rule=="Off" || release.sourceRepo !in prefs.enabledRepos) return@forEach
                val eligible=DeviceAdvisor.eligible(listOf(release),profile,prefs.stableOnly,true,true,unattended=true).flatMap { it.assets }.filter { asset ->
                    DriverCatalog.curated.any { it.repo==release.sourceRepo } ||
                        listOf("android","adrenotools").any { (asset.name+" "+release.title).contains(it,true) }
                }
                val files=when(rule) {
                    "Notify" -> emptyList()
                    "Balanced" -> eligible.filter { it.name.contains("-b_",true) }
                    "Performance" -> eligible.filter { it.name.contains("-p_",true) }
                    else -> eligible
                }
                val limit = prefs.limit(release.sourceRepo)
                if (prefs.unmetered(release.sourceRepo) && applicationContext.getSystemService(android.net.ConnectivityManager::class.java).isActiveNetworkMetered) return@forEach
                if(files.size!=1 || (limit>0 && files.single().sizeBytes>limit*1048576L)) {
                    if(applicationContext.getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled() && !prefs.notified(release.sourceRepo,release.tag)) notifyUpdate(applicationContext,release)
                    return@forEach
                }
                files.forEach { asset ->
                    if (asset.downloadUrl !in prefs.downloadedUrls && prefs.autoUpdate) try {
                        val saved = DriverDownloader(applicationContext, client)
                            .download(destination, release.sourceRepo.substringBefore('/'), asset, cancelled = { isStopped || prefs.rule(release.sourceRepo)!=rule || !prefs.autoUpdate || prefs.destinationUri!=destination || release.sourceRepo !in prefs.enabledRepos })
                        DriverLibrary(applicationContext).save(SavedDriver(asset, release.sourceRepo.substringBefore('/'), release.title,
                            release.htmlUrl, saved.uri, Instant.now().toString()), keepNotes = true)
                        prefs.markDownloaded(asset.downloadUrl,destination)
                        count++
                    } catch (error: Exception) {
                        failures[release.sourceRepo] = error.message ?: "Download failed"
                    }
                }
            }
            prefs.lastUpdateSummary = "Checked ${Instant.now()}; downloaded $count new files." +
                if (failures.isEmpty()) "" else " ${failures.size} sources need attention: ${failures.keys.joinToString()}."
            if (failures.isEmpty() || runAttemptCount >= 2 || failures.values.all { it.contains("not found") || it.contains("folder") || it.contains("limit") }) Result.success() else Result.retry()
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
