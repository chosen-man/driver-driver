package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class AndroidDevicesTest {
    private val mali = DeviceProfile("Mali-G715", null)
    private val gpu = DeviceProfile("Adreno 740", 7)
    private val panRepo = "zenithblue-oss/panvk-kbase-android"
    private fun release(repo: String, vararg names: String) =
        DriverRelease(repo, "Creator", "v1", "Android", "", "", false, names.mapIndexed { i, n ->
            DriverAsset(i.toLong()+1, n, "https://github.com/$repo/releases/download/v1/$n", 1024L, 0)
        })
    private val pan = release(panRepo, "Mesa-PanVK-Android-v27.0.0-521d5e60aa-adrenotools.zip",
        "Mesa-PanVK-Android-v27.0.0-521d5e60aa.adpkg.zip", "Mesa-PanVK-Android-v27.0.0-521d5e60aa-winlator.zip",
        "Mesa-PanVK-Android-v27.0.0-521d5e60aa-gamehub.zip", "Turnip-A740.zip", "sources.zip")
    private val turnip = release("K11MCH1/AdrenoToolsDrivers", "Turnip-Unified.zip")
    private fun shown(profile: DeviceProfile, recommended: Boolean = true, auto: Boolean = false) =
        DeviceAdvisor.eligible(listOf(pan, turnip), profile, true, recommended, false, unattended = auto, sdk = 35)

    @Test fun nonAdrenoDoesNotGetTurnipAsRecommended() {
        for (profile in listOf(mali, DeviceProfile("Immortalis-G720",null), DeviceProfile("PowerVR GE8320", null),
            DeviceProfile("Xclipse 940", null), DeviceProfile("Adreno 530", 5))) {
            assertFalse(shown(profile).any { it.sourceRepo == turnip.sourceRepo })
            assertTrue(shown(profile, recommended = false).any { it.sourceRepo == turnip.sourceRepo })
            assertTrue(shown(profile, recommended = false, auto = true).isEmpty())
        }
    }

    @Test fun maliSourceIsManualAndNeverAnAdrenoMatch() {
        assertTrue(DriverCatalog.isManual(panRepo))
        assertEquals(listOf(panRepo), DriverCatalog.recommended(mali).map { it.repo })
        assertFalse(DriverCatalog.recommended(gpu).any { it.repo == panRepo })
        assertEquals(listOf(turnip), shown(gpu))
        assertTrue(shown(mali, auto = true).isEmpty())
        assertTrue(shown(gpu, recommended = false, auto = true).none { it.sourceRepo == panRepo })
        assertNull(SimpleAdvice.recommend(listOf(pan), DriverCatalog.curated, mali, sdk = 35))
    }

    @Test fun onlyStandaloneFormatsAreListedForPanVk() {
        for (profile in listOf(mali, DeviceProfile("Immortalis-G720",null))) {
            val release = shown(profile).single()
            assertEquals(pan.assets.take(2),release.assets)
            assertTrue(release.assets.all { DeviceAdvisor.match(release, it, profile) == DeviceAdvisor.Match.EXPERIMENTAL })
        }
    }

    @Test fun manualFamilyCannotSilentlyTurnAKnownMaliIntoAdreno() {
        assertEquals(mali, DeviceAdvisor.withOverride(mali, 7))
        assertEquals(8, DeviceAdvisor.withOverride(DeviceProfile("Unknown", null), 8).adrenoGeneration)
    }

    @Test fun manualUserSourcesStayBrowsableWithoutCrossGpuAutoDownloads() {
        val custom = release("owner/files", "mali-g715.zip", "turnip-android-a740.zip")
        val rows = DeviceAdvisor.eligible(listOf(custom), mali, true, true, false)
        assertEquals(listOf(custom.assets.first()), rows.single().assets)
        assertEquals(DeviceAdvisor.Match.MISMATCH, DeviceAdvisor.match(custom, custom.assets.first(), gpu))
        assertTrue(DeviceAdvisor.eligible(listOf(custom), mali, true, false, false, unattended = true).isEmpty())
    }

    @Test fun rendererTakesPrecedenceOverBoardHintsAcrossBrands() {
        for (renderer in listOf("Adreno (TM) 740", "Adreno™ 740", "ANGLE (Qualcomm, Adreno 740, Vulkan)")) {
            assertEquals(gpu, Hardware.identify(renderer, "Q-7790", "anything"))
        }
        assertEquals(mali, Hardware.identify("Mali-G715 MC8", "SM8550", "kalama"))
        assertEquals("Immortalis-G720", Hardware.identify("Immortalis-G720 MC12", null, null).label)
        assertEquals(8, Hardware.identify("Adreno (TM) 830", null, null).adrenoGeneration)
        assertNull(Hardware.identify("Adreno 7400", null, "qcom").adrenoGeneration)
        assertEquals("Virtual GPU", Hardware.identify("Android Emulator OpenGL ES Translator (SwiftShader)", null, null).label)
    }

    @Test fun missingRendererFallsBackOnlyToRecognizedBoards() {
        assertEquals(gpu, Hardware.identify(null, "QCS8550", "qcom"))
        assertEquals(gpu, Hardware.identify(null, "SM8550-AB", null))
        assertEquals(DeviceProfile("Adreno 722", 7), Hardware.identify(null, "Q-7790", null))
        assertNull(Hardware.identify(null, "SM85500", "qcom").adrenoGeneration)
        assertNull(Hardware.identify(null, null, "unknown").adrenoGeneration)
        assertTrue(DriverCatalog.recommended(DeviceProfile("Mali",null)).isEmpty())
    }

    @Test fun panPackagesHaveDifferentAndroidRequirements() {
        fun visible(sdk: Int, recommended: Boolean = true) =
            DeviceAdvisor.eligible(listOf(pan), mali, true, recommended, false, sdk = sdk).flatMap { it.assets }
        assertTrue(visible(28).isEmpty())
        assertEquals(pan.assets.take(1), visible(29))
        assertEquals(pan.assets.take(1), visible(34))
        assertEquals(pan.assets.take(2), visible(35))
        assertEquals(pan.assets.take(2), visible(28, false))
    }

    @Test fun explicitModelWithTrademarkOrSeparatorsWinsOverSourceFallback() {
        val a722 = DeviceProfile("Adreno 722", 7)
        for (file in listOf("Turnip-Adreno(TM)740.zip", "Turnip-Adreno_740.zip",
            "Turnip-A740.zip", "Turnip-Adreno-740.zip")) {
            val conflict = release(DriverCatalog.DUO, file)
            assertTrue(file, DeviceAdvisor.eligible(listOf(conflict), a722, true, true, true).isEmpty())
        }
    }

    @Test fun panRequiresArm64EvenOnRecentAndroid() {
        assertTrue(DeviceAdvisor.eligible(listOf(pan), mali, true, true, false, sdk = 35, hasArm64 = false).isEmpty())
        assertFalse(DownloadPolicy.Requirement.PAN_ADPKG.met(34, true))
        assertTrue(DownloadPolicy.Requirement.PAN_ADRENOTOOLS.met(29, true))
    }

    @Test fun rawMesaLibraryRemainsOptionalAndOldFollowChoicesAreKept() {
        val repo = DriverCatalog.MESA_LIBRARY
        val row = release(repo, "mesa-turnip-android-26.3.3.zip")
        val before = DriverCatalog.curated.map { it.repo }.toSet() - DriverCatalog.PANVK
        assertTrue(repo in DriverCatalog.defaultRepos(before))
        assertFalse(repo in DriverCatalog.defaultRepos(null))
        assertFalse(DriverCatalog.recommended(gpu).any { it.repo == repo })
        assertEquals(R.string.raw_vulkan, DeviceAdvisor.advice(row, row.assets.first(), gpu).reason.id)
        assertTrue(DeviceAdvisor.eligible(listOf(row), gpu, true, true, true, unattended = true).isEmpty())
        assertEquals(listOf(row), DeviceAdvisor.eligible(listOf(row), gpu, true, true, true))
    }

    @Test fun onlyIdentifiedGraphicsHardwareGetsStarterSubscriptions() {
        for (label in listOf("GPU unknown", "Virtual GPU", "PowerVR GE8320", "Mali-T880", "Unrecognized renderer")) {
            assertTrue(label, DriverCatalog.initialRepos(DeviceProfile(label, null)).isEmpty())
        }
        assertFalse(DeviceProfile("Virtual GPU", null).canSelectFamily)
        assertTrue(DeviceProfile("GPU unknown", null).canSelectFamily)
        assertEquals(setOf(DriverCatalog.PANVK), DriverCatalog.initialRepos(DeviceProfile("Mali-G715", null)))
        assertEquals(DriverCatalog.defaultRepos(null), DriverCatalog.initialRepos(DeviceProfile("Adreno 740", 7)))
        assertTrue(DriverCatalog.DUO in DriverCatalog.initialRepos(DeviceProfile("Adreno 722", 7)))
    }
}
