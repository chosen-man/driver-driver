package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class PatchNineTest {
    private val duo=DeviceProfile("Adreno 722",7)
    private val rp6=DeviceProfile("Adreno 740",7)
    private val asset=DriverAsset(123,"Turnip-Duo-v5.1.zip","",1024,0)
    private fun release(repo:String,name:String=asset.name) =
        DriverRelease(repo,"","","","","",false,listOf(asset.copy(name=name)))

    @Test fun duoRecommendations() {
        assertEquals(listOf(DriverCatalog.DUO,DriverCatalog.VAUZI,DriverCatalog.FAUX),
            DriverCatalog.recommended(duo).map { it.repo })
        assertFalse(DriverCatalog.recommended(rp6).any { it.repo==DriverCatalog.DUO })
        assertTrue(DriverCatalog.recommended(DeviceProfile("Mali",null)).isEmpty())
    }

    @Test fun exactModelBeforeFamily() {
        val r=release(DriverCatalog.DUO)
        assertTrue(DeviceAdvisor.isRecommended(r,duo))
        assertFalse(DeviceAdvisor.isRecommended(r,rp6))
        assertTrue(DeviceAdvisor.eligible(listOf(r),rp6,true,false,true,unattended=true).isEmpty())
    }

    @Test fun manualReviewForMixedVariants() {
        val sample=listOf(release(DriverCatalog.BANNER,"Turnip-v27-710-720-Test.zip"),
            release(DriverCatalog.VAUZI,"Turnip-710-720-722-v4.8-sw.zip"),
            release(DriverCatalog.ARMS,"turnip-axfl3-010-android.zip"),
            release(DriverCatalog.DUO,"Turnip-Duo-v4.4-exp.zip"))
        assertEquals(4,DeviceAdvisor.eligible(sample,duo,true,true,false).size)
        assertTrue(DeviceAdvisor.eligible(sample,duo,true,true,false,unattended=true).isEmpty())
    }

    @Test fun filterNonstandardPlatforms() {
        val sample=listOf("Linux","Wayland").map { release(DriverCatalog.BANNER,"Turnip-v27-710-720-Test-$it.zip") }
        assertTrue(DeviceAdvisor.eligible(sample,duo,false,false,false).isEmpty())
    }

    @Test fun deletionOnlyAllowsExpectedNames() {
        assertTrue(validArchiveName(asset.name,asset))
        assertTrue(validArchiveName("123-1-"+asset.name,asset))
        assertFalse(validArchiveName("mine-"+asset.name,asset))
        assertFalse(validArchiveName("222-"+asset.name,asset))
    }

    @Test fun restorePendingLoginAndRespectBackoff() {
        val code=GitHubDeviceCode("dummy","dummy","https://github.com/login/device",900,5)
        val pending=PendingLogin(code,900000,0).later(1000,false)
        val restored=PendingLogin.decode(pending.encode())
        assertEquals(6000L,restored.next)
        assertEquals(900000L,restored.expires)
        assertEquals(16000L,restored.later(6000,true).next)
    }
}
