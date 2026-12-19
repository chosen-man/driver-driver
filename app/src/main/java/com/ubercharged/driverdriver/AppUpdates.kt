package com.ubercharged.driverdriver

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private const val WORK = "driver-driver-app-releases"
private const val CHANNEL = "app-releases"
private const val NOTIFICATION = 1

/** One coordinator for launches, Settings and WorkManager. Only the HTTP call runs off main. */
class AppUpdates(private val app: DriverDriverApp) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val prefs = app.getSharedPreferences("app_updates", Context.MODE_PRIVATE)
    private val manager = app.getSystemService(NotificationManager::class.java)
    private val current = MutableStateFlow(AppUpdateState(
        automatic = prefs.getBoolean("automatic", true),
        available = AppRelease.parse(prefs.getString("latest", null))?.takeIf { it.newerThan(BuildConfig.VERSION_NAME) },
        checkedAt = prefs.getLong("checked", 0),
        dismissed = prefs.getString("dismissed", null),
        error = prefs.getString("error", null),
    ))
    val state = current.asStateFlow()

    fun schedule() {
        val work = WorkManager.getInstance(app)
        if (!state.value.automatic) {
            manager.cancel(CHANNEL, NOTIFICATION)
            work.cancelUniqueWork(WORK)
            return
        }
        val request = PeriodicWorkRequestBuilder<AppUpdateWorker>(12, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setInitialDelay(12, TimeUnit.HOURS)
            .build()
        work.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        if (state.value.available == null) manager.cancel(CHANNEL, NOTIFICATION)
    }

    fun setAutomatic(enabled: Boolean) {
        prefs.edit { putBoolean("automatic", enabled) }
        current.value = state.value.copy(automatic = enabled)
        schedule()
        refresh()
    }

    fun dismiss(release: AppRelease) {
        prefs.edit { putString("dismissed", release.version) }
        current.value = state.value.copy(dismissed = release.version)
        manager.cancel(CHANNEL, NOTIFICATION)
    }

    fun refresh(manual: Boolean = false) {
        scope.launch { check(manual) }
    }

    suspend fun check(manual: Boolean = false) = withContext(Dispatchers.Main.immediate) {
        val before = state.value
        if (before.checking) {
            if (!before.automatic) manager.cancel(CHANNEL, NOTIFICATION)
            return@withContext
        }
        if (!manual && !before.due(System.currentTimeMillis(), prefs.getLong("attempt", 0))) {
            updateAlert()
            return@withContext
        }
        current.value = before.copy(checking = true)
        try {
            val release = withContext(Dispatchers.IO) { AppRelease.latest() }
            if (!manual && !state.value.automatic) return@withContext
            val now = System.currentTimeMillis()
            prefs.edit {
                putString("latest", release.version)
                putLong("checked", now)
                putLong("attempt", now)
                remove("error")
            }
            current.value = state.value.copy(
                available = release.takeIf { it.newerThan(BuildConfig.VERSION_NAME) },
                checkedAt = now,
                error = null,
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            // Retain the last known release and successful check when offline.
            val message = if (failure is IllegalStateException) failure.message
                else "Couldn’t reach GitHub. Check your connection and try again."
            prefs.edit {
                putLong("attempt", System.currentTimeMillis())
                putString("error", message)
            }
            current.value = state.value.copy(error = message)
        } finally {
            current.value = state.value.copy(checking = false)
            updateAlert()
        }
    }

    private fun updateAlert() {
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, "Driver Driver app updates", NotificationManager.IMPORTANCE_DEFAULT)
        )
        current.value = state.value.copy(notificationsAllowed = manager.channelEnabled(CHANNEL))
        val release = state.value.banner
        if (release == null) {
            manager.cancel(CHANNEL, NOTIFICATION)
            return
        }
        if (!state.value.shouldNotify(prefs.getString("sent", null))) return
        val open = PendingIntent.getActivity(app, 0,
            Intent(Intent.ACTION_VIEW, release.page.toUri()), PendingIntent.FLAG_IMMUTABLE)
        val alert = Notification.Builder(app, CHANNEL)
            .setSmallIcon(R.drawable.driver_mark)
            .setContentTitle("Driver Driver ${release.version} is available")
            .setContentText("See what’s new and download the APK on GitHub.")
            .setContentIntent(open)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .build()
        if (manager.postIfAllowed(CHANNEL, NOTIFICATION, alert)) {
            prefs.edit { putString("sent", release.version) }
        }
    }
}

class AppUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        (applicationContext as DriverDriverApp).appUpdates.check()
        return Result.success()
    }
}
