package com.ubercharged.driverdriver

object DriverCatalog {
    const val MESA_LIBRARY = "nihui/mesa-turnip-android-driver"
    const val PANVK = "zenithblue-oss/panvk-kbase-android"
    const val DUO = "sherft2607/turnip-adreno722-duo"
    const val VAUZI = "Vauzi-17/710"
    const val FAUX = "faux123/turnip-faux123-driver"
    const val BANNER = "The412Banner/Banners-Turnip"
    const val ARMS = "bmdhacks/armsx2-turnip"
    // Keep the provider in the ID. A similarly named GitHub project is a different source.
    const val DROID = "DroidDeck/Drivers@GitLab"
    private val repoFormat = Regex("^[A-Za-z0-9][A-Za-z0-9-]{0,38}/[A-Za-z0-9_.-]{1,100}$")
    private val forbidden = Regex("[\\\\/:*?\"<>|]")
    private val controls = Regex("""[\p{Cc}\p{Cf}]""")
    private val retired = setOf("WinNative-Emu/Drivers", "Droid-Deck/Drivers", "Droid-Deck/Drivers-CI")
    fun retired(repo: String?) = retired.any { it.equals(repo?.trim(), true) }
    fun active(repos: Set<String>) = repos.filterNotTo(linkedSetOf(), ::retired)
    fun projectUrl(repo: String) = when {
        repo == DROID || retired(repo) -> DroidDeckFeed.PROJECT
        else -> "https://github.com/$repo"
    }
    fun displayRepo(repo: String) = if (repo == DROID) "GitLab · droiddeck/Drivers" else repo
    fun isDroidDeck(repo: String) = repo == DROID || repo.equals("Droid-Deck/Drivers", true)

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
        DriverSource(DROID, "DroidDeck", summary = R.string.droid_summary),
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
    ) + manual
    val curated = starter + extra

    fun defaultRepos(previouslySeen: Set<String>?): Set<String> =
        starter.map { it.repo }.toSet() +
            if (previouslySeen != null && MESA_LIBRARY in previouslySeen && PANVK !in previouslySeen)
                setOf(MESA_LIBRARY) else emptySet()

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
                DUO, BANNER, ARMS -> false
                VAUZI -> profile.label in setOf("Adreno 710","Adreno 720")
                else -> true
            }
        }
    }

    fun isValidRepo(value: String): Boolean =
        value.matches(repoFormat) && value.substringAfter('/') !in setOf(".", "..")

    fun enabledSources(sources: List<DriverSource>): List<DriverSource> =
        sources.filter { it.enabled && !retired(it.repo) }

    /** Keep the previous page only for sources that failed or were outside this refresh. */
    fun mergeReleases(
        previous: List<DriverRelease>,
        snapshot: CatalogSnapshot,
        requested: Set<String>,
        enabled: Set<String>,
    ): List<DriverRelease> {
        val retained = previous.filter { old ->
            old.sourceRepo !in requested || snapshot.failures[old.sourceRepo]?.let {
                // A partial verification must not reintroduce a rejected ZIP from a previous refresh.
                it.message.id != R.string.files_unverified
            } == true
        }
        return (snapshot.releases + retained)
            .filter { it.sourceRepo in enabled && !retired(it.sourceRepo) }
            .distinctBy { it.sourceRepo to it.tag }
            .sortedByDescending { it.publishedAt }
    }

    fun isDriverAsset(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".zip") || lower.endsWith(".adpkg") || lower.endsWith(".adpkg.zip")
    }

    fun safeFileName(value: String): String = value
        .replace(forbidden, "_")
        .trim()
        .replace(controls, "_")
        .takeUnless { it.isBlank() || it == "." || it == ".." } ?: "driver.zip"
}
