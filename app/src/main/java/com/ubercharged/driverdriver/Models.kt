package com.ubercharged.driverdriver

data class DriverSource(
    val repo: String,
    val displayName: String,
    val description: String = "",
    val stars: Int = 0,
    val enabled: Boolean = true,
    val custom: Boolean = false,
    @androidx.annotation.StringRes val summary: Int? = null,
)

data class DriverAsset(
    val id: Long,
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val downloadCount: Int,
    val sha256: String? = null,
) {
    // A release link can be reused after an asset is deleted and uploaded again.
    val archiveKey = "$id:$sizeBytes:${sha256.orEmpty().lowercase()}:$downloadUrl"
}

data class DriverRelease(
    val sourceRepo: String,
    val sourceName: String,
    val tag: String,
    val title: String,
    val publishedAt: String,
    val htmlUrl: String,
    val prerelease: Boolean,
    val assets: List<DriverAsset>,
    val notes: String = "",
    val originalAssetCount: Int = assets.size,
    // Live evidence for notifications only. Never restored from a cached or imported row.
    internal val newestOnPartialPage: Boolean = false,
)

data class CatalogSnapshot(
    val sources: List<DriverSource> = emptyList(),
    val releases: List<DriverRelease> = emptyList(),
    val rateLimitRemaining: Int? = null,
    val failures: Map<String, Problem> = emptyMap(),
)

enum class AppMode(@androidx.annotation.StringRes val label: Int) {
    SIMPLE(R.string.simple), ADVANCED(R.string.advanced);

    fun showTour(completed: Set<String>, replay: Boolean = false) = replay || name !in completed

    companion object {
        fun restore(value: String?, existingInstall: Boolean): AppMode? =
            if (value == null && existingInstall) ADVANCED else entries.find { it.name == value }
    }
}

enum class LoadingState { IDLE, LOADING, READY, ERROR }

data class DriverUiState(
    val loadingState: LoadingState = LoadingState.IDLE,
    val sources: List<DriverSource> = emptyList(),
    val releases: List<DriverRelease> = emptyList(),
    val destinationName: String? = null,
    val destinationProblem: UiMessage? = null,
    val autoUpdate: Boolean = false,
    val message: String? = null,
    val downloadingUrls: Set<String> = emptySet(),
    val searchQuery: String = "",
    val rateLimitRemaining: Int? = null,
    val recommendedOnly: Boolean = true,
    val mostRecentOnly: Boolean = false,
    val deviceProfile: String = "Detecting device…",
    val githubUser: String? = null,
    val githubAuthBusy: Boolean = false,
    val githubDeviceCode: GitHubDeviceCode? = null,
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val accentColor: AccentColor = AccentColor.LIME,
    val ramboMode: Boolean = false,
    val console: ConsoleTheme = ConsoleTheme.CLASSIC,
    val stableOnly: Boolean = true,
    val wifiOnly: Boolean = true,
    val library: List<SavedDriver> = emptyList(),
    val downloadProgress: Map<String, Long> = emptyMap(),
    val lastChecked: String? = null,
    val sourceErrors: Map<String, Problem> = emptyMap(),
)

data class SavedDriver(
    val asset: DriverAsset,
    val creator: String,
    val releaseTitle: String,
    val releaseUrl: String,
    val documentUri: String? = null,
    val savedAt: String = "",
    val game: String = "",
    val emulator: String = "",
    val notes: String = "",
    val verdict: DriverVerdict = DriverVerdict.UNTESTED,
    val pinned: Boolean = false,
    val results: List<GameResult> = emptyList(),
    val localSha256: String? = null,
    val relinked: Boolean = false,
    val removedByUser: Boolean = false,
    val fromBackup: Boolean = false,
    // Local only. Empty for older files, imports and releases requiring manual review.
    val confirmedGpu: String? = null,
) {
    val checksum: String? get() = asset.sha256 ?: localSha256
}

data class GameResult(val game:String, val emulator:String, val gpu:String, val verdict:DriverVerdict, val notes:String, val date:String)

enum class DriverVerdict(@androidx.annotation.StringRes val label: Int) {
    UNTESTED(R.string.untested), WORKS(R.string.known_good), ISSUES(R.string.has_issues)
}

enum class ThemeMode(@androidx.annotation.StringRes val label: Int) {
    AUTO(R.string.auto), LIGHT(R.string.light), DARK(R.string.dark), BLACK(R.string.black);

    fun isDark(systemDark: Boolean) = this == DARK || this == BLACK || (this == AUTO && systemDark)
}

enum class AccentColor(@androidx.annotation.StringRes val label: Int, val argb: Long, val lightArgb: Long) {
    LIME(R.string.lime, 0xFFB0F565, 0xFF3B6812),
    CYAN(R.string.cyan, 0xFF68E2E4, 0xFF006972),
    BLUE(R.string.blue, 0xFF8AB8FF, 0xFF2456B2),
    VIOLET(R.string.violet, 0xFFC7AAFF, 0xFF6B40AE),
    CORAL(R.string.coral, 0xFFFF978B, 0xFFA83235),
    AMBER(R.string.amber, 0xFFFFC364, 0xFF885000),
}

data class GitHubDeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresIn: Int,
    val interval: Int,
)
