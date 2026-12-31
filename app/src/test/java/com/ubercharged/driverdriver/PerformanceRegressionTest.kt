package com.ubercharged.driverdriver

import java.time.Instant
import org.junit.Assert.*
import org.junit.Test

class PerformanceRegressionTest {
    private val gpu = DeviceProfile("Adreno 740", 7)
    private val asset = DriverAsset(11, "Turnip_a740.zip", "https://github.com/org/driver/releases/download/v1/Turnip_a740.zip", 10, 1)
    private val release = DriverRelease("org/driver", "Org", "v1", "Driver", "", "", false, listOf(asset))

    @Test fun historyKeepsTiesDuplicatesAndLegacyDatesInTheSameOrder() {
        fun play(title: String, emulator: String, date: String) =
            GameResult(title, emulator, gpu.label, DriverVerdict.WORKS, "", date)
        val a = "2026-01-01T00:00:00Z"
        val b = "2026-01-01T00:00:00.010Z"
        val c = "2026-01-01T03:00:00+01:00"
        val data = listOf(play("Alpha", "One", "bad"), play("Bravo", "Two", a),
            play("Charlie", "Three", a), play(" Alpha ", "Four", b), play("Delta", "Five", c),
            play(" Echo ", "Six", "legacy"), play("ECHO", "Seven", "invalid"),
            play("New", "Eight", c).copy(verdict = DriverVerdict.UNTESTED))
        val entry = SavedDriver(asset, "C", "V", "", results = data)
        assertEquals(listOf("Delta", "Alpha", "Bravo", "Charlie", "Echo"), recentlyTestedGames(listOf(entry)))
        val other = entry.copy(creator = "D", results = listOf(play("alpha", " one ", c)))
        assertEquals(listOf("D", "C"), workingSetups(listOf(entry, other), "alpha", gpu.label).map { it.entry.creator })
    }

    @Test fun recentTitlesAreEquivalentForLongAndPartlyImportedLibraries() {
        val random = kotlin.random.Random(163)
        val data = List(87) {
            val key = random.nextInt(14)
            val title = if (it % 2 == 0) "Game $key " else "gAME $key"
            val date = if (key == 0) "bad" else Instant.ofEpochSecond(random.nextLong(20)).toString()
            GameResult(title, "Eden", gpu.label, DriverVerdict.entries.random(random), "", date)
        }
        val expected = data.filter { it.verdict != DriverVerdict.UNTESTED }
            .sortedByDescending { runCatching { Instant.parse(it.date) }.getOrNull() }
            .map { it.game.trim() }.distinctBy { it.lowercase() }.take(5)
        assertEquals(expected, recentlyTestedGames(data.chunked(7).map { SavedDriver(asset,"org","driver","",results=it) }))
    }

    @Test fun latestOnlySkipsIrrelevantAssetListsButStillFindsOlderMatchesOnDemand() {
        var visits = 0
        val older = release.copy(tag = "old", assets = object : AbstractList<DriverAsset>() {
            override val size = 1
            override fun get(index: Int): DriverAsset {
                visits++
                return asset.copy(name = "older_A740.zip")
            }
        })
        val index = DeviceAdvisor.Catalog(listOf(release, older), gpu, sdk = 33)
        assertEquals(listOf(release), index.select(true, true, true).releases)
        assertEquals("latest-only should not inspect older files", 0, visits)
        assertEquals("old", index.select(true, true, true, query = "older").releases.single().tag)
        val afterSearch = visits
        assertTrue(afterSearch > 0)
        assertEquals(2, index.select(true, true, false).matches.size)
        assertEquals("subsequent filters reuse earlier assessments", afterSearch, visits)
    }

    @Test fun aFailedOrIncompatibleFileCannotPreventAnOlderValidMatch() {
        val other = release.copy(tag = "new", assets = listOf(asset.copy(name = "other_A650.zip")))
        val pre = release.copy(prerelease = true, tag = "preview")
        val all = DeviceAdvisor.Catalog(listOf(pre, other, release), gpu, sdk = 33)
        assertEquals("v1", all.select(true, true, true).releases.single().tag)
        assertEquals("new", all.select(true, false, true).releases.single().tag)
        assertEquals("preview", all.select(false, true, true).releases.single().tag)
        assertEquals(listOf(release), all.select(true, true, false).matches)
    }

