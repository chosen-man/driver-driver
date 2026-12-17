package com.ubercharged.driverdriver

import android.content.Context
import android.net.Uri

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("driver_driver", Context.MODE_PRIVATE)

    var destinationUri: Uri?
        get() = prefs.getString(KEY_DESTINATION, null)?.let(Uri::parse)
        set(value) { prefs.edit().putString(KEY_DESTINATION, value?.toString()).apply() }

    var destinationName: String?
        get() = prefs.getString(KEY_DESTINATION_NAME, null)
        set(value) { prefs.edit().putString(KEY_DESTINATION_NAME, value).apply() }

    var autoUpdate: Boolean
        get() = prefs.getBoolean(KEY_AUTO_UPDATE, false)
        set(value) { prefs.edit().putBoolean(KEY_AUTO_UPDATE, value).apply() }

    var enabledRepos: Set<String>
        get() = prefs.getStringSet(KEY_ENABLED_REPOS, null)?.toSet()
            ?: DriverCatalog.curated.map { it.repo }.toSet()
        set(value) { prefs.edit().putStringSet(KEY_ENABLED_REPOS, value).apply() }

    var customRepos: Set<String>
        get() = prefs.getStringSet(KEY_CUSTOM_REPOS, emptySet())?.toSet().orEmpty()
        set(value) { prefs.edit().putStringSet(KEY_CUSTOM_REPOS, value).apply() }

    var downloadedUrls: Set<String>
        get() = prefs.getStringSet(KEY_DOWNLOADED_URLS, emptySet())?.toSet().orEmpty()
        set(value) { prefs.edit().putStringSet(KEY_DOWNLOADED_URLS, value).apply() }

    var lastUpdateSummary: String?
        get() = prefs.getString(KEY_LAST_UPDATE, null)
        set(value) { prefs.edit().putString(KEY_LAST_UPDATE, value).apply() }

    var recommendedOnly: Boolean
        get() = prefs.getBoolean(KEY_RECOMMENDED_ONLY, true)
        set(value) { prefs.edit().putBoolean(KEY_RECOMMENDED_ONLY, value).apply() }

    var mostRecentOnly: Boolean
        get() = prefs.getBoolean(KEY_MOST_RECENT_ONLY, false)
        set(value) { prefs.edit().putBoolean(KEY_MOST_RECENT_ONLY, value).apply() }

    var themeMode: ThemeMode
        get() = prefs.getString(KEY_THEME_MODE, null)?.let { value ->
            ThemeMode.entries.firstOrNull { it.name == value }
        } ?: ThemeMode.AUTO
        set(value) { prefs.edit().putString(KEY_THEME_MODE, value.name).apply() }

    var accentColor: AccentColor
        get() = prefs.getString(KEY_ACCENT_COLOR, null)?.let { value ->
            AccentColor.entries.firstOrNull { it.name == value }
        } ?: AccentColor.LIME
        set(value) { prefs.edit().putString(KEY_ACCENT_COLOR, value.name).apply() }

    var ramboMode: Boolean
        get() = prefs.getBoolean(KEY_RAMBO_MODE, false)
        set(value) { prefs.edit().putBoolean(KEY_RAMBO_MODE, value).apply() }

    var skipAddSourceGuide: Boolean
        get() = prefs.getBoolean(KEY_SKIP_ADD_SOURCE_GUIDE, false)
        set(value) { prefs.edit().putBoolean(KEY_SKIP_ADD_SOURCE_GUIDE, value).apply() }

    var stableOnly: Boolean
        get() = prefs.getBoolean("stable_only", true)
        set(value) { prefs.edit().putBoolean("stable_only", value).apply() }

    var wifiOnly: Boolean
        get() = prefs.getBoolean("wifi_only", true)
        set(value) { prefs.edit().putBoolean("wifi_only", value).apply() }

    var gpuGenerationOverride: Int?
        get() = prefs.getInt("gpu_generation_override", 0).takeIf { it in 6..8 }
        set(value) { prefs.edit().putInt("gpu_generation_override", value ?: 0).apply() }

    var lastCatalogCheck: String?
        get() = prefs.getString("last_catalog_check", null)
        set(value) { prefs.edit().putString("last_catalog_check", value).apply() }

    fun markDownloaded(url: String, folder:Uri) = synchronized(downloadLock) {
        if(destinationUri!=folder) return@synchronized
        downloadedUrls = downloadedUrls + url
    }

    fun rule(repo:String) = prefs.getString("rule:$repo","Download") ?: "Download"
    fun rule(repo:String,value:String) = prefs.edit().putString("rule:$repo",value).apply()
    fun unmetered(repo:String) = prefs.getBoolean("unmetered:$repo",false)
    fun unmetered(repo:String,value:Boolean) = prefs.edit().putBoolean("unmetered:$repo",value).apply()
    fun limit(repo:String) = prefs.getInt("limit:$repo",0)
    fun limit(repo:String,value:Int) = prefs.edit().putInt("limit:$repo",value).apply()
    fun notified(repo:String,tag:String):Boolean {
        if(prefs.getString("seen:$repo",null)==tag) return true
        prefs.edit().putString("seen:$repo",tag).apply()
        return false
    }

    fun enableNewCuratedSources() {
        val legacySources = setOf(
            "K11MCH1/AdrenoToolsDrivers",
            "StevenMXZ/Adreno-Tools-Drivers",
            "whitebelyash/AdrenoToolsDrivers",
            "WinNative-Emu/Drivers",
        )
        val current = DriverCatalog.curated.map { it.repo }.toSet()
        val previouslySeen = prefs.getStringSet(KEY_SEEN_CURATED_REPOS, legacySources)?.toSet() ?: legacySources
        val newlyAdded = current - previouslySeen
        if (newlyAdded.isNotEmpty()) enabledRepos = enabledRepos + newlyAdded
        prefs.edit().putStringSet(KEY_SEEN_CURATED_REPOS, current).apply()
    }

    companion object {
        private val downloadLock = Any()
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
