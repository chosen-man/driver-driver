package com.ubercharged.driverdriver

object DriverCatalog {
    const val MESA_LIBRARY = "nihui/mesa-turnip-android-driver"
    const val PANVK = "zenithblue-oss/panvk-kbase-android"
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
            summary = R.string.kimchi_summary,
        ),
        DriverSource(
            repo = "StevenMXZ/Adreno-Tools-Drivers",
            displayName = "StevenMXZ",
            summary = R.string.steven_summary,
        ),
        DriverSource(
            repo = "whitebelyash/AdrenoToolsDrivers",
            displayName = "whitebelyash",
            summary = R.string.white_summary,
        ),
        DriverSource(
            repo = "MrPurple666/purple-turnip",
            displayName = "Mr Purple",
            summary = R.string.purple_summary,
        ),
    )

    const val TURNIP_Z = "AlexSanz0902/turnip-sd865-z"
    const val APEX = "Balemuni/Balemunis-Aurora"
    const val PEANUTS = "Alliance-Sky/turnip-peanuts-native"

    private val manual = listOf(
        DriverSource(MESA_LIBRARY, "Mesa Android", summary = R.string.mesa_summary),
        DriverSource(PANVK, "PanVK for Mali", summary = R.string.panvk_summary),
        DriverSource(TURNIP_Z, "TurnipZ", summary = R.string.turnipz_summary),
        DriverSource(APEX, "Balemuni Apex", summary = R.string.apex_summary),
        DriverSource(PEANUTS, "Peanuts Native", summary = R.string.peanuts_summary),
    )
    fun isManual(repo: String) = manual.any { it.repo.equals(repo, true) }

    val extra = listOf(
        DriverSource(DUO, "Turnip Duo", summary = R.string.duo_summary),
        DriverSource(VAUZI, "Vauzi", summary = R.string.vauzi_summary),
        DriverSource(FAUX, "faux123", summary = R.string.faux_summary),
        DriverSource(BANNER, "Banner", summary = R.string.banner_summary),
        DriverSource(ARMS, "ARMSX2", summary = R.string.arms_summary),
        DriverSource(DROID, "DroidDeck", summary = R.string.droid_summary),
    ) + manual
    val curated = starter + extra + DriverSource(
        WINNATIVE, "WinNative", summary = R.string.archived_summary,
    )

    // Older installs without an explicit selection followed WinNative by default.
    fun defaultRepos(previouslySeen: Set<String>?): Set<String> {
        val repos = starter.map { it.repo }.toSet() +
            if (previouslySeen != null && MESA_LIBRARY in previouslySeen && PANVK !in previouslySeen)
                setOf(MESA_LIBRARY) else emptySet()
        return if (previouslySeen != null && WINNATIVE in previouslySeen && DROID !in previouslySeen) {
            repos + WINNATIVE
        } else repos
    }

    fun initialRepos(profile: DeviceProfile): Set<String> = when {
        profile.label == "Adreno 722" || profile.hasArmModel -> recommended(profile).map { it.repo }.toSet()
        profile.adrenoGeneration in 6..8 -> defaultRepos(null)
        else -> emptySet()
    }

    fun recommended(profile: DeviceProfile): List<DriverSource> {
        if (profile.hasArmModel) return manual.filter { it.repo == PANVK }
        if (profile.label == "Adreno 722") return extra.filter { it.repo in setOf(DUO, VAUZI, FAUX) }
        val gen = profile.adrenoGeneration ?: return emptyList()
        if (gen !in 6..8) return emptyList()
        return curated.filter {
            !isManual(it.repo) && when(it.repo) {
                DUO, BANNER, ARMS, DROID, WINNATIVE -> false
                VAUZI -> profile.label in setOf("Adreno 710","Adreno 720")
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
        .replace(Regex("""[\p{Cc}\p{Cf}]"""), "_")
        .takeUnless { it.isBlank() || it == "." || it == ".." } ?: "driver.zip"
}
