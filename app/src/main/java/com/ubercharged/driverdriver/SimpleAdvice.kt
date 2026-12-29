package com.ubercharged.driverdriver

import com.ubercharged.driverdriver.DeviceAdvisor.Match

internal data class SimplePick(val release: DriverRelease, val asset: DriverAsset, val reason: UiMessage)

/** A single suggestion for manual download. Never changes creator or background update settings. */
internal object SimpleAdvice {
    enum class Hardware { SUPPORTED, UNKNOWN, UNSUPPORTED }

    fun hardware(profile: DeviceProfile): Hardware = when (profile.adrenoGeneration) {
        in 6..8 -> Hardware.SUPPORTED
        null -> if (profile.otherGpu) Hardware.UNSUPPORTED else Hardware.UNKNOWN
        else -> Hardware.UNSUPPORTED
    }

    // Opt in only sources that publish emulator archives. A new catalog entry can target a
    // particular emulator or contain Android and Linux in the same ZIP.
    private val emulatorRepos = setOf(
        "K11MCH1/AdrenoToolsDrivers", "StevenMXZ/Adreno-Tools-Drivers", DownloadPolicy.PURPLE,
        DriverCatalog.DUO, DriverCatalog.FAUX,
    )

    private data class Candidate(val pick: SimplePick, val rank: Int)

    // My downloads also contains manual picks from Advanced and files restored from a backup.
    fun canGuide(saved: SavedDriver, releases: List<DriverRelease>, profile: DeviceProfile): Boolean {
        val release = releases.find { row -> row.assets.any { it.archiveKey == saved.asset.archiveKey } }
            ?: return false
        val pick = recommend(listOf(release), DriverCatalog.curated, profile, listOf(saved))
        return pick?.asset?.archiveKey == saved.asset.archiveKey
    }

    // A language change recreates the screen and can trigger a refresh. During a temporary
    // outage, only continue an existing selection backed by a usable file. InstallDialog
    // still verifies its bytes and package metadata before showing any import steps.
    fun forWalkthrough(
        releases: List<DriverRelease>, sources: List<DriverSource>, profile: DeviceProfile,
        library: List<SavedDriver>, errors: Map<String, Problem>, selected: String?, health: FileCheck?,
    ): SimplePick? {
        val eligible = if (selected == null) releases else releases.filter { row ->
            row.assets.any { it.archiveKey == selected }
        }
        val active = sources.filterNot { it.repo in errors }
        val fresh = recommend(eligible, active, profile, library)
        if (selected == null) return fresh
        if (fresh != null) return fresh.takeIf { it.asset.archiveKey == selected }
        if (!TourStep.canImport(health, false)) return null
        val file = library.firstOrNull { it.asset.archiveKey == selected } ?: return null
        if (file.documentUri == null || file.checksum == null || file.removedByUser || file.fromBackup) return null
        val unavailable = sources.filter { source ->
            val error = errors[source.repo] ?: return@filter false
            error.retryable || error.message.id == R.string.quota_reset || error.message.id == R.string.github_limit
        }
        return recommend(eligible, unavailable, profile, library)?.takeIf { it.asset.archiveKey == selected }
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
            .filter { DownloadPolicy.supportsAndroid(it, sdk) }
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
            if (DownloadPolicy.needsReview(release, asset)) return@mapNotNull null
            val saved = byUrl[asset.downloadUrl].orEmpty()
            if (requiresReview(asset, saved, null)) return@mapNotNull null
            val match = DeviceAdvisor.match(release, asset, profile)
            val rank = when (match) {
                Match.EXACT -> 3
                Match.FAMILY -> 2
                Match.UNIVERSAL -> 1
                else -> return@mapNotNull null
            }
            val reason = when (match) {
                Match.EXACT -> msg(R.string.simple_exact, profile)
                Match.FAMILY -> msg(R.string.simple_family, profile.adrenoGeneration)
                else -> msg(R.string.simple_unified, profile)
            }
            Candidate(SimplePick(release, asset, reason), rank)
        }
        val best = candidates.maxOfOrNull { it.rank } ?: return null
        val matches = candidates.filter { it.rank == best }
        // Match the Balanced convention in DriverUpdateWorker. Leave other ties to Advanced.
        return matches.singleOrNull() ?: matches.singleOrNull { it.pick.asset.name.contains("-b_", true) }
    }
}
