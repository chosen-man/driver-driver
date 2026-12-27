package com.ubercharged.driverdriver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DroidDeckTest {
    private val rp6 = DeviceProfile("Adreno 740", 7)
    private val archived = "WinNative-Emu/Drivers"
    private val emulator = DriverAsset(1, "DD-Turnip-Emu-v1.9.0.zip", "", 2_727_825, 0)
    private val bundle = DriverAsset(2, "DD-Turnip-v1.9.0.zip", "", 6_020_136, 0)
    private val release = DriverRelease(
        "droid-deck/drivers", "DroidDeck", "DD-Turnip-v1.9.0", "DD-Turnip v1.9.0",
        "", "", false, listOf(bundle, emulator)
    )

    @Test fun optInSourcePreservesExistingWinNativeDefaultsOnlyOnUpgrade() {
        val fresh = DriverCatalog.defaultRepos(null)
        assertFalse(archived in fresh)
        assertFalse(DriverCatalog.DROID in fresh)
        assertEquals(fresh, DriverCatalog.defaultRepos(DriverCatalog.curated.map { it.repo }.toSet()))
        assertEquals(fresh + archived, DriverCatalog.defaultRepos(setOf(archived)))
        assertTrue(DriverCatalog.extra.any { it.repo == "Droid-Deck/Drivers" })
        assertTrue(DriverCatalog.curated.any { it.repo == archived })
        assertFalse(DriverCatalog.recommended(rp6).any { it.repo in setOf(archived, DriverCatalog.DROID) })
    }

    @Test fun mixedBundleNeverAppearsEvenWithoutGpuFiltering() {
        for (profile in listOf(rp6, DeviceProfile("Unknown", null))) {
            assertEquals(DeviceAdvisor.Match.OTHER, DeviceAdvisor.match(release, bundle, profile))
            val shown = DeviceAdvisor.eligible(listOf(release), profile, true, false, false)
            assertEquals(listOf(emulator), shown.single().assets)
        }
    }

    @Test fun androidZipIsManualEvenWhenTheReleaseTitleSuggestsAGpuMatch() {
        val source = release.copy(sourceRepo = DriverCatalog.DROID, title = "Unified A740", assets = listOf(emulator))
        assertEquals(DeviceAdvisor.Match.UNKNOWN, DeviceAdvisor.match(source, emulator, rp6))
        assertTrue(DeviceAdvisor.eligible(listOf(source), rp6, true, true, true, unattended = true).isEmpty())
        val unknown = emulator.copy(name = "DD-Turnip-Emu-v2.0.0-bundle.zip")
        assertEquals(DeviceAdvisor.Match.OTHER, DeviceAdvisor.match(source, unknown, rp6))
    }
}
