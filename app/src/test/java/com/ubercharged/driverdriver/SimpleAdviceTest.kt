package com.ubercharged.driverdriver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SimpleAdviceTest {
    private val rp6 = DeviceProfile("Adreno 740", 7)
    private val duo = DeviceProfile("Adreno 722", 7)
    private val steven = "StevenMXZ/Adreno-Tools-Drivers"

    private fun release(vararg files: String, repo: String = steven, date: String = "2026-12-12") =
        DriverRelease(repo, repo.substringBefore('/'), "v1", "Turnip", date, "", false,
            files.mapIndexed { i, name ->
                DriverAsset(i + 1L, name, "https://github.com/$repo/releases/download/v1/$name", 100L, 0)
            })

    @Test fun exactModelTakesPriorityThenNewestOfEqualMatches() {
        val unified = release("Turnip-Unified.zip", date = "2026-12-15")
        val family = release("Turnip-A7xx.zip", date = "2026-12-14")
        val older = release("Turnip-A740-1.zip")
        val newer = release("Turnip-A740-2.zip", date = "2026-12-13")
        val choice = requireNotNull(SimpleAdvice.recommend(
            listOf(unified, older, family, newer), DriverCatalog.curated, rp6,
        ))
        assertEquals(newer.assets.single(), choice.asset)
        assertEquals(newer, choice.release)
        assertEquals(msg(R.string.simple_exact, DeviceProfile("Adreno 740", 7)), choice.reason)
        assertEquals(family, SimpleAdvice.recommend(listOf(unified, family), DriverCatalog.curated, rp6)?.release)
    }

    @Test fun unsupportedAndUnknownHardwareDoNotGetUnifiedPackages() {
        val unified = listOf(release("Turnip-Unified.zip"))
        val unknown = DeviceProfile("SM_unknown", null)
        val mali = DeviceProfile("Mali-G715", null)
        val old = DeviceProfile("Adreno 530", 5)
        assertEquals(SimpleAdvice.Hardware.UNKNOWN, SimpleAdvice.hardware(unknown))
        assertEquals(SimpleAdvice.Hardware.UNSUPPORTED, SimpleAdvice.hardware(mali))
        assertEquals(SimpleAdvice.Hardware.UNSUPPORTED, SimpleAdvice.hardware(old))
        for (device in listOf(unknown, mali, old)) {
            assertNull(SimpleAdvice.recommend(unified, DriverCatalog.curated, device))
        }
    }

    @Test fun specialPackagesAndPreviewBuildsNeverOutrankAnOrdinaryUnifiedDownload() {
        val special = listOf("Linux", "Wayland", "OneUI", "testing", "Magisk", "Dev", "Nightly", "source",
            "winlator", "glIBC", "beta2", "debug", "KernelSU", "preview", "experimental", "RC1")
        val ordinary = "Turnip_v27.0.0-R4-Unified.zip"
        val mixed = release(*special.map { "A740-$it.zip" }.toTypedArray(), "Turnip_Gen8_V41.zip", ordinary)
        val latest = release("A740.zip", date = "2026-12-20")
        val results = listOf(mixed, latest.copy(prerelease = true), latest.copy(tag = "v2.0-dev"),
            latest.copy(title = "Android and Linux"), latest.copy(title = "Early Access"), release("A740.apk"))
        assertEquals(ordinary, SimpleAdvice.recommend(results, DriverCatalog.curated, rp6)?.asset?.name)
        assertNull(SimpleAdvice.recommend(listOf(release("Turnip-A722.zip", "unclear.zip")), DriverCatalog.curated, rp6))
    }

    @Test fun rejectedOrReplacedFilesRequireExplicitReview() {
        val first = release("Turnip-A740.zip")
        val saved = SavedDriver(first.assets.single(), "StevenMXZ", "Turnip", "")
        val fallback = release("Turnip-Unified.adpkg")
        for (entry in listOf(saved.copy(verdict = DriverVerdict.ISSUES), saved.copy(asset = saved.asset.copy(id = 42)))) {
            assertEquals(fallback, SimpleAdvice.recommend(
                listOf(first, fallback), DriverCatalog.curated, rp6, listOf(entry),
            )?.release)
        }
        assertEquals(first, SimpleAdvice.recommend(
            listOf(first, fallback), DriverCatalog.curated, rp6, listOf(saved),
        )?.release)
    }

    @Test fun neverArbitrarilyChoosesBetweenEqualSiblingVariants() {
        val mixed = release("Turnip-p_A7xx.zip", "Turnip-b_A7xx.zip")
        assertEquals("Turnip-b_A7xx.zip", SimpleAdvice.recommend(listOf(mixed), DriverCatalog.curated, rp6)?.asset?.name)
        val unclear = release("Turnip-A740-x.zip", "Turnip-A740-y.zip", "Turnip-Unified.zip")
        assertNull(SimpleAdvice.recommend(listOf(unclear), DriverCatalog.curated, rp6))
    }

    @Test fun onlyEnabledCuratedGeneralPurposeSourcesAreConsidered() {
        val generic = release("Turnip-A740.zip")
        val custom = DriverSource("someone/custom", "Custom", "", custom = true)
        val sources = DriverCatalog.curated.map { if (it.repo == steven) it.copy(enabled = false) else it } + custom
        val ineligible = listOf(generic, generic.copy(sourceRepo = custom.repo),
            generic.copy(sourceRepo = "Droid-Deck/Drivers"), generic.copy(sourceRepo = "WinNative-Emu/Drivers"),
            generic.copy(sourceRepo = DriverCatalog.ARMS), generic.copy(sourceRepo = DriverCatalog.BANNER))
        assertNull(SimpleAdvice.recommend(ineligible, sources, rp6))
        assertNull(SimpleAdvice.recommend(listOf(generic), emptyList(), rp6))
    }

    @Test fun singlePurplePackageRequiresExplicitSupportAndAndroidVersion() {
        val purple = release("turnip_mrpurple_T31v2-toasted.adpkg.zip", repo = "MrPurple666/purple-turnip")
        val declared = purple.copy(notes = "• Turnip Driver Unified MrPurple\n• Unified: A6XX, A7XX, A8XX\n• Android 11+")
        assertNull(SimpleAdvice.recommend(listOf(purple), DriverCatalog.curated, rp6))
        assertNull(SimpleAdvice.recommend(listOf(declared), DriverCatalog.curated, rp6, sdk = 29))
        assertNull(SimpleAdvice.recommend(listOf(declared.copy(notes = "• Unified: A6XX, A8XX")), DriverCatalog.curated, rp6))
        assertEquals(declared, SimpleAdvice.recommend(listOf(declared), DriverCatalog.curated, rp6, sdk = 30)?.release)
    }

    @Test fun simpleInstallStepsRequireASuitableSavedAssetEvenIfDownloadedInAdvanced() {
        val release = release("Turnip-A740.zip", "Turnip-A722.zip")
        val saved = SavedDriver(release.assets[0], "StevenMXZ", "Turnip", release.htmlUrl)
        assertTrue(SimpleAdvice.canGuide(saved, listOf(release), rp6))
        assertTrue(!SimpleAdvice.canGuide(saved, listOf(release), duo))
        assertTrue(!SimpleAdvice.canGuide(saved, listOf(release), DeviceProfile("Unknown", null)))
        assertTrue(!SimpleAdvice.canGuide(saved.copy(asset = saved.asset.copy(id = 77)), listOf(release), rp6))
        assertTrue(!SimpleAdvice.canGuide(saved, listOf(release.copy(prerelease = true)), rp6))
        assertTrue(!SimpleAdvice.canGuide(saved.copy(verdict = DriverVerdict.ISSUES), listOf(release), rp6))
    }

    @Test fun duoGetsItsDedicatedBuildUnlessDisabled() {
        val dedicated = release("Turnip-Duo-v5.1.zip", repo = DriverCatalog.DUO)
        val family = release("Turnip.zip", repo = DriverCatalog.FAUX, date = "2026-12-24")
        val all = listOf(family, dedicated)
        val defaults = DriverCatalog.recommended(duo)
        assertEquals(dedicated, SimpleAdvice.recommend(all, defaults, duo)?.release)
        assertEquals(family, SimpleAdvice.recommend(all, defaults.filterNot { it.repo == DriverCatalog.DUO }, duo)?.release)
        assertNull(SimpleAdvice.recommend(listOf(dedicated), defaults, rp6))
    }

    @Test fun transientCatalogFailureCanResumeOnlyAnExistingSelectedArchive() {
        val source = release("Turnip-A740.zip")
        val asset = source.assets.single().copy(sha256 = "b".repeat(64))
        val cached = source.copy(assets = listOf(asset))
        val saved = SavedDriver(asset, "StevenMXZ", "Turnip", "", documentUri = "content://test/1")
        fun resume(
            selected: String? = asset.archiveKey, entry: SavedDriver = saved,
            health: FileCheck? = FileCheck.PRESENT, error: Problem = githubProblem(429),
            device: DeviceProfile = rp6, row: DriverRelease = cached,
            sources: List<DriverSource> = DriverCatalog.curated,
        ) = SimpleAdvice.forWalkthrough(listOf(row), sources, device, listOf(entry), mapOf(steven to error),
            selected, health)
        assertEquals(asset, resume()?.asset)
        assertEquals(asset, resume(error = githubProblem(403, reset = 1234567))?.asset)
        assertEquals(asset, resume(error = java.io.IOException().catalogProblem())?.asset)
        assertNull(resume(selected = null))
        assertNull(resume(selected = "other"))
        assertNull(resume(entry = saved.copy(documentUri = null)))
        assertNull(resume(entry = saved.copy(asset = asset.copy(id = 65))))
        assertNull(resume(entry = saved.copy(verdict = DriverVerdict.ISSUES)))
        assertNull(resume(entry = saved.copy(removedByUser = true)))
        assertNull(resume(entry = saved.copy(fromBackup = true)))
        for (bad in listOf(null, FileCheck.NO_HASH, FileCheck.CHANGED, FileCheck.MISSING, FileCheck.UNREADABLE, FileCheck.DISCONNECTED)) {
            assertNull(resume(health = bad))
        }
        assertNull(resume(device = duo))
        assertNull(resume(error = githubProblem(404)))
        assertNull(resume(row = cached.copy(prerelease = true)))
        assertNull(resume(row = cached.copy(assets = listOf(asset.copy(id = 2)))))
        assertNull(resume(sources = emptyList()))
        val oldFile = saved.copy(asset = asset.copy(sha256 = null))
        assertNull(resume(selected = oldFile.asset.archiveKey, entry = oldFile, row = source))
    }

    @Test fun blockedCreatorCannotProvideANewDownloadOrDisplaceAFreshMatch() {
        val blocked = release("Turnip-A740.zip")
        val current = release("Turnip-Unified.zip", repo = "K11MCH1/AdrenoToolsDrivers")
        val errors = mapOf(steven to githubProblem(429))
        val all = listOf(blocked, current)
        fun pick(key: String?) = SimpleAdvice.forWalkthrough(all, DriverCatalog.curated, rp6, emptyList(), errors,
            key, FileCheck.PRESENT)
        assertEquals(current, pick(null)?.release)
        assertNull(pick(blocked.assets.single().archiveKey))
        assertEquals(current, pick(current.assets.single().archiveKey)?.release)
    }
}
