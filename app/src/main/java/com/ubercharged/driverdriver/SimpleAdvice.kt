package com.ubercharged.driverdriver

import com.ubercharged.driverdriver.DeviceAdvisor.Match

internal data class SimplePick(val release: DriverRelease, val asset: DriverAsset, val reason: String)

/** A single suggestion for manual download. Never changes creator or background update settings. */
internal object SimpleAdvice {
    enum class Hardware { SUPPORTED, UNKNOWN, UNSUPPORTED }

    private val otherGpu = Regex("""(?i)\b(mali|powervr|xclipse|immortalis)\b""")

    fun hardware(profile: DeviceProfile): Hardware = when (profile.adrenoGeneration) {
        in 6..8 -> Hardware.SUPPORTED
        null -> if (otherGpu.containsMatchIn(profile.label)) Hardware.UNSUPPORTED else Hardware.UNKNOWN
        else -> Hardware.UNSUPPORTED
    }

    // Opt in only sources that publish emulator archives. A new catalog entry can target a
    // particular emulator or contain Android and Linux in the same ZIP.
    private val emulatorRepos = setOf(
        "K11MCH1/AdrenoToolsDrivers", "StevenMXZ/Adreno-Tools-Drivers", "MrPurple666/purple-turnip",
        DriverCatalog.DUO, DriverCatalog.FAUX,
    )

    // Some authors publish test releases as stable on GitHub, or bundle tools alongside drivers.
    private val needsReview = Regex(
        """(?i)(?<![a-z])(?:dev(?:elopment)?|debug|preview|pre|early[ _-]?access|rc|canary|snapshot|wip|""" +
            """linux|wayland|windows|winlator|steam|glibc|magisk|kernelsu|ksu|root|source|src|symbols)(?![a-z])"""
    )

    // Only trust a standalone support declaration, never incidental GPU mentions in changelogs.
    private val purpleSupport = Regex("""(?im)^[ •-]*Unified:[ ]*(A[678]XX(?:,[ ]*A[678]XX)*)[ ]*\r?$""")

    private data class Candidate(val pick: SimplePick, val rank: Int)

    // My downloads also contains manual picks from Advanced and files restored from a backup.
    fun canGuide(saved: SavedDriver, releases: List<DriverRelease>, profile: DeviceProfile): Boolean {
        val release = releases.find { row -> row.assets.any { it.archiveKey == saved.asset.archiveKey } }
            ?: return false
        val pick = recommend(listOf(release), DriverCatalog.curated, profile, listOf(saved))
        return pick?.asset?.archiveKey == saved.asset.archiveKey
    }

    fun recommend(
        releases: List<DriverRelease>,
        sources: List<DriverSource>,
        profile: DeviceProfile,
        library: List<SavedDriver> = emptyList(),
        sdk: Int = android.os.Build.VERSION.SDK_INT,
    ): SimplePick? {
        if (hardware(profile) != Hardware.SUPPORTED) return null
        val enabled = sources.filter { it.enabled && !it.custom && it.repo in emulatorRepos }.map { it.repo }.toSet()
        val byUrl = library.groupBy { it.asset.downloadUrl }
        return releases.asSequence()
            .filter { it.sourceRepo in enabled && !it.prerelease }
            .filter { it.sourceRepo != "MrPurple666/purple-turnip" || sdk >= 30 }
            .filterNot { needsReview.containsMatchIn(it.title) || needsReview.containsMatchIn(it.tag) }
            .mapNotNull { chooseVariant(it, profile, byUrl) }
            .maxWithOrNull(compareBy<Candidate> { it.rank }.thenBy { it.pick.release.publishedAt })
            ?.pick
    }

    private fun chooseVariant(
        release: DriverRelease,
        profile: DeviceProfile,
        byUrl: Map<String, List<SavedDriver>>,
    ): Candidate? {
        val candidates = release.assets.mapNotNull { asset ->
            if (!DriverCatalog.isDriverAsset(asset.name) || needsReview.containsMatchIn(asset.name)) return@mapNotNull null
            val saved = byUrl[asset.downloadUrl].orEmpty()
            if (requiresReview(asset, saved, null)) return@mapNotNull null
            if (saved.any { it.asset.archiveKey == asset.archiveKey && it.verdict == DriverVerdict.ISSUES }) return@mapNotNull null
            val advice = DeviceAdvisor.advice(release, asset, profile)
            val match = if (advice.match == Match.UNKNOWN && release.sourceRepo == "MrPurple666/purple-turnip" &&
                release.originalAssetCount == 1 && release.assets.size == 1 &&
                purpleSupport.find(release.notes)?.groupValues?.get(1)?.contains("A${profile.adrenoGeneration}XX", true) == true
            ) Match.UNIVERSAL else advice.match
            val rank = when (match) {
                Match.EXACT -> 3
                Match.FAMILY -> 2
                Match.UNIVERSAL -> 1
                else -> return@mapNotNull null
            }
            val reason = when (match) {
                Match.EXACT -> "This build lists your ${profile.label}. Test it with one game first."
                Match.FAMILY -> "Made for the Adreno ${profile.adrenoGeneration}00 series, which includes your graphics chip. Try it with one game first."
                else -> "One file for several graphics chips. It may work on your ${profile.label}. Try it with one game first."
            }
            Candidate(SimplePick(release, asset, reason), rank)
        }
        val best = candidates.maxOfOrNull { it.rank } ?: return null
        val matches = candidates.filter { it.rank == best }
        // Match the Balanced convention in DriverUpdateWorker. Leave other ties to Advanced.
        return matches.singleOrNull() ?: matches.singleOrNull { it.pick.asset.name.contains("-b_", true) }
    }
}
