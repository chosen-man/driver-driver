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
    private val testResult = GameResult("Game","Eden","Adreno 740",DriverVerdict.WORKS,"","2026-01-01T00:00:00Z")
    private val oldFile = SavedDriver(file,"One","Title","",results=listOf(testResult))

    @Test fun lastWorkingUsesLatestSuccessForEachEmulator() {
        val newer = oldFile.copy(asset=file.copy(id=2),results=listOf(
            testResult.copy(date="2026-01-02T00:00:00Z"), testResult.copy(emulator="Other")))
        val matches=workingSetups(listOf(oldFile,newer)," game ","Adreno 740")
        assertEquals(2,matches.size)
        assertEquals(newer,matches.first().entry)
    }

    @Test fun failedRetestFallsBackToEarlierArchive() {
        val failed=oldFile.copy(asset=file.copy(id=2),results=listOf(testResult,testResult.copy(verdict=DriverVerdict.ISSUES)))
        assertEquals(oldFile,workingSetups(listOf(failed,oldFile),"Game","Adreno 740").single().entry)
    }

    @Test fun noFallbackAcrossGamesOrGpus() {
        assertTrue(workingSetups(listOf(oldFile),"Game 2","Adreno 740").isEmpty())
        assertTrue(workingSetups(listOf(oldFile),"Game","Adreno 830").isEmpty())
    }

    @Test fun contradictoryOrMalformedReportNeverMatchesEvenIfOnlyOneFileIsLoaded() {
        listOf("[One]|||other.zip|||" + file.name, "[One|||" + file.name,
            "[]|||" + file.name, "[One][Other]|||" + file.name,
            file.name + "|||later", "http://example.com/|||" + file.name).forEach {
            assertTrue(it, EmuReadyClient.matchingAssets(it, listOf(r)).isEmpty())
        }
        assertTrue(EmuReadyClient.matchingAssets(file.name, listOf(r.copy(sourceRepo = "WinNative-Emu/Drivers"))).isEmpty())
    }
}
