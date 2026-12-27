package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class CreatorExpansionTest {
    private val rp6 = DeviceProfile("Adreno 740", 7)
    private val a830 = DeviceProfile("Adreno 830", 8)
    private val additions = listOf("AlexSanz0902/turnip-sd865-z", "Balemuni/Balemunis-Aurora", "Alliance-Sky/turnip-peanuts-native")
    private fun release(repo: String, vararg names: String) =
        DriverRelease(repo, "Project", "v0.5.0", "Unified A740", "", "", false,
            names.mapIndexed { i, name -> DriverAsset(i.toLong(), name, "", 100, 0) })

    @Test fun sourcesAreOptInAndNeverAutomaticEvenWithFamiliarGpuNames() {
        for (repo in additions) {
            assertEquals(1, DriverCatalog.extra.count { it.repo == repo })
            assertFalse(repo in DriverCatalog.defaultRepos(null))
            assertFalse(DriverCatalog.recommended(rp6).any { it.repo == repo })
            val rows = listOf(release(repo.lowercase(), "Turnip-A740.zip", "Unified.zip", "driver_A7xx.zip"))
            assertTrue(DeviceAdvisor.eligible(rows, rp6, true, false, false, unattended = true).isEmpty())
            assertNull(SimpleAdvice.recommend(listOf(release(repo, "Turnip-A740.zip")), DriverCatalog.curated, rp6))
        }
    }

    @Test fun peanutsFamiliesStaySeparateAndOnlyTheirArchivesAppear() {
        val family = "Turnip_A6xx_A7xx_P1-Fix.zip"
        val gen8 = "Turnip_A8xx_P1-Fix.zip"
        val rows = listOf(release(additions[2], family, gen8, "sources.zip", "Turnip-linux-A7xx.zip"))
        for ((device, file) in listOf(rp6 to family, a830 to gen8)) {
            val row = DeviceAdvisor.eligible(rows, device, true, true, false).single()
            assertEquals(file, row.assets.single().name)
            assertEquals(DeviceAdvisor.Match.EXPERIMENTAL, DeviceAdvisor.match(row, row.assets.single(), device))
        }
    }

    @Test fun apexUltimateIsNotAUniversalDriver() {
        val special = "Balemuni_Apex_v2_ULTIMATE_SD8Gen2.zip"
        val general = "Balemuni_Apex_v2_UNIVERSAL.zip"
        val rows = listOf(release(additions[1], special, general))
        val duo = DeviceProfile("Adreno 722", 7)
        assertEquals(general, DeviceAdvisor.eligible(rows, duo, true, true, false).single().assets.single().name)
        assertEquals(2, DeviceAdvisor.eligible(rows, rp6, true, true, false).single().assets.size)
        assertTrue(DeviceAdvisor.eligible(rows, rp6, true, true, false, unattended = true).isEmpty())
    }

    @Test fun olderSpecialistBuildsRemainBrowsableWithoutSuggestingADifferentGpu() {
        val rp5 = DeviceProfile("Adreno 650", 6)
        val duo = DeviceProfile("Adreno 722", 7)
        val old = listOf(
            release(additions[0], "Turnip-Z-v1.2-Final-Mesa-26.3.0.zip").copy(tag = "1,2"),
            release(additions[0], "Turnip-SD865-26.3.0-Z.zip").copy(tag = "release"),
        )
        val previous = release(additions[1], "Balemuni.s_turnip_mesa26.1.6.zip").copy(tag = "Turnip")
        assertEquals(2, DeviceAdvisor.eligible(old, rp5, true, true, false).size)
        assertEquals(3, DeviceAdvisor.eligible(old + previous, rp6, true, false, false).size)
        assertTrue(DeviceAdvisor.eligible(old, rp6, true, true, false).isEmpty())
        assertFalse(DeviceAdvisor.isRecommended(release(additions[0], "TurnipZ-0.5.0.zip"), duo))
        assertTrue(DeviceAdvisor.eligible(old + previous, rp5, true, false, false, unattended = true).isEmpty())
    }

    @Test fun turnipZDoesNotPromise740OnOlderBuildsOr8xxSupport() {
        val older = release(additions[0], "TurnipZ-0.4.0.zip").copy(tag = "v0.4.0")
        val current = release(additions[0], "TurnipZ-0.5.0.zip")
        assertEquals(DeviceAdvisor.Match.MISMATCH, DeviceAdvisor.match(older, older.assets.single(), rp6))
        assertEquals(DeviceAdvisor.Match.EXPERIMENTAL, DeviceAdvisor.match(current, current.assets.single(), rp6))
        assertFalse(DeviceAdvisor.isRecommended(current, a830))
        assertTrue(DeviceAdvisor.eligible(listOf(current), rp6, true, true, true, unattended = true).isEmpty())
    }
}
