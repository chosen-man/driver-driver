package com.ubercharged.driverdriver

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DriverCatalogTest {
    @Test fun acceptsExpectedDriverArchives() {
        assertTrue(DriverCatalog.isDriverAsset("Turnip_v26.3.0_R3.zip"))
        assertTrue(DriverCatalog.isDriverAsset("driver.adpkg"))
        assertTrue(DriverCatalog.isDriverAsset("driver.adpkg.zip"))
        assertFalse(DriverCatalog.isDriverAsset("source.tar.gz"))
        assertFalse(DriverCatalog.isDriverAsset("release.apk"))
    }

    @Test fun validatesGitHubRepositoryNames() {
        assertTrue(DriverCatalog.isValidRepo("K11MCH1/AdrenoToolsDrivers"))
        assertFalse(DriverCatalog.isValidRepo("just-a-name"))
        assertFalse(DriverCatalog.isValidRepo("owner/repo/extra"))
    }

    @Test fun sanitizesDocumentNames() {
        assertEquals("Turnip_v26_R3.zip", DriverCatalog.safeFileName("Turnip:v26/R3.zip"))
    }

    @Test fun starterCatalogIncludesMrPurpleAndMesa() {
        assertTrue(DriverCatalog.curated.any { it.repo == "MrPurple666/purple-turnip" })
        assertTrue(DriverCatalog.curated.any { it.repo == "nihui/mesa-turnip-android-driver" })
    }

    @Test fun catalogRequestsOnlyEnabledSources() {
        val sources = listOf(
            DriverSource("creator/one", "One", "", enabled = true),
            DriverSource("creator/two", "Two", "", enabled = false),
        )
        assertEquals(listOf("creator/one"), DriverCatalog.enabledSources(sources).map { it.repo })
    }

    @Test fun recommendationsRespectExplicitGpuGeneration() {
        val a8Only = DriverRelease(
            sourceRepo = "creator/drivers",
            sourceName = "Creator",
            tag = "a8xx",
            title = "Turnip A8XX",
            publishedAt = "",
            htmlUrl = "",
            prerelease = false,
            assets = listOf(DriverAsset(1, "turnip_a8xx.zip", "https://example.test/a8.zip", 1, 0)),
        )
        assertFalse(DeviceAdvisor.isRecommended(a8Only, DeviceProfile("Adreno 740", 7)))
        assertTrue(DeviceAdvisor.isRecommended(a8Only.copy(title = "Unified A7XX A8XX", assets = listOf(a8Only.assets.first().copy(name = "unified.zip"))), DeviceProfile("Adreno 740", 7)))
    }

    @Test fun gpuOverrideReplacesDetectedGeneration() {
        assertEquals(
            DeviceProfile("Adreno 8xx (manual)", 8),
            DeviceAdvisor.withOverride(DeviceProfile("Adreno 740", 7), 8),
        )
        assertEquals(
            DeviceProfile("Unknown", null),
            DeviceAdvisor.withOverride(DeviceProfile("Unknown", null), 5),
        )
    }

    @Test fun documentNamesCannotContainControlCharactersOrPathMarkers() {
        for (bad in listOf("..", ".", " ", "driver\nname.zip", "file\u202Eexe.zip", "image\u0000.zip")) {
            val clean = DriverCatalog.safeFileName(bad)
            assertFalse(clean.isBlank() || clean == "." || clean == "..")
            assertFalse(clean.any { it.isISOControl() || it == '\u202E' })
        }
    }

    @Test fun multiBytePackageNamesFitEvenOnRepeatDownloads() {
        val name = "测试".repeat(70) + "🚀".repeat(9) + ".adpkg.zip"
        val file = DriverAsset(Long.MAX_VALUE, name, "", 23, 1)
        var attempts = 0
        val saved = availableArchiveName(file) { ++attempts <= 3 }
        assertTrue(saved.endsWith(".adpkg.zip"))
        assertFalse(saved.contains('�'))
        assertTrue(saved.toByteArray().size <= 255)
        assertEquals(saved, String(saved.toByteArray()))
        assertTrue(validArchiveName(saved, file))
        assertTrue(validArchiveName(name, file))
        assertFalse(validArchiveName(saved + ".bin", file))
    }
}
