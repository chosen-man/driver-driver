package com.ubercharged.driverdriver

data class DriverSource(
    val repo: String,
    val displayName: String,
    val description: String,
    val stars: Int = 0,
    val enabled: Boolean = true,
    val custom: Boolean = false,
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
)

data class CatalogSnapshot(
    val sources: List<DriverSource> = emptyList(),
    val releases: List<DriverRelease> = emptyList(),
    val rateLimitRemaining: Int? = null,
    val failures: Map<String, String> = emptyMap(),
)

enum class AppMode(val label: String) {
    SIMPLE("Simple"), ADVANCED("Advanced");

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
    val sourceErrors: Map<String, String> = emptyMap(),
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
) {
    val checksum: String? get() = asset.sha256 ?: localSha256
}

data class GameResult(val game:String, val emulator:String, val gpu:String, val verdict:DriverVerdict, val notes:String, val date:String)

enum class DriverVerdict(val label: String) {
    UNTESTED("Not tested"), WORKS("Known good"), ISSUES("Has issues")
}

enum class ThemeMode(val label: String) {
    AUTO("Auto"), LIGHT("Light"), DARK("Dark"), BLACK("Black");

    fun isDark(systemDark: Boolean) = this == DARK || this == BLACK || (this == AUTO && systemDark)
}

enum class AccentColor(val label: String, val argb: Long, val lightArgb: Long) {
    LIME("Lime", 0xFFB0F565, 0xFF3B6812),
    CYAN("Cyan", 0xFF68E2E4, 0xFF006972),
    BLUE("Blue", 0xFF8AB8FF, 0xFF2456B2),
    VIOLET("Violet", 0xFFC7AAFF, 0xFF6B40AE),
    CORAL("Coral", 0xFFFF978B, 0xFFA83235),
    AMBER("Amber", 0xFFFFC364, 0xFF885000),
}

data class GitHubDeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val expiresIn: Int,
    val interval: Int,
)
