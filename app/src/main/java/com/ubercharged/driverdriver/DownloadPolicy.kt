package com.ubercharged.driverdriver

/**
 * Browsing is intentionally broader than a suggestion or unattended download.
 * Evaluate the release and the selected file, never a sibling's filename.
 */
internal object DownloadPolicy {
    const val PURPLE = "MrPurple666/purple-turnip"
    private val manual = Regex(
        """(?i)(?<![a-z])(?:dev(?:elopment)?|debug|preview|pre|early[ _-]?access|rc|canary|snapshot|wip|""" +
            """linux|wayland|windows|winlator|steam|glibc|magisk|kernelsu|ksu|root|source|src|symbols|""" +
            """recovery|module|exp|experimental|test|testing|alpha|beta|nightly|oneui)(?![a-z])"""
    )

    fun needsReview(release: DriverRelease, asset: DriverAsset): Boolean =
        release.prerelease || !DriverCatalog.isDriverAsset(asset.name) ||
            manual.containsMatchIn(release.title) || manual.containsMatchIn(release.tag) ||
            manual.containsMatchIn(asset.name)

    // These are minimums for the published archive formats, not a hardware guarantee.
    internal enum class Requirement(val api: Int, @androidx.annotation.StringRes val description: Int, val arm64: Boolean = false) {
        PURPLE_TURNIP(30, R.string.android_11),
        PAN_ADRENOTOOLS(29, R.string.android_arm_tools, true),
        PAN_ADPKG(35, R.string.android_arm_launcher, true);

        fun met(sdk: Int, hasArm64: Boolean) = sdk >= api && (!arm64 || hasArm64)
    }

    fun requirement(repo: String, filename: String): Requirement? = when {
        repo.equals(PURPLE, true) -> Requirement.PURPLE_TURNIP
        !repo.equals(DriverCatalog.PANVK, true) -> null
        filename.endsWith(".adpkg.zip", true) -> Requirement.PAN_ADPKG
        filename.endsWith("-adrenotools.zip", true) -> Requirement.PAN_ADRENOTOOLS
        else -> null
    }

    fun supportsAndroid(release: DriverRelease, sdk: Int): Boolean =
        !release.sourceRepo.equals(PURPLE, true) || sdk >= Requirement.PURPLE_TURNIP.api

    fun skipSaved(asset: DriverAsset, previous: SavedDriver?, markers: Set<String>): Boolean =
        asset.archiveKey in markers || asset.downloadUrl in markers || previous?.pinned == true ||
            previous?.relinked == true || previous?.removedByUser == true || previous?.documentUri != null

    private val digest = Regex("[a-fA-F0-9]{64}")
    internal fun validDigest(asset: DriverAsset) = validDigest(asset.sha256)
    internal fun validDigest(value: String?) = value == null || digest.matches(value)

    fun automatic(release: DriverRelease, asset: DriverAsset, match: DeviceAdvisor.Match, sdk: Int): Boolean {
        if (match != DeviceAdvisor.Match.EXACT && match != DeviceAdvisor.Match.FAMILY &&
            match != DeviceAdvisor.Match.UNIVERSAL) return false
        if (DriverCatalog.retired(release.sourceRepo)) return false
        if (release.sourceRepo.equals(DriverCatalog.BANNER, true) || DriverCatalog.isManual(release.sourceRepo)) return false
        if (release.sourceRepo.equals(PURPLE, true) && !DeviceAdvisor.hasPackageTarget(release, asset)) return false
        if (!release.sourceRepo.equals(asset.repository(), true) || !validDigest(asset)) return false
        if (DriverCatalog.curated.none { it.repo.equals(release.sourceRepo, true) }) {
            // Custom sources default to notifications. Even with explicit approval, require a published
            // fingerprint and a clear indication that the package targets Android.
            val label = asset.name + " " + release.title
            if (asset.sha256 == null || !label.contains("android", true) && !label.contains("adrenotools", true)) return false
        }
        return supportsAndroid(release, sdk) && !needsReview(release, asset)
    }
}
