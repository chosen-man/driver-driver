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
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.util.concurrent.TimeUnit

class DriverUpdateWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val prefs = AppPreferences(applicationContext)
        if (!prefs.autoUpdate) return@withContext Result.success()
        val destination = prefs.destinationUri ?: run {
            prefs.lastUpdateSummary = BackgroundCheck(Instant.now(), failure = BackgroundIssue.FOLDER).encode()
            return@withContext Result.success()
        }
        var count = 0

        try {
            val client = GitHubClient(GitHubAuthStore(applicationContext).token(),applicationContext).apply {
                allowStale = false
                loadMetadata = false
            }
            val network = applicationContext.getSystemService(android.net.ConnectivityManager::class.java)
            if (prefs.wifiOnly && network.isActiveNetworkMetered) return@withContext Result.retry()
            val sources = prefs.enabledRepos.filter {
                prefs.rule(it) != "Off" && (!prefs.unmetered(it) || !network.isActiveNetworkMetered)
            }.map { repo ->
                DriverCatalog.curated.find { it.repo == repo } ?: DriverSource(repo, repo.substringBefore('/'), "")
            }
            val snapshot = client.loadCatalog(sources)
            val override = prefs.gpuGenerationOverride
            val profile = DeviceAdvisor.withOverride(DeviceAdvisor.detect(), override)
            val failures = snapshot.failures.toMutableMap()
            val library = (applicationContext as DriverDriverApp).library
            val downloader = DriverDownloader(applicationContext, client)
            var reviewCount = 0
            DeviceAdvisor.eligible(snapshot.releases,profile,prefs.stableOnly,prefs.recommendedOnly,true).forEach { release ->
                val rule=prefs.rule(release.sourceRepo)
                if (isStopped || !prefs.autoUpdate || prefs.destinationUri != destination) return@withContext Result.success()
                if (rule == "Off" || release.sourceRepo !in prefs.enabledRepos || release.sourceRepo in failures) return@forEach
                val eligible = DeviceAdvisor.eligible(listOf(release), profile, prefs.stableOnly,
                    recommended = true, latest = true, unattended = true).flatMap { it.assets }
                val files=when(rule) {
                    "Notify" -> emptyList()
                    "Balanced" -> eligible.filter { it.name.contains("-b_",true) }
                    "Performance" -> eligible.filter { it.name.contains("-p_",true) }
                    "Download" -> eligible
                    else -> emptyList()
                }
                val limit = prefs.limit(release.sourceRepo)
                fun stopped(): Boolean = isStopped || !prefs.autoUpdate || prefs.destinationUri != destination ||
                    prefs.rule(release.sourceRepo) != rule || prefs.gpuGenerationOverride != override ||
                    prefs.limit(release.sourceRepo) != limit || release.sourceRepo !in prefs.enabledRepos ||
                    (prefs.unmetered(release.sourceRepo) || prefs.wifiOnly) && network.isActiveNetworkMetered
                if (stopped()) return@forEach
                if(files.size!=1 || (limit>0 && files.single().sizeBytes>limit*1048576L)) {
                    if (!prefs.notified(release.sourceRepo, release.tag) && notifyUpdate(applicationContext, release)) {
                        prefs.markNotified(release.sourceRepo, release.tag)
                    }
                    return@forEach
                }
                val asset = files.single()
                DriverDownloader.transferLock.withLock {
                    if (stopped()) return@withLock
                    val rows = library.all()
                    if (library.error() != null) fail(msg(R.string.restore_before))
                    val previous = rows.firstOrNull { it.asset.archiveKey == asset.archiveKey }
                    if (previous?.removedByUser == true) return@withLock
                    val health = previous?.takeIf { it.documentUri != null }
                        ?.let { checkArchive(applicationContext, it, deep = false) }
                    if (requiresReview(asset, rows, health)) {
                        reviewCount++
                        val key = "review:" + asset.archiveKey
                        if (!prefs.notified(release.sourceRepo, key) &&
                            notifyUpdate(applicationContext, release.copy(title = applicationContext.forAppLanguage().getString(R.string.review_file, asset.name)))) {
                            prefs.markNotified(release.sourceRepo, key)
                        }
                    } else if (!DownloadPolicy.skipSaved(asset, previous, prefs.downloadMarkers)) try {
                        // Network status is a system call. Avoid doing it for each 64 KiB read.
                        var nextCheck = 0L
                        val saved = downloader.download(destination, release.sourceRepo.substringBefore('/'), asset,
                            cancelled = {
                                val now = android.os.SystemClock.elapsedRealtime()
                                isStopped || if (now >= nextCheck) {
                                    nextCheck = now + 500
                                    stopped() || library.entries.value.firstOrNull { it.asset.archiveKey == asset.archiveKey } != previous
                                } else false
                            }, previousChecksum = previous?.checksum)
                        library.save(SavedDriver(asset, release.sourceRepo.substringBefore('/'), release.title,
                            release.htmlUrl, saved.uri, Instant.now().toString(), localSha256 = saved.sha256.takeIf { asset.sha256 == null }), keepNotes = true)
                        prefs.markDownloaded(asset.archiveKey,destination)
                        count++
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        failures[release.sourceRepo] = downloadFailure(error)
                    }
                }
            }
            prefs.lastUpdateSummary = BackgroundCheck(Instant.now(), count, reviewCount, failures.keys.toList()).encode()
            if (failures.isEmpty() || runAttemptCount >= 2 || failures.values.none { it.retryable }) Result.success() else Result.retry()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val issue = when (error) {
                is SecurityException, is java.io.FileNotFoundException -> BackgroundIssue.FOLDER
                is java.io.IOException -> BackgroundIssue.NETWORK
                is AppFailure -> if (error.problem.message.id == R.string.restore_before) BackgroundIssue.LIBRARY else BackgroundIssue.OTHER
                else -> BackgroundIssue.OTHER
            }
            prefs.lastUpdateSummary = BackgroundCheck(Instant.now(), count, failure = issue).encode()
            if (runAttemptCount < 2 && error.catalogProblem().retryable) Result.retry() else Result.success()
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
