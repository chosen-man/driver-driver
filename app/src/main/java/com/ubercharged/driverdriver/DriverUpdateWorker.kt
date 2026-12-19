package com.ubercharged.driverdriver

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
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
            val client = GitHubClient(GitHubAuthStore(applicationContext).token(),applicationContext).apply {
                allowStale = false
                loadMetadata = false
            }
            val network = applicationContext.getSystemService(android.net.ConnectivityManager::class.java)
            val sources = prefs.enabledRepos.filter {
                prefs.rule(it) != "Off" && (!prefs.unmetered(it) || !network.isActiveNetworkMetered)
            }.map { repo ->
                DriverCatalog.curated.find { it.repo == repo } ?: DriverSource(repo, repo.substringBefore('/'), "")
            }
            val snapshot = client.loadCatalog(sources)
            val profile = DeviceAdvisor.withOverride(DeviceAdvisor.detect(), prefs.gpuGenerationOverride)
            val failures = snapshot.failures.toMutableMap()
            DeviceAdvisor.eligible(snapshot.releases,profile,prefs.stableOnly,prefs.recommendedOnly,true).forEach { release ->
                val rule=prefs.rule(release.sourceRepo)
                if (isStopped || !prefs.autoUpdate || prefs.destinationUri != destination) return@withContext Result.success()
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
                    if (!prefs.notified(release.sourceRepo, release.tag) && notifyUpdate(applicationContext, release)) {
                        prefs.markNotified(release.sourceRepo, release.tag)
                    }
                    return@forEach
                }
                files.forEach { asset ->
                    if (asset.downloadUrl !in prefs.downloadedUrls && prefs.autoUpdate) try {
                        val saved = DriverDownloader(applicationContext, client)
                            .download(destination, release.sourceRepo.substringBefore('/'), asset, cancelled = { isStopped || prefs.rule(release.sourceRepo)!=rule || !prefs.autoUpdate || prefs.destinationUri!=destination || release.sourceRepo !in prefs.enabledRepos })
                        (applicationContext as DriverDriverApp).library.save(SavedDriver(asset, release.sourceRepo.substringBefore('/'), release.title,
                            release.htmlUrl, saved.uri, Instant.now().toString()), keepNotes = true)
                        prefs.markDownloaded(asset.downloadUrl,destination)
                        count++
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        failures[release.sourceRepo] = error.message ?: "Download failed"
                    }
                }
            }
            val time = java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
                .format(java.util.Date())
            prefs.lastUpdateSummary = "Checked $time • $count new downloads." +
                if (failures.isEmpty()) "" else " ${failures.size} sources need attention: ${failures.keys.joinToString()}."
            if (failures.isEmpty() || runAttemptCount >= 2 || failures.values.all { it.contains("not found") || it.contains("folder") || it.contains("limit") }) Result.success() else Result.retry()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            prefs.lastUpdateSummary = "Update could not finish: ${error.message ?: "Connection unavailable"}"
            if (runAttemptCount >= 2) Result.success() else Result.retry()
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
