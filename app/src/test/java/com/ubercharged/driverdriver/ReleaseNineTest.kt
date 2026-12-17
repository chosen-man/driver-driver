package com.ubercharged.driverdriver

import org.junit.Assert.*
import org.junit.Test

class ReleaseNineTest {
    private val gpu=DeviceProfile("Adreno 740",7)
    private val file=DriverAsset(1,"turnip_a7xx.zip","https://github.com/one/repo/releases/download/v1/turnip_a7xx.zip",42,1)
    private val r=DriverRelease("one/repo","One","v1","Turnip","","",false,listOf(file))
    @Test fun mixedTargets() {
        val mixed=r.copy(assets=listOf(file,file.copy(name="WN-Linux-Turnip-0.1.2-b_Axxx.zip"),file.copy(name="Turnip_Gen8_V41.zip")))
        assertEquals(listOf(file),DeviceAdvisor.eligible(listOf(mixed),gpu,true,true,true).single().assets)
    }
    @Test fun latestEligible() {
        val newer=r.copy(tag="v2",assets=listOf(file.copy(name="a8xx.zip")))
        assertEquals(r,DeviceAdvisor.eligible(listOf(r.copy(prerelease=true),newer,r),gpu,true,true,true).single())
    }
    @Test fun noUnknownAuto() {
        assertTrue(DeviceAdvisor.eligible(listOf(r),DeviceProfile("unknown",null),true,true,true,unattended=true).isEmpty())
    }
    @Test fun ambiguous() {
        val both=listOf(r,r.copy(sourceName="Other",sourceRepo="two/repo"))
        assertTrue(EmuReadyClient.matchingAssets(file.name,both).isEmpty())
        assertEquals(r,EmuReadyClient.matchingAssets("[One] Driver|||"+file.name,both).single().first)
    }
    @Test fun legacyNotes() {
        val old=DriverLibrary.encode(SavedDriver(file,"One","Title","",game="Game",notes="60fps"))
        old.remove("results")
        assertEquals("60fps",DriverLibrary.decode(old).results.single().notes)
    }
    @Test fun profiles() {
        val test=GameResult("A","Eden","740",DriverVerdict.WORKS,"60fps","today")
        val entry=SavedDriver(file,"One","Title","",pinned=true,results=listOf(test,test.copy(game="B",verdict=DriverVerdict.ISSUES)))
        assertEquals(entry,DriverLibrary.decode(DriverLibrary.encode(entry)))
    }
    @Test fun recoverySanitizesAndDeduplicates() {
        val valid = DriverLibrary.encode(SavedDriver(file,"Spoofed","Title","https://invalid.test","content://private"))
        val bad = DriverLibrary.encode(SavedDriver(file.copy(downloadUrl="https://invalid.test/file.zip"),"Bad","",""))
        val json=org.json.JSONObject().put("version",1).put("entries",org.json.JSONArray().put(bad).put(7).put(valid).put(valid))
        val row=DriverLibrary.importRows(json.toString()).single()
        assertNull(row.documentUri)
        assertEquals("",row.releaseUrl)
        assertEquals("one",row.creator)
    }
    @Test fun purpleName() {
        val purple=r.copy(sourceName="Mr Purple")
        assertEquals(purple,EmuReadyClient.matchingAssets("[Mr. Purple Turnip]|||"+file.name,listOf(purple)).single().first)
    }
}
