package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class ArchiveReviewTest {
    private val gpu = DeviceProfile("Adreno 740", 7)
    private val repo = "K11MCH1/AdrenoToolsDrivers"
    private val name = "Turnip-A740.zip"
    private val file = DriverAsset(1, name, "https://github.com/$repo/releases/download/v1/$name", 123, 1, "e".repeat(64))
    private val row = DriverRelease(repo,"KIMCHI","v1","Turnip","", "",false, listOf(file))
    private fun report(
        asset: DriverAsset = file, release: DriverRelease? = row, profile: DeviceProfile = gpu,
        game: Boolean = false, stale: Boolean = false, changed: Boolean = false,
    ) = reviewArchive(ArchiveRequest(SavedDriver(asset, "owner", "title", ""), release, false, game),
        profile, gpu, 34, true, stale, changed)

    @Test fun normalDownloadWorksInOneStepButReviewIsRequiredForUncertainty() {
        assertFalse(report().needsReview)
        assertTrue(report(file.copy(sha256 = null)).needsReview)
        assertTrue(report(release = row.copy(prerelease = true)).needsReview)
        assertTrue(report(release = null).needsReview)
        assertTrue(report(profile = DeviceAdvisor.withOverride(gpu, 7)).needsReview)
        assertTrue(report(game = true).needsReview)
        assertTrue(report(stale = true).needsReview)
        assertTrue(report(changed = true).needsReview)
        val custom = "other/files"
        val review = report(file.copy(downloadUrl = file.downloadUrl.replace(repo, custom)), row.copy(sourceRepo = custom))
        assertTrue(review.needsReview)
        assertNull(review.blocked)
    }

    @Test fun deviceRequirementsAndSourceIdentityCannotBeOverridden() {
        assertNotNull(report(release = row.copy(sourceRepo = "another/project")).blocked)
        assertNull(file.copy(downloadUrl = file.downloadUrl.replace("github.com", "github.com.invalid")).repository())
        assertNull(file.copy(downloadUrl = file.downloadUrl.replace("v1/", "%2E%2E/")).repository())
        val pan = file.copy(name = "Mesa-PanVK-Android-v27.0.0-521d5e60aa.adpkg.zip",
            downloadUrl = file.downloadUrl.replace(repo, DriverCatalog.PANVK))
        val assessment = report(pan, row.copy(sourceRepo = DriverCatalog.PANVK), DeviceProfile("Mali-G715", null))
        assertNotNull(assessment.blocked)
        assertEquals(msg(R.string.requires_spec, msg(R.string.android_arm_launcher)), assessment.blocked)
        assertEquals(35, DownloadPolicy.Requirement.PAN_ADPKG.api)
    }

    @Test fun guidedReviewUsesDetectedModelEvenWhenTheCatalogHasAManualFilter() {
        val entry = SavedDriver(file, "owner", "title", "")
        val manual = DeviceAdvisor.withOverride(gpu, 8)
        val request = ArchiveRequest(entry, row, false)
        val review = reviewArchive(request.copy(guided = true), manual, gpu, 34, true, false, false)
        assertEquals(DeviceAdvisor.Match.EXACT, review.match.match)
        assertFalse(review.needsReview)
        assertTrue(reviewArchive(request, manual, gpu, 34, true, false, false).needsReview)
    }
}
