package com.ubercharged.driverdriver

object DriverCatalog {
    const val DUO = "sherft2607/turnip-adreno722-duo"
    const val VAUZI = "Vauzi-17/710"
    const val FAUX = "faux123/turnip-faux123-driver"
    const val BANNER = "The412Banner/Banners-Turnip"
    const val ARMS = "bmdhacks/armsx2-turnip"
    val starter = listOf(
        DriverSource(
            repo = "K11MCH1/AdrenoToolsDrivers",
            displayName = "KIMCHI",
            description = "Long-running AdrenoTools driver archive for Eden, Vita3K, Winlator and more.",
        ),
        DriverSource(
            repo = "StevenMXZ/Adreno-Tools-Drivers",
            displayName = "StevenMXZ",
            description = "Current Qualcomm and Turnip builds, including Adreno 7xx and 8xx releases.",
        ),
        DriverSource(
            repo = "whitebelyash/AdrenoToolsDrivers",
            displayName = "whitebelyash",
            description = "Experimental mainline Turnip builds with newer GPU-family support.",
        ),
        DriverSource(
            repo = "WinNative-Emu/Drivers",
            displayName = "WinNative",
            description = "Unified AdrenoTools-compatible Turnip packages from the WinNative team.",
        ),
        DriverSource(
            repo = "MrPurple666/purple-turnip",
            displayName = "Mr Purple",
            description = "Unified Mr Purple Turnip packages for Adreno 6xx, 7xx and 8xx devices.",
        ),
        DriverSource(
            repo = "nihui/mesa-turnip-android-driver",
            displayName = "Mesa Android",
            description = "Mesa Turnip Android builds tracking upstream stable releases for Adreno 6xx and 7xx.",
        ),
    )

    val extra = listOf(
        DriverSource(DUO, "Turnip Duo", "Retroid Pocket Duo • Adreno 722 only"),
        DriverSource(VAUZI, "Vauzi", "Adreno 710 / 720 / 722 • experimental emulator variants"),
        DriverSource(FAUX, "faux123", "Adreno 6xx / 7xx / 8xx • tested on Pocket Duo and Adreno 740"),
        DriverSource(BANNER, "Banner", "Experimental 710 / 720 / 722 test builds and other Adreno variants"),
        DriverSource(ARMS, "ARMSX2", "Android build for ARMSX2 • check emulator requirements"),
    )
    val curated = starter + extra
    fun recommended(profile: DeviceProfile): List<DriverSource> {
        if (profile.label == "Adreno 722") return extra.take(3)
        val gen = profile.adrenoGeneration ?: return emptyList()
        if (gen !in 6..8) return emptyList()
        return curated.filter {
            when(it.repo) {
                DUO, BANNER, ARMS -> false
                VAUZI -> profile.label in setOf("Adreno 710","Adreno 720")
                "nihui/mesa-turnip-android-driver" -> gen in 6..7
                else -> true
            }
        }
    }

    fun isValidRepo(value: String): Boolean =
        value.matches(Regex("^[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}$")) && value.substringAfter('/') !in setOf(".", "..")

    fun enabledSources(sources: List<DriverSource>): List<DriverSource> =
        sources.filter { it.enabled }

    /** Keep the previous page only for sources that failed or were outside this refresh. */
    fun mergeReleases(
        previous: List<DriverRelease>,
        snapshot: CatalogSnapshot,
        requested: Set<String>,
        enabled: Set<String>,
    ): List<DriverRelease> {
        val retained = previous.filter { it.sourceRepo !in requested || it.sourceRepo in snapshot.failures }
        return (snapshot.releases + retained)
            .filter { it.sourceRepo in enabled }
            .distinctBy { it.sourceRepo to it.tag }
            .sortedByDescending { it.publishedAt }
    }

    fun isDriverAsset(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".zip") || lower.endsWith(".adpkg") || lower.endsWith(".adpkg.zip")
    }

    fun safeFileName(value: String): String = value
        .replace(Regex("[\\\\/:*?\"<>|]"), "_")
        .trim()
        .ifBlank { "driver.zip" }
}
