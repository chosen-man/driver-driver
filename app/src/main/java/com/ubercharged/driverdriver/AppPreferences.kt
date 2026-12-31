package com.ubercharged.driverdriver

import android.content.Context
import android.net.Uri
import androidx.core.content.edit

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("driver_driver", Context.MODE_PRIVATE)

    // Capture the upgrade decision before device detection writes setup defaults.
    // An interrupted first launch must still ask, even after the catalog has loaded.
    fun initialMode(): AppMode? {
        val stored = prefs.getString(KEY_MODE, null)
        val mode = AppMode.restore(stored, prefs.contains(KEY_SEEN_CURATED_REPOS) ||
            prefs.contains(KEY_DESTINATION) || prefs.contains(KEY_ENABLED_REPOS))
        if (stored == null) prefs.edit { putString(KEY_MODE, mode?.name ?: "CHOOSING") }
        return mode
    }

    fun chooseMode(mode: AppMode) = prefs.edit { putString(KEY_MODE, mode.name) }

    val completedTours: Set<String>
        get() = prefs.getStringSet("completed_tours", null).orEmpty()

    fun finishTour(mode: AppMode) = prefs.edit {
        putStringSet("completed_tours", completedTours + mode.name)
        remove("tour_step:$mode")
        remove("tour_key:$mode")
        remove("tour_skips:$mode")
        remove("tour_review:$mode")
        remove("tour_verdict:$mode")
    }

    fun tourStep(mode: AppMode) = prefs.getString("tour_step:$mode", null)
    fun tourKey(mode: AppMode) = prefs.getString("tour_key:$mode", null)

    internal fun tourSkips(mode: AppMode): List<String> =
        prefs.getString("tour_skips:$mode", null).orEmpty().lines().filter(String::isNotBlank)

    internal fun tourReview(mode: AppMode): SimpleReview? =
        SimpleReview.entries.find { it.name == prefs.getString("tour_review:$mode", null) }

    internal fun tourVerdict(mode: AppMode): DriverVerdict =
        DriverVerdict.entries.find { it.name == prefs.getString("tour_verdict:$mode", null) } ?: DriverVerdict.UNTESTED

    internal fun saveTour(
        mode: AppMode, step: String, key: String?, skipped: List<String> = emptyList(),
        review: SimpleReview? = null, verdict: DriverVerdict = DriverVerdict.UNTESTED,
    ) = prefs.edit {
        putString("tour_step:$mode", step)
        putString("tour_key:$mode", key)
        // Release URLs have no line breaks. Preserve order for Previous driver.
        putString("tour_skips:$mode", skipped.joinToString("\n"))
        putString("tour_review:$mode", review?.name)
        putString("tour_verdict:$mode", verdict.name)
    }

    var requestedNotifications: Boolean
        get() = prefs.getBoolean("requested_notifications", false)
        set(value) { prefs.edit { putBoolean("requested_notifications", value) } }

    val destinationUri: Uri?
        get() = prefs.getString(KEY_DESTINATION, null)?.let(Uri::parse)

    val destinationName: String?
        get() = prefs.getString(KEY_DESTINATION_NAME, null)

    fun selectDestination(folder: Uri, name: String) = synchronized(downloadLock) {
        prefs.edit {
            if (destinationUri != folder) remove(KEY_DOWNLOADED_URLS)
            putString(KEY_DESTINATION, folder.toString())
            putString(KEY_DESTINATION_NAME, name)
        }
    }

    var autoUpdate: Boolean
        get() = prefs.getBoolean(KEY_AUTO_UPDATE, false)
        set(value) { prefs.edit { putBoolean(KEY_AUTO_UPDATE, value) } }

    var enabledRepos: Set<String>
        get() = DriverCatalog.active(prefs.getStringSet(KEY_ENABLED_REPOS, null)
            ?: DriverCatalog.defaultRepos(prefs.getStringSet(KEY_SEEN_CURATED_REPOS, null)))
        set(value) { prefs.edit { putStringSet(KEY_ENABLED_REPOS, DriverCatalog.active(value)) } }

    var customRepos: Set<String>
        get() = DriverCatalog.active(prefs.getStringSet(KEY_CUSTOM_REPOS, null).orEmpty())
        set(value) { prefs.edit { putStringSet(KEY_CUSTOM_REPOS, DriverCatalog.active(value)) } }

    var downloadMarkers: Set<String>
        get() = prefs.getStringSet(KEY_DOWNLOADED_URLS, emptySet())?.toSet().orEmpty()
        private set(value) { prefs.edit { putStringSet(KEY_DOWNLOADED_URLS, value) } }

    var lastUpdateSummary: String?
        get() = prefs.getString(KEY_LAST_UPDATE, null)
        set(value) { prefs.edit { putString(KEY_LAST_UPDATE, value) } }

    var recommendedOnly: Boolean
        get() = prefs.getBoolean(KEY_RECOMMENDED_ONLY, true)
        set(value) { prefs.edit { putBoolean(KEY_RECOMMENDED_ONLY, value) } }

    var mostRecentOnly: Boolean
        get() = prefs.getBoolean(KEY_MOST_RECENT_ONLY, false)
        set(value) { prefs.edit { putBoolean(KEY_MOST_RECENT_ONLY, value) } }

    var themeMode: ThemeMode
        get() = prefs.getString(KEY_THEME_MODE, null)?.let { value ->
            ThemeMode.entries.firstOrNull { it.name == value }
        } ?: ThemeMode.AUTO
        set(value) { prefs.edit { putString(KEY_THEME_MODE, value.name) } }

    var accentColor: AccentColor
        get() = prefs.getString(KEY_ACCENT_COLOR, null)?.let { value ->
            AccentColor.entries.firstOrNull { it.name == value }
        } ?: AccentColor.LIME
        set(value) { prefs.edit { putString(KEY_ACCENT_COLOR, value.name) } }

    var console: ConsoleTheme
        get() {
            val stored = prefs.getString("console_theme", null)
            return ConsoleTheme.entries.firstOrNull { it.name == stored } ?: ConsoleTheme.CLASSIC
        }
        set(value) { prefs.edit { putString("console_theme", value.name) } }

    var ramboMode: Boolean
        get() = prefs.getBoolean(KEY_RAMBO_MODE, false)
        set(value) { prefs.edit { putBoolean(KEY_RAMBO_MODE, value) } }

    var autopilotStarted: Boolean
        get() = prefs.getBoolean("autopilot_intro_v1", false)
        set(value) { prefs.edit { putBoolean("autopilot_intro_v1", value) } }

    var skipAddSourceGuide: Boolean
        get() = prefs.getBoolean(KEY_SKIP_ADD_SOURCE_GUIDE, false)
        set(value) { prefs.edit { putBoolean(KEY_SKIP_ADD_SOURCE_GUIDE, value) } }

    var stableOnly: Boolean
        get() = prefs.getBoolean("stable_only", true)
        set(value) { prefs.edit { putBoolean("stable_only", value) } }

    var wifiOnly: Boolean
        get() = prefs.getBoolean("wifi_only", true)
        set(value) { prefs.edit { putBoolean("wifi_only", value) } }

    var gpuGenerationOverride: Int?
        get() = prefs.getInt("gpu_generation_override", 0).takeIf { it in 6..8 }
        set(value) { prefs.edit { putInt("gpu_generation_override", value ?: 0) } }

    var lastCatalogCheck: String?
        get() = prefs.getString("last_catalog_check", null)
        set(value) { prefs.edit { putString("last_catalog_check", value) } }

    fun markDownloaded(key: String, folder:Uri) = synchronized(downloadLock) {
        if(destinationUri!=folder) return@synchronized
        downloadMarkers = downloadMarkers + key
    }

    fun unmarkDownloaded(asset: DriverAsset, folder: Uri) = synchronized(downloadLock) {
        if (destinationUri == folder) downloadMarkers = downloadMarkers - asset.archiveKey - asset.downloadUrl
    }

    fun rule(repo: String): String {
        val saved = prefs.getString("rule:$repo", null)
        if (saved == "Off" || DriverCatalog.retired(repo)) return "Off"
        if (DriverCatalog.isManual(repo)) return "Notify"
        if (saved == null && DriverCatalog.starter.any { it.repo == repo }) return "Download"
        return saved?.takeIf { it in setOf("Download", "Balanced", "Performance") } ?: "Notify"
    }
    fun rule(repo:String,value:String) = prefs.edit { putString("rule:$repo",value) }
    fun unmetered(repo:String) = prefs.getBoolean("unmetered:$repo",false)
    fun unmetered(repo:String,value:Boolean) = prefs.edit { putBoolean("unmetered:$repo",value) }
    fun limit(repo:String) = prefs.getInt("limit:$repo",0)
    fun limit(repo:String,value:Int) = prefs.edit { putInt("limit:$repo",value) }
    fun notified(repo: String, tag: String) = prefs.getString("seen:$repo", null) == tag

    fun markNotified(repo: String, tag: String) {
        prefs.edit { putString("seen:$repo", tag) }
    }

    val showDroidDeckMove: Boolean
        get() = prefs.getBoolean(KEY_DROID_MOVE, false) && DriverCatalog.DROID !in enabledRepos

    fun dismissDroidDeckMove() = prefs.edit { remove(KEY_DROID_MOVE) }

    fun configureCreators(profile: DeviceProfile) {
        // The worker may run before this migration. Both getters also exclude retired IDs.
        // An explicit empty selection must stay empty, including when the last feed retired.
        val rawEnabled = prefs.getStringSet(KEY_ENABLED_REPOS, null)
        val rawCustom = prefs.getStringSet(KEY_CUSTOM_REPOS, null)
        val seen = prefs.getStringSet(KEY_SEEN_CURATED_REPOS, null).orEmpty()
        val implicit = rawEnabled == null && "WinNative-Emu/Drivers" in seen && "Droid-Deck/Drivers" !in seen
        val followed = rawEnabled.orEmpty().any(DriverCatalog::retired)
        if (implicit || followed || rawCustom.orEmpty().any(DriverCatalog::retired)) {
            prefs.edit {
                if (implicit) putStringSet(KEY_ENABLED_REPOS, DriverCatalog.defaultRepos(seen))
                if ((implicit || followed) && DriverCatalog.DROID !in rawEnabled.orEmpty()) putBoolean(KEY_DROID_MOVE, true)
                rawEnabled?.let { putStringSet(KEY_ENABLED_REPOS, DriverCatalog.active(it)) }
                rawCustom?.let { putStringSet(KEY_CUSTOM_REPOS, DriverCatalog.active(it)) }
            }
        }
        normalizeCreators()
        if (prefs.contains(KEY_SEEN_CURATED_REPOS)) return
        // Persist the new-install defaults so catalog changes cannot silently alter the selection.
        if (!prefs.contains(KEY_ENABLED_REPOS)) {
            enabledRepos = DriverCatalog.initialRepos(profile)
        }
        prefs.edit { putStringSet(KEY_SEEN_CURATED_REPOS, DriverCatalog.curated.map { it.repo }.toSet()) }
    }

    // A previously custom source can now be built in. Preserve choices and rules even
    // if the user entered the GitHub owner with different capitalization.
    private fun normalizeCreators() {
        val custom=customRepos
        val promoted=custom.filter { old -> DriverCatalog.curated.any { it.repo.equals(old,true) } }
        if(promoted.isEmpty()) return
        val enabled=enabledRepos.toMutableSet()
        prefs.edit {
            for (old in promoted) {
                val repo = DriverCatalog.curated.first { it.repo.equals(old, true) }.repo
                if (enabled.remove(old)) enabled.add(repo)
                if (old != repo) {
                    if (!prefs.contains("rule:$repo")) putString("rule:$repo", rule(old))
                    if (!prefs.contains("limit:$repo")) putInt("limit:$repo", limit(old))
                    if (!prefs.contains("unmetered:$repo")) putBoolean("unmetered:$repo", unmetered(old))
                }
            }
            putStringSet(KEY_CUSTOM_REPOS, custom - promoted.toSet())
            putStringSet(KEY_ENABLED_REPOS, enabled)
        }
    }

    companion object {
        private val downloadLock = Any()
        private const val KEY_DROID_MOVE = "droiddeck_moved"
        private const val KEY_MODE = "app_mode"
        private const val KEY_DESTINATION = "destination_uri"
        private const val KEY_DESTINATION_NAME = "destination_name"
        private const val KEY_AUTO_UPDATE = "auto_update"
        private const val KEY_ENABLED_REPOS = "enabled_repos"
        private const val KEY_CUSTOM_REPOS = "custom_repos"
        private const val KEY_DOWNLOADED_URLS = "downloaded_urls"
        private const val KEY_LAST_UPDATE = "last_update"
        private const val KEY_RECOMMENDED_ONLY = "recommended_only"
        private const val KEY_MOST_RECENT_ONLY = "most_recent_only"
        private const val KEY_SEEN_CURATED_REPOS = "seen_curated_repos"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_ACCENT_COLOR = "accent_color"
        private const val KEY_RAMBO_MODE = "rambo_mode"
        private const val KEY_SKIP_ADD_SOURCE_GUIDE = "skip_add_source_guide"
    }
}
