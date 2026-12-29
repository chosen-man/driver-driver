package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class DownloadPolicyTest {
    private val rp6 = DeviceProfile("Adreno 740", 7)
    private val duo = DeviceProfile("Adreno 722", 7)
    private val repo = "K11MCH1/AdrenoToolsDrivers"
    private val purple = "MrPurple666/purple-turnip"
    private fun row(file: String, source: String = repo) = DriverRelease(
        source, "Creator", "v1", "Turnip", "2026-12-01", "https://github.com/$source/releases/tag/v1",
        false, listOf(DriverAsset(14L, file, "https://github.com/$source/releases/download/v1/$file", 100, 0))
    )

    private fun automatic(release: DriverRelease, device: DeviceProfile = rp6) =
        DeviceAdvisor.eligible(listOf(release), device, false, false, true, unattended = true)

    @Test fun explicitTargetsOverrideDuoAndFauxAssumptions() {
        val conflicts = listOf(row("Turnip-A740.zip", DriverCatalog.DUO),
            row("Turnip-A8xx.zip", DriverCatalog.DUO), row("Turnip-A740.zip", DriverCatalog.FAUX))
        for (release in conflicts) {
            assertEquals(DeviceAdvisor.Match.MISMATCH, DeviceAdvisor.match(release, release.assets.single(), duo))
            assertNull(SimpleAdvice.recommend(listOf(release), DriverCatalog.curated, duo))
            assertTrue(automatic(release, duo).isEmpty())
        }
    }

    @Test fun explicitModelCannotBePromotedByGenericPurpleNotes() {
        val release = row("Turnip-A730.zip", purple).copy(notes = "Unified: A7XX")
        assertNull(SimpleAdvice.recommend(listOf(release), DriverCatalog.curated,
            DeviceAdvisor.withOverride(rp6, 7), sdk = 33))
    }

    @Test fun titleAndTagAreCheckedForAutomaticDownloads() {
        val release = row("Turnip-A740.zip")
        for (unsafe in listOf(release.copy(title = "Turnip Preview"), release.copy(tag = "v2-rc1"),
            release.copy(title = "Android and Linux"), release.copy(tag = "development"))) {
            assertTrue(unsafe.title, automatic(unsafe).isEmpty())
        }
    }

    @Test fun sourceDebugRootAndPreviewFilesStayManual() {
        for (suffix in listOf("preview", "debug", "RC1", "Magisk", "root", "KernelSU", "src",
            "symbols", "source", "nightly", "beta2", "Winlator", "dev", "experimental", "canary")) {
            val release = row("Turnip-A740-$suffix.zip")
            assertTrue(suffix, automatic(release).isEmpty())
            assertNull(suffix, SimpleAdvice.recommend(listOf(release), DriverCatalog.curated, rp6))
        }
    }

    @Test fun browsingPrereleasesDoesNotConsentToBackgroundDownloads() {
        val preview = row("Turnip-A740.zip").copy(prerelease = true)
        assertTrue(automatic(preview).isEmpty())
        assertEquals(listOf(preview), DeviceAdvisor.eligible(listOf(preview), rp6, false, true, false))
    }

    @Test fun issueVerdictIsRetainedForAutomaticReviewEvenWhenFileIsMissing() {
        val asset = row("Turnip-A740.zip").assets.single()
        val prior = SavedDriver(asset, "Creator", "Turnip", "", verdict = DriverVerdict.ISSUES)
        assertTrue(requiresReview(asset, listOf(prior), null))
        assertFalse(requiresReview(asset.copy(id = 15, downloadUrl = "https://github.com/new"), listOf(prior), null))
    }

    @Test fun plainStableFilesStayEligible() {
        val file = row("Turnip-A740.zip")
        assertEquals(listOf(file), automatic(file))
        assertEquals(file, SimpleAdvice.recommend(listOf(file), DriverCatalog.curated, rp6)?.release)
        val dedicated = row("Turnip-Duo-v5.1.zip", DriverCatalog.DUO)
        assertEquals(listOf(dedicated), automatic(dedicated, duo))
    }

    @Test fun androidMinimumForPurpleAlsoAppliesToBackgroundUpdates() {
        val release = row("Turnip-A740.zip", purple)
        fun forSdk(sdk: Int) = DeviceAdvisor.eligible(listOf(release), rp6, true, true, true,
            unattended = true, sdk = sdk)
        assertTrue(forSdk(29).isEmpty())
        assertEquals(listOf(release), forSdk(30))
    }

    @Test fun unattendedChoicesRequireTheSameRepositoryAndCustomFilesNeedPublishedChecksums() {
        val base = row("turnip-android-a740.zip")
        val custom = row("turnip-android-a740.zip", "other/files")
        assertTrue(automatic(base.copy(assets = custom.assets)).isEmpty())
        assertTrue(automatic(custom).isEmpty())
        val valid = custom.copy(assets = listOf(custom.assets.single().copy(sha256 = "a".repeat(64))))
        assertEquals(listOf(valid), automatic(valid))
        val malformed = base.copy(assets = listOf(base.assets.single().copy(sha256 = "invalid")))
        assertTrue(automatic(malformed).isEmpty())
        assertEquals(listOf(custom), DeviceAdvisor.eligible(listOf(custom), rp6, true, true, false))
    }

    @Test fun gpuShortcutDoesNotOfferAKnownUnsupportedAndroidVersionEvenWithAllFilesShown() {
        val release = row("turnip-android-a740.zip", purple)
        val shown = DeviceAdvisor.eligible(listOf(release), rp6, true, false, false, sdk = 29)
        assertEquals(listOf(release), shown)
        assertTrue(DeviceAdvisor.gpuMatches(shown, rp6, sdk = 29).isEmpty())
        assertEquals(shown, DeviceAdvisor.gpuMatches(shown, rp6, sdk = 30))
    }

    @Test fun oneCreatorDeclarationIsSharedByBothModesButNeverTriggersAutomaticDownloads() {
        val release = row("turnip_mrpurple.adpkg.zip", purple).copy(notes = "• Unified: A6XX, A7XX, A8XX\r\n• Android 11+")
        fun matches(r: DriverRelease, sdk: Int = 33) = DeviceAdvisor.gpuMatches(listOf(r), rp6, sdk)
        assertEquals(listOf(release), matches(release))
        assertTrue(matches(release, 29).isEmpty())
        assertTrue(DeviceAdvisor.eligible(listOf(release), rp6, true, false, false, unattended = true, sdk = 33).isEmpty())
        for (uncertain in listOf(release.copy(notes = "Fixed Unified: A7XX"),
            release.copy(notes = "Unified: A6XX, A8XX"), release.copy(originalAssetCount = 2),
            release.copy(notes = "Unified: A7XX\nUnified: A8XX"), release.copy(title = "Adreno A8xx"),
            release.copy(sourceRepo = repo))) {
            assertTrue(uncertain.toString(), matches(uncertain).isEmpty())
            assertNull(SimpleAdvice.recommend(listOf(uncertain), DriverCatalog.curated, rp6, sdk = 33))
        }
    }
}
