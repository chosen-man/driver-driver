package com.ubercharged.driverdriver

object DriverCatalog {
    const val DUO = "sherft2607/turnip-adreno722-duo"
    const val VAUZI = "Vauzi-17/710"
    const val FAUX = "faux123/turnip-faux123-driver"
    const val BANNER = "The412Banner/Banners-Turnip"
    const val ARMS = "bmdhacks/armsx2-turnip"
    const val DROID = "Droid-Deck/Drivers"
    private const val WINNATIVE = "WinNative-Emu/Drivers"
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

    const val TURNIP_Z = "AlexSanz0902/turnip-sd865-z"
    const val APEX = "Balemuni/Balemunis-Aurora"
    const val PEANUTS = "Alliance-Sky/turnip-peanuts-native"

    private val manual = listOf(
        DriverSource(TURNIP_Z, "TurnipZ", "AlexSanz0902 tunes Turnip for Adreno 650. Version 0.5.0 adds initial 740 support. Check the release benchmarks for the RP5 and AYN Thor."),
        DriverSource(APEX, "Balemuni Apex", "Apex v2 requires Android 13 or newer. Ultimate targets Snapdragon 8 Gen 2. Check Universal for other supported devices."),
        DriverSource(PEANUTS, "Peanuts Native", "Alliance-Sky publishes separate Turnip packages for Peanuts Native. P1-Fix requires Android 12+ for Adreno 6xx and 7xx, or Android 14+ for 8xx."),
    )
    fun isManual(repo: String) = manual.any { it.repo.equals(repo, true) }

    val extra = listOf(
        DriverSource(DUO, "Turnip Duo", "Retroid Pocket Duo • Adreno 722 only"),
        DriverSource(VAUZI, "Vauzi", "Adreno 710 / 720 / 722 • experimental emulator variants"),
        DriverSource(FAUX, "faux123", "Adreno 6xx / 7xx / 8xx • tested on Pocket Duo and Adreno 740"),
        DriverSource(BANNER, "Banner", "Experimental 710 / 720 / 722 test builds and other Adreno variants"),
        DriverSource(ARMS, "ARMSX2", "Android build for ARMSX2 • check emulator requirements"),
        DriverSource(DROID, "DroidDeck", "Android emulator ZIPs only • check the release notes for compatibility"),
    ) + manual
    val curated = starter + extra + DriverSource(
        WINNATIVE, "WinNative", "Archived • select DroidDeck in All creators for newer Android emulator builds.",
    )

    // Older installs without an explicit selection followed WinNative by default.
    fun defaultRepos(previouslySeen: Set<String>?): Set<String> {
        val repos = starter.map { it.repo }.toSet()
        return if (previouslySeen != null && WINNATIVE in previouslySeen && DROID !in previouslySeen) {
            repos + WINNATIVE
        } else repos
    }

    fun recommended(profile: DeviceProfile): List<DriverSource> {
        if (profile.label == "Adreno 722") return extra.filter { it.repo in setOf(DUO, VAUZI, FAUX) }
        val gen = profile.adrenoGeneration ?: return emptyList()
        if (gen !in 6..8) return emptyList()
        return curated.filter {
            !isManual(it.repo) && when(it.repo) {
                DUO, BANNER, ARMS, DROID, WINNATIVE -> false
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
