package com.ubercharged.driverdriver

import com.ubercharged.driverdriver.DeviceAdvisor.Match

internal fun DriverAsset.repository(): String? = runCatching {
    if (DroidDeckFeed.tagFor(this) != null) return DriverCatalog.DROID
    val url = java.net.URI(downloadUrl)
    val repo = url.path.removePrefix("/").substringBefore("/releases/download/")
    repo.takeIf { url.scheme == "https" && url.host == "github.com" && url.userInfo == null &&
        url.port == -1 && url.query == null && url.fragment == null && url.normalize() == url &&
        DriverCatalog.isValidRepo(repo) && url.path.startsWith("/$repo/releases/download/") &&
        url.path.substringAfter("/releases/download/").split('/').let { it.size >= 2 && it.none { part ->
            part.isBlank() || part == "." || part == ".." || '\\' in part
        } }
    }
}.getOrNull()

internal fun DriverAsset.publishedChecksumLabel(): String? {
    if (sha256 == null) return null
    return when (repository()) {
        DriverCatalog.DROID -> "SHA-256 · GitLab"
        null -> "SHA-256"
        else -> "SHA-256 · GitHub"
    }
}

internal data class ArchiveReview(
    val match: DeviceAdvisor.Advice,
    val repo: String?,
    val blocked: UiMessage?,
    val reasons: List<UiMessage>,
    val checksum: UiMessage,
) {
    val needsReview get() = blocked != null || reasons.isNotEmpty()
    @get:androidx.annotation.StringRes
    val action get() = when {
        blocked != null -> R.string.requirements
        needsReview -> R.string.review
        else -> R.string.download
    }
}

internal data class ArchiveRequest(
    val entry: SavedDriver,
    val release: DriverRelease?,
    val force: Boolean,
    val fromGame: Boolean = false,
    val guided: Boolean = false,
)

internal fun reviewArchive(
    request: ArchiveRequest, profile: DeviceProfile, detected: DeviceProfile,
    sdk: Int, hasArm64: Boolean, stale: Boolean, changed: Boolean,
): ArchiveReview {
    val target = if (request.guided) detected else profile
    val entry = request.entry
    val asset = entry.asset
    val repo = asset.repository()
    val release = request.release
    val curated = DriverCatalog.curated.any { it.repo.equals(repo, true) }
    val advice = if (release != null) DeviceAdvisor.advice(release, asset, target)
        else DeviceAdvisor.Advice(Match.UNKNOWN, msg(R.string.archived_release))
    val spec = repo?.let { DownloadPolicy.requirement(it, asset.name) }
    val blocked = when {
        repo == null || release != null && !repo.equals(release.sourceRepo, true) ->
            msg(R.string.source_mismatch)
        DriverCatalog.retired(repo) -> msg(R.string.archived_summary)
        !DownloadPolicy.validDigest(asset) -> msg(R.string.checksum_changed)
        advice.match == Match.OTHER -> advice.reason
        spec != null && !spec.met(sdk, hasArm64) -> msg(R.string.requires_spec, msg(spec.description))
        else -> null
    }
    val reasons = buildList {
        if (target != detected) add(msg(R.string.manual_family_warning, detected))
        if (advice.match == Match.MISMATCH) add(msg(R.string.different_gpu_warning))
        if (advice.match == Match.UNKNOWN || advice.match == Match.EXPERIMENTAL) add(advice.reason)
        if (release?.prerelease == true) add(msg(R.string.prerelease_warning))
        if (!curated) add(msg(R.string.custom_warning))
        if (request.fromGame) add(msg(R.string.reported_file))
        if (changed) add(msg(R.string.saved_link_changed))
        if (entry.verdict == DriverVerdict.ISSUES) add(msg(R.string.logged_issue))
        if (stale && release != null) add(msg(R.string.stale_results))
        if (request.force && entry.documentUri != null) add(msg(R.string.copy_stays))
        if (entry.fromBackup) add(msg(R.string.backup_warning))
        if (asset.sha256 == null && !entry.fromBackup) add(msg(R.string.checksum_absent))
    }
    val checksum = when {
        entry.fromBackup -> msg(R.string.backup_only)
        asset.sha256 == null -> msg(R.string.local_checksum)
        else -> msg(R.string.github_checksum)
    }
    return ArchiveReview(advice, repo, blocked, reasons.distinct(), checksum)
}