    @Test fun matchingOnlyIndexesOnceAndStillRejectsAmbiguousAndRetiredFiles() {
        var reads = 0
        val counted = release.copy(assets = object : AbstractList<DriverAsset>() {
            override val size = 1
            override fun get(index: Int): DriverAsset {
                reads++
                return asset
            }
        })
        val index = ReportAssets(listOf(counted, release.copy(sourceRepo = "WinNative-Emu/Drivers"),
            release.copy(sourceRepo = DriverCatalog.DROID)))
        assertTrue(index.matchingAssets("https://example.org/driver.zip").isEmpty())
        assertEquals(0, reads)
        assertEquals(asset, index.matchingAssets(asset.name).single().second)
        val loaded = reads
        assertTrue(loaded > 0)
        assertEquals(counted, index.matchingAssets("[Org]||| " + asset.name).single().first)
        assertTrue(index.matchingAssets("[Other]|||" + asset.name).isEmpty())
        assertEquals(loaded, reads)
        val duplicate = ReportAssets(listOf(release, release.copy(tag = "v2")))
        assertTrue(duplicate.matchingAssets("[Org]|||" + asset.name).isEmpty())
        assertTrue(ReportAssets(emptyList()).matchingAssets(asset.name).isEmpty())
    }

    @Test fun groupedReportsOnlyUseCurrentDetailEvidenceAndKeepStableOrder() {
        fun report(id: String, label: String, date: String, chip: String) =
            CommunityReport(id, "Device", label, "Eden", "OK", "", date, "", socId = chip)
        val rows = listOf(
            report("1", "Adreno (TM) 740", "2026-12-29", "a"),
            report("2", "Adreno 740", "2026-12-29", "b"),
            report("3", "Adreno 740", "2026-12-30", "a"),
            report("4", "Adreno 650", "2026-12-31", "c"))
        val updated = mapOf("3" to report("3", "", "2026-12-30", "c"))
        val page = groupReports(rows, updated, gpu.label)
        assertEquals(listOf("1", "2"), page.sameGpu.map { it.id })
        assertEquals(listOf("1", "2", "4", "3"), page.all.map { it.id })
        assertTrue(groupReports(rows, updated, "Virtual GPU").sameGpu.isEmpty())
        assertEquals(rows[3], groupReports(rows, updated, "Virtual GPU").all.first())
    }

    @Test fun importPreviewCountsBrokenAndRepeatedRowsWithoutReparsingForConfirmation() {
        val valid = SavedDriver(asset.copy(sha256 = "f".repeat(64)), "Org", "Title", "",
            documentUri = "content://fixture/driver", notes = "valid", confirmedGpu = gpu.label)
        val root = org.json.JSONObject(DriverLibrary.backup(listOf(valid)))
        val array = root.getJSONArray("entries")
        array.put(array.getJSONObject(0)).put("broken").put(DriverLibrary.encode(valid.copy(localSha256 = "123")))
        val other = valid.copy(asset = asset.copy(id = 99), notes = "new")
        array.put(DriverLibrary.encode(other))
        val prepared = DriverLibrary.prepareImport(root.toString())
        assertEquals(5, prepared.total)
        assertEquals(2, prepared.rows.size)
        assertTrue(prepared.rows.all { it.fromBackup && it.confirmedGpu == null && it.documentUri == null })
        assertEquals(1, prepared.countNew(listOf(valid)))
        assertEquals(2, prepared.countNew(emptyList()))
        assertEquals(0, prepared.countNew(listOf(valid, other)))
        assertThrows(IllegalArgumentException::class.java) {
            DriverLibrary.prepareImport(" ".repeat(DriverLibrary.MAX_BACKUP_CHARS + 1))
        }
    }
}
