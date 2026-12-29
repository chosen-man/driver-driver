package com.ubercharged.driverdriver

import com.ubercharged.driverdriver.DeviceAdvisor.Match
import org.junit.Assert.*
import org.junit.Test

class DeviceAdviceTest {
    private val rp6 = DeviceProfile("Adreno 740", 7)
    private val duo = DeviceProfile("Adreno 722", 7)
    private val gen8 = DeviceProfile("Adreno 830", 8)
    private fun file(name: String) = DriverAsset(1L, name, "https://github.com/one/r/releases/download/v1/$name", 2, 0)
    private fun release(vararg names: String) =
        DriverRelease("one/r", "One", "v1", "Turnip", "", "", false, names.map(::file))
    private fun match(name: String, profile: DeviceProfile = rp6) =
        DeviceAdvisor.match(release(name), file(name), profile)

    @Test fun exactIsStricterThanFamily() {
        assertEquals(Match.EXACT, match("turnip_A740.zip"))
        assertEquals(Match.EXACT, match("Turnip-Adreno-722.zip", duo))
        assertEquals(Match.MISMATCH, match("turnip_A722.zip"))
        assertEquals(Match.MISMATCH, match("turnip_A740.zip", duo))
        assertEquals(Match.FAMILY, match("turnip-7xx.zip"))
        assertEquals(Match.FAMILY, match("Turnip_Gen8_V41.zip", gen8))
        assertEquals(Match.MISMATCH, match("Turnip_Gen8_V41.zip"))
        assertEquals(Match.UNKNOWN, match("turnip_v740.zip"))
        assertEquals(Match.UNKNOWN, match("mesa740.zip"))
        assertEquals(Match.UNKNOWN, match("A7400.zip"))
        assertEquals(Match.MISMATCH, match("A7xx_A722.zip"))
    }

    @Test fun mixedReleaseTakesEvidenceFromFileAndPreservesItAfterFiltering() {
        val mixed = release("Turnip_Gen8_V41.zip", "Turnip_v27.0.0-R4-Unified.zip", "base.zip", "OneUI.zip")
            .copy(title = "Turnip Gen8 V41 / Turnip v27.0.0-R4")
        assertEquals(listOf(Match.MISMATCH, Match.UNIVERSAL, Match.UNKNOWN, Match.EXPERIMENTAL),
            mixed.assets.map { DeviceAdvisor.match(mixed, it, rp6) })
        val onlyBase = DeviceAdvisor.eligible(listOf(mixed), rp6, true, true, true, filter = Match.UNKNOWN).single()
        val advice = DeviceAdvisor.advice(onlyBase, onlyBase.assets.single(), rp6)
        assertEquals(Match.UNKNOWN, advice.match)
        assertEquals(R.string.several_files, advice.reason.id)
        assertTrue(DeviceAdvisor.eligible(listOf(onlyBase), gen8, true, true, true, unattended = true).isEmpty())
    }

    @Test fun exactFilterRunsBeforeMostRecentAndNeverEnablesUnsafeAutomaticDownloads() {
        val newest = release("android_A7xx.zip")
        val older = release("android_A740.zip").copy(tag = "v0")
        assertEquals(listOf(older), DeviceAdvisor.eligible(listOf(newest, older), rp6, true, true, true, filter = Match.EXACT))
        val candidates = release("A740-test.zip", "A740-beta.zip", "A740-Linux.zip", "A722.zip", "Turnip.zip")
        assertTrue(DeviceAdvisor.eligible(listOf(candidates), rp6, false, false, false, unattended = true).isEmpty())
        assertEquals(Match.UNKNOWN, match("A740.zip", DeviceAdvisor.withOverride(rp6, 7)))
        assertEquals(Match.UNKNOWN, match("Axxx.zip", DeviceProfile("Unknown", null)))
    }

    @Test fun creatorRulesRemainConservative() {
        val experimental = release("A7xx.zip").copy(sourceRepo = "whitebelyash/AdrenoToolsDrivers")
        assertTrue(DeviceAdvisor.eligible(listOf(experimental), rp6, true, true, true, unattended = true).isEmpty())
        val oneUi = release("8g2-OneUI.zip").copy(sourceRepo = DriverCatalog.BANNER)
        assertEquals(Match.EXPERIMENTAL, DeviceAdvisor.match(oneUi, oneUi.assets.single(), rp6))
        val duoOnly = release("Turnip-Duo.zip").copy(sourceRepo = DriverCatalog.DUO)
        assertEquals(Match.EXACT, DeviceAdvisor.match(duoOnly, duoOnly.assets.single(), duo))
        assertEquals(Match.MISMATCH, DeviceAdvisor.match(duoOnly, duoOnly.assets.single(), rp6))
        assertTrue(DeviceAdvisor.eligible(listOf(duoOnly), gen8, true, true, false).isEmpty())
        assertEquals(Match.EXPERIMENTAL, DeviceAdvisor.match(duoOnly, file("Turnip-Duo-exp.zip"), duo))
        val faux = release("A8xx.zip").copy(sourceRepo = DriverCatalog.FAUX)
        assertEquals(Match.MISMATCH, DeviceAdvisor.match(faux, faux.assets.single(), rp6))
    }

    @Test fun quickMatchesKeepOnlyNamedTargetsWithinTheCurrentResults() {
        val mixed = release("turnip-A740.zip", "turnip-A722.zip", "driver.zip", "turnip-gen7-preview.zip")
        val unified = release("turnip-unified.zip", "A7XX.zip").copy(tag = "v0")
        val list = DeviceAdvisor.gpuMatches(listOf(mixed, unified, release("not-sure.zip")), rp6)
        assertEquals(listOf("turnip-A740.zip", "turnip-unified.zip", "A7XX.zip"), list.flatMap { it.assets }.map { it.name })
        assertEquals(4, list.first().originalAssetCount)
        assertTrue(DeviceAdvisor.gpuMatches(listOf(mixed), DeviceProfile("GPU unknown", null)).isEmpty())
        assertTrue(DeviceAdvisor.gpuMatches(listOf(unified), DeviceProfile("Mali-G78", null)).isEmpty())
    }

    @Test fun searchAndQuickMatchesOnlyUseTheVisibleReleaseFromEachSource() {
        val mixed = release("Unclear.zip", "Turnip-A722.zip").copy(tag = "v2")
        val older = release("Turnip-A740.zip", "Turnip-A722.zip")
        val next = release("Turnip_Unified.zip").copy(sourceRepo = "two/r", title = "Universal")
        val index = DeviceAdvisor.Catalog(listOf(mixed, older, next), rp6, sdk = 35)
        val newest = index.select(stable = true, recommended = true, latest = true)
        assertEquals(listOf("v2", "v1"), newest.releases.map { it.tag })
        assertEquals(listOf(next), newest.matches)
        val search = index.select(true, true, true, query = "740")
        assertEquals("Turnip-A740.zip", search.matches.single().assets.single().name)
        assertEquals(2, search.matches.single().originalAssetCount)
        assertEquals(search.releases, search.matches)
        assertEquals(search, index.select(true, true, true, filter = Match.EXACT))
        assertTrue(index.select(true, false, false, filter = Match.MISMATCH).matches.isEmpty())
    }
}
