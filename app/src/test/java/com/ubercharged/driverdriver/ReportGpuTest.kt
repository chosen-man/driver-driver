package com.ubercharged.driverdriver

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ReportGpuTest {
    private fun report(id: String, gpu: String? = null): JSONObject {
        val chip = JSONObject().put("id", id).put("name", "Snapdragon 8 Gen 2").put("gpuModel", gpu)
        return JSONObject().put("id", "report-$id").put("device", JSONObject().put("soc", chip))
    }

    @Test fun nullCatalogRowsAndFieldsDoNotHideHealthyReports() {
        val catalog = JSONObject("""{"socs":[null,"bad",{"id":"a","gpuModel":"Adreno 740"},{"id":"b","gpuModel":true}]}""")
        val withBadField = report("a").put("customFieldValues", org.json.JSONArray("""[null,{"value":"1.0","customFieldDefinition":{"name":"game_version","type":"TEXT"}}]"""))
        val rows = EmuReadyClient.readReports(listOf(withBadField, report("b"), report("c")), { catalog })
        assertEquals(listOf("Adreno 740", "", ""), rows.map { it.gpu })
        assertEquals("1.0", rows.first().gameVersion)
        assertEquals("", rows.first().driver)
    }

    @Test fun aNumericIdOrObjectCannotStandInForAMatch() {
        assertFalse(EmuReadyClient.approved(JSONObject("""{"id":1,"status":"APPROVED","gameId":"g"}""")))
        val catalog = JSONObject("""{"socs":[{"id":1,"gpuModel":"Adreno 740"}]}""")
        assertTrue(EmuReadyClient.readReports(listOf(report("1"))) { catalog }.single().gpu.isEmpty())
        val invalid = report("a").put("device", JSONObject("""{"soc":{"id":"a","gpuModel":{"guess":"Adreno 740"}}}"""))
        val row = EmuReadyClient.readReports(listOf(invalid)) { JSONObject() }.single()
        assertTrue(row.gpu.isBlank())
    }

    @Test fun correctedGpuInADetailCannotBorrowAnOldChipOrDriver() {
        val before = sample("r", "Adreno 730").copy(socId = "old", reportedDriver = "old.zip", gameVersion = "1.0")
        val now = sample("r", "Adreno 740")
        val merged = reportsForGpu(listOf(before), mapOf("r" to now), "Adreno 740", true).single()
        assertEquals("", merged.socId)
        assertEquals("", merged.driver)
        assertEquals("", merged.gameVersion)
    }

    @Test fun skipInvalidSearchRowsButKeepValidTitlesAndReadableSettings() {
        val source = org.json.JSONArray("""[null,"bad",{"id":"no-title"},{"id":5,"title":"Bad"},
            {"id":"a","title":"First","_count":{"listings":-4}},{"id":"a","title":"Duplicate"},
            {"id":"../x","title":"Other"},{"id":"hidden","title":"Omitted","isErotic":true}]""")
        val games = EmuReadyClient.readGames(source)
        assertEquals(listOf(CommunityGame("a", "First", "", 0)), games)
        val settings = CommunityReport("a", "", "", "", "", "", "", "")
        val row = EmuReadyClient.parseReport(JSONObject("""{"id":"a","customFieldValues":[
            {"value":false,"customFieldDefinition":{"label":"VSync"}},
            {"value":45,"customFieldDefinition":{"label":"FPS"}}]}"""))
        assertEquals(settings.copy(fields = mapOf("VSync" to "false", "FPS" to "45")), row)
    }

    @Test fun publicCatalogRestoresOnlyExactChipIdsAndKeepsInlineValues() {
        val reports = listOf(report("a"), report("b", "Adreno 722"), report("c"), report(""))
        val catalog = JSONObject("""{"socs":[{"id":"a","gpuModel":"Adreno 740"},{"id":"b","gpuModel":"other"},{"id":"c","gpuModel":null},{"id":"","gpuModel":"invalid"}]}""")
        var requests = 0
        val rows = EmuReadyClient.readReports(reports) { requests++; catalog }
        assertEquals(listOf("Adreno 740", "Adreno 722", "", ""), rows.map { it.gpu })
        assertEquals(1, requests)
    }

    @Test fun missingCatalogLeavesReportsAvailableAndUnknownGpuBlank() {
        val reports = listOf(report("a"), report("b", "Adreno 722"))
        val rows = EmuReadyClient.readReports(reports) { throw java.io.IOException("Offline") }
        assertEquals(listOf("", "Adreno 722"), rows.map { it.gpu })
    }

    @Test fun noExtraRequestForCompleteOrUnidentifiableReports() {
        val rows = EmuReadyClient.readReports(listOf(report("a", "Adreno 740"), report(""))) {
            throw AssertionError("Unexpected catalog request")
        }
        assertEquals(listOf("Adreno 740", ""), rows.map { it.gpu })
    }

    private fun sample(id: String, gpu: String) = CommunityReport(id, "Device", gpu, "Emu", "Good", "", "2026-08-01", "")

    @Test fun detailCanAddCorrectOrKeepAGpuBeforeFiltering() {
        val rows = listOf(sample("a", ""), sample("b", "Adreno 740"), sample("c", "Adreno 740"), sample("d", "Adreno 741"))
        val details = listOf(sample("a", "Adreno (TM) 740"), sample("b","Adreno 730"), sample("c","")).associateBy { it.id }
        val matches = reportsForGpu(rows, details, "Adreno 740", true)
        assertEquals(listOf("a","c"), matches.map { it.id })
        assertEquals("Adreno 740", matches.last().gpu)
        assertEquals(listOf("a","c","b","d"), reportsForGpu(rows, details, "Adreno 740", false).map { it.id })
    }

    @Test fun maliAndImmortalisMatchOnlyTheSameModel() {
        val rows = listOf(sample("a", "Mali G715 MC8"), sample("b", "Immortalis-G715"), sample("c", "Mali-G720"))
        assertEquals("a", reportsForGpu(rows, emptyMap(), "Mali-G715", true).single().id)
        assertEquals("b", reportsForGpu(rows, emptyMap(), "Immortalis-G715", true).single().id)
        assertNull(reportGpuKey("GPU unknown"))
        assertNull(reportGpuKey("Adreno 7xx (manual)"))
        assertEquals(rows, reportsForGpu(rows, emptyMap(), "Virtual GPU", true))
    }

    @Test fun detailsOnlyReplaceFieldsTheyActuallySupply() {
        val summary = sample("one", "Adreno 740").copy(author = "Author", gameTitle = "Game")
        val detail = EmuReadyClient.parseReport(JSONObject("""{"id":"one","notes":"Using system settings"}"""))
        val merged = reportsForGpu(listOf(summary), mapOf("one" to detail), "Adreno 740", true).single()
        assertEquals(summary.copy(notes = detail.notes), merged)
        val existing = summary.copy(notes = "Needs asynchronous shaders", fields = mapOf("Driver" to "A740.zip"))
        val sparse = detail.copy(notes = "", fields = mapOf("Driver" to " ", "Accuracy" to "High"))
        val updated = reportsForGpu(listOf(existing), mapOf("one" to sparse), "Adreno 740", true).single()
        assertEquals(existing.notes, updated.notes)
        assertEquals("A740.zip", updated.driver)
        assertEquals("High", updated.fields["Accuracy"])
    }

    @Test fun aSharedReportKeepsItsActualGameInsteadOfTheLocalizedScreenTitle() {
        val detail = EmuReadyClient.parseReport(JSONObject("""{"id":"a","game":{"title":"A game"}}"""))
        val session = GameSession()
        session.sameGpu.value = true
        session.page.intValue = 3
        session.more.value = true
        session.showShared(detail)
        assertEquals("A game", session.selected.value?.title)
        assertEquals(1, session.page.intValue)
        assertFalse(session.sameGpu.value)
        assertFalse(session.more.value)
        assertEquals(listOf(detail), session.reports.value)
        assertEquals(detail, session.details.value["a"])
        session.closeShared()
        assertNull(session.selected.value)
        assertTrue(session.reports.value.isEmpty())
    }

    @Test fun structuredDriverBeatsFreeTextAndAmbiguousFieldsCannotSuggestAnArchive() {
        val unrelated = """{"value":"wrong.zip","customFieldDefinition":{"label":"Driver notes","type":"TEXT","name":"driver_notes"}}"""
        val driver = """{"value":"chosen.zip","customFieldDefinition":{"label":"Pilote","type":"TEXT","name":"dynamic_driver_version"}}"""
        fun parse(fields: String) = EmuReadyClient.parseReport(JSONObject("""{"id":"entry","customFieldValues":[$fields]}"""))
        assertEquals("chosen.zip", parse("$unrelated,$driver").driver)
        assertEquals("", parse(unrelated).driver)
        assertEquals("", parse(unrelated.replace("Driver notes", "Driver")).driver)
        assertEquals("", parse("$driver,$driver").driver)
        assertEquals("", parse(driver.replace("TEXT", "CHECKBOX")).driver)
        val duplicate = parse("$driver,$driver")
        assertEquals("", reportsForGpu(listOf(parse(driver)), mapOf("entry" to duplicate), "", false).single().driver)
    }

    @Test fun reportDetailMustBelongToBothTheRequestedGameAndReport() {
        val row = JSONObject("""{"id":"r","gameId":"g","game":{"id":"g"},"status":"APPROVED"}""")
        assertTrue(EmuReadyClient.approved(row, gameId = "g"))
        assertTrue(EmuReadyClient.approved(row, reportId = "r"))
        assertFalse(EmuReadyClient.approved(row, "other", "r"))
        assertFalse(EmuReadyClient.approved(row, "g", "another"))
        assertFalse(EmuReadyClient.approved(row.put("status","PENDING"), "g"))
        assertFalse(EmuReadyClient.approved(row.put("status","APPROVED").put("gameId","x"), "g"))
        assertFalse(EmuReadyClient.approved(row.put("gameId","g").put("id","../a"), "g"))
    }

    @Test fun conflictingReportBrandsAreWarningsEvenWhenTheCatalogIsUnavailable() {
        fun assessment(gpu: String, driver: String, local: String = "Virtual GPU") =
            sample("report", gpu).copy(reportedDriver = driver).reviewDriver(local, null)
        for (gpu in listOf("Immortalis-G715", "Mali-G720 MP7", "PowerVR GE8300")) {
            val turnip = assessment(gpu, "[Example] Turnip A8XX v21")
            assertEquals(R.string.report_gpu_conflict, turnip.warning)
            assertNull(turnip.match)
        }
        assertEquals(R.string.report_gpu_conflict, assessment("Adreno 740", "Mesa-PanVK-Android").warning)
        assertEquals(R.string.different_gpu_warning, assessment("Adreno 740", "Turnip v1", "Mali-G715").warning)
        assertNull(assessment("", "Turnip v1").warning)
        assertNull(assessment("Adreno 740", "Turnip v1").warning)
        assertNull(assessment("Mali-G720", "PanVK").warning)
        assertNull(assessment("Mali-G720", "Default System Driver").warning)
        assertNull(assessment("Mali-G720", "turnipish-name").warning)
    }

    @Test fun conflictingModelInAnExactFilenameCannotBecomeAShortcut() {
        val asset = DriverAsset(1L, "A740.zip", "https://github.com/example/files/releases/download/v1/A740.zip", 125L, 7)
        val release = DriverRelease("example/files", "Example", "v1", "v1", "", "", false, listOf(asset))
        val files = ReportAssets(listOf(release))
        fun assessment(gpu: String, local: String) =
            sample("report", gpu).copy(reportedDriver = asset.name).reviewDriver(local, files)
        assertEquals(R.string.report_gpu_conflict, assessment("Adreno 730", "Adreno 740").warning)
        assertEquals(R.string.different_gpu_warning, assessment("Adreno 740", "Adreno 750").warning)
        assertEquals(release to asset, assessment("Adreno 740", "Adreno (TM) 740").match)
    }

    @Test fun additionalEdenChipFiltersStayDistinctOnSharedRenderersAndMatchOnlyObservedHardware() {
        val expected = listOf(
            Triple("SDM845", "Adreno 630", "7cea90b5-e313-4834-a9b8-ff563a3a3252"),
            Triple("SM8450", "Adreno 730", "6dbc4fba-f69b-4539-a54a-0b4899b9a820"),
            Triple("SM8475", "Adreno 730", "4d94df88-0737-4200-8dd6-1107d8db943a"),
            Triple("SM8635", "Adreno 735", "4368d350-e09e-4fd4-9025-7ed46f2c437f"),
            Triple("SM8850", "Adreno 840", "ae15918b-f109-44be-a88b-a16c90149c5e"),
            Triple("SM7475", "Adreno 725", "67079f37-7af9-42cf-9cf3-728627971fe6"),
            Triple("SM7550", "Adreno 720", "c42ad291-b600-4aa6-af2e-638c696c75c7"),
            Triple("SM7675", "Adreno 720", "f3039079-f0dd-451c-b6d7-8b10c7fd24be"),
            Triple("SM7435", "Adreno 710", "190d24c0-b81f-4269-b3a4-9b24d07dac09"),
            Triple("SM6450", "Adreno 710", "19efd219-da42-4586-a445-deefbbcb2061"),
            Triple("QCM6490", "Adreno 643", "6b464729-f2d7-47cb-800d-0fb359c6c864"),
            Triple("QCS6125", "Adreno 610", "905d4b14-f04c-41c6-8ece-5196aff461ef"),
            Triple("Tensor", "Mali-G78", "7d7b8bc2-e688-46d5-bfaa-72d0a08491df"),
            Triple("GS201", "Mali-G710", "22e91993-cffc-458a-9d9d-20ae757f7597"),
            Triple("Tensor G3", "Mali-G715", "63bbe4c4-8ce7-49ac-9af8-32c5a67127af"),
            Triple("Tensor G4", "Mali-G715", "67089575-820b-4d97-bdd7-b789eb305e23"),
        )
        for ((soc, gpu, id) in expected) {
            val chip = requireNotNull(EdenReports.chip(soc, gpu))
            assertEquals(id, chip.id)
            with(EdenReports) {
                assertTrue(chip.matches(sample("a", gpu).copy(socId = id)))
                assertFalse(chip.matches(sample("b", gpu).copy(socId = "different")))
            }
            assertNull(EdenReports.chip(soc + "-unknown", gpu))
            assertNull(EdenReports.chip(soc, "GPU unknown"))
            assertNull(EdenReports.chip(soc, "Adreno 7xx (manual)"))
            assertNull(EdenReports.chip(soc, "Virtual GPU"))
            assertNull(EdenReports.chip(soc, "Adreno 740"))
        }
        assertFalse(EdenDevice("GS201", "Mali-G710", "android", "eden", 33, 4096, true).supportsCustom)
    }

    @Test fun edenRejectsPortsForksAndLookalikeChipsEvenWhenTheRendererMatches() {
        val row = JSONObject("""{"id":"r","game":{"system":{"key":"nintendo_switch"}},"emulatorId":"${EdenReports.EMULATOR}","emulator":{"id":"${EdenReports.EMULATOR}"}}""")
        assertTrue(EdenReports.accepts(row))
        assertFalse(EdenReports.accepts(row.put("emulatorId","fork")))
        row.put("emulatorId", EdenReports.EMULATOR).getJSONObject("game").remove("system")
        assertFalse(EdenReports.accepts(row))
        val qcs = requireNotNull(EdenReports.chip("qcs8550", "Adreno (TM) 740"))
        val sd = requireNotNull(EdenReports.chip("SM8550", "Adreno 740"))
        assertNull(EdenReports.chip("SM8550", "Adreno 750"))
        assertNull(EdenReports.chip("Unknown", "Adreno 740"))
        val report = sample("r", "Adreno 740").copy(socId = qcs.id)
        with(EdenReports) {
            assertTrue(qcs.matches(report))
            assertFalse(sd.matches(report))
            assertFalse(qcs.matches(report.copy(gpu = "")))
            assertFalse(qcs.matches(report.copy(socId = "")))
        }
    }

    @Test fun sharedReportCancelsPendingWorkAndClearsEdenAndChipFilters() {
        val session = GameSession()
        val job = kotlinx.coroutines.Job()
        session.pending = job
        session.edenOnly.value = true
        session.sameChip.value = true
        session.showShared(sample("shared", "Adreno 740"))
        assertTrue(job.isCancelled)
        assertNull(session.pending)
        assertFalse(session.edenOnly.value)
        assertFalse(session.sameChip.value)
        assertEquals("shared", session.reports.value.single().id)
    }

    @Test fun explicitSystemDoesNotOfferAFileAndDuplicateLegacyLabelsAreAmbiguous() {
        val first = """{"value":"Default System Driver","customFieldDefinition":{"label":"Driver Version"}}"""
        fun read(fields: String) = EmuReadyClient.parseReport(JSONObject("""{"id":"r","customFieldValues":[$fields]}"""))
        assertTrue(read(first).systemDriver)
        assertFalse(read("$first,$first").systemDriver)
        assertEquals("", read("$first,$first").driver)
    }

    @Test fun conflictingHardwareNeverProducesAnExactChipMatchOrCarriesAnOldDriverForward() {
        val chip = requireNotNull(EdenReports.chip("SM8550", "Adreno 740"))
        val previous = sample("r", "Adreno 740").copy(socId = "different", socName = "Other",
            reportedDriver = "old.zip", fields = mapOf("Driver" to "old.zip"))
        val partial = sample("r", "").copy(socId = chip.id)
        val merged = reportsForGpu(listOf(previous), mapOf("r" to partial), "Adreno 740", false).single()
        assertEquals("", merged.gpu)
        assertEquals("", merged.socName)
        assertEquals("", merged.driver)
        assertTrue(reportsForGpu(listOf(previous), mapOf("r" to partial), "Adreno 740", true).isEmpty())
        with(EdenReports) { assertFalse(chip.matches(merged)) }
    }

    @Test fun duplicateCatalogIdsCannotProvideAnExactGpu() {
        val catalog = JSONObject("""{"socs":[{"id":"x","gpuModel":"Adreno 740"},{"id":"x","gpuModel":"Adreno 750"}]}""")
        val rows = EmuReadyClient.readReports(listOf(report("x"))) { catalog }
        assertEquals("", rows.single().gpu)
    }


    private fun mergeFields(summary: String, detail: String): CommunityReport {
        fun parse(fields: String) = EmuReadyClient.parseReport(JSONObject("""{"id":"r","customFieldValues":[$fields]}"""))
        return groupReports(listOf(parse(summary)), mapOf("r" to parse(detail)), "").all.single()
    }

    @Test fun aBadVersionInDetailsCannotRestoreAnExactSummaryMatch() {
        val game = """{"value":"3.0.5","customFieldDefinition":{"name":"game_version","label":"Juego","type":"TEXT"}}"""
        val app = """{"value":"0.2.1","customFieldDefinition":{"name":"emulator_version","label":"Eden","type":"TEXT"}}"""
        val summary = "$game,$app"
        val exact = ReportVersions(game = "3.0.5", eden = "0.2.1")
        for (bad in listOf("$game,${game.replace("3.0.5", "3.0.6")}", game.replace("TEXT", "SELECT"),
            game.replace("3.0.5", "unknown"), game.replace("3.0.5", ""))) {
            val merged = mergeFields(summary, bad)
            assertEquals("", merged.gameVersion)
            assertEquals("0.2.1", merged.emulatorVersion)
            assertTrue(exact.applyTo(listOf(merged)).isEmpty())
        }
        val badBuild = mergeFields(summary, app.replace("\"0.2.1\"", "null"))
        assertEquals("", badBuild.emulatorVersion)
        assertEquals("3.0.5", badBuild.gameVersion)
        assertTrue(exact.applyTo(listOf(badBuild)).isEmpty())
        val sparse = mergeFields(summary, "")
        assertEquals(listOf(sparse), exact.applyTo(listOf(sparse)))
    }

    @Test fun explicitLegacyDriverDetailsOverrideAnOlderStructuredZip() {
        val zip = """{"value":"old.zip","customFieldDefinition":{"name":"dynamic_driver_version","label":"Driver","type":"TEXT"}}"""
        val system = """{"value":"Default System Driver","customFieldDefinition":{"label":"GPU Driver"}}"""
        val updated = mergeFields(zip, system)
        assertTrue(updated.systemDriver)
        assertFalse("old.zip" in updated.fields.values)
        assertEquals("new.zip", mergeFields(zip, system.replace("Default System Driver", "new.zip")).driver)
        assertEquals("", mergeFields(zip, system.replace("Default System Driver", "")).driver)
        assertEquals("", mergeFields(zip, "$system,$system").driver)
        assertEquals("old.zip", mergeFields(zip, "").driver)
        val build = """{"value":"0.2.1","customFieldDefinition":{"name":"emulator_version","type":"TEXT"}}"""
        assertEquals("old.zip", mergeFields(zip, build).driver)
        val misleading = """{"value":"wrong.zip","customFieldDefinition":{"name":"Driver","type":"TEXT"}}"""
        assertEquals("", mergeFields(zip, misleading).driver)
        assertEquals("", mergeFields("", misleading).driver)
    }

    @Test fun onlyStructuredPlainTextVersionsCanDescribeAnEdenSetup() {
        val emulator = """{"value":"0.2.1 PGO","customFieldDefinition":{"name":"emulator_version","type":"TEXT"}}"""
        val game = """{"value":"3.0.5 + DLC","customFieldDefinition":{"name":"game_version","type":"TEXT"}}"""
        fun parse(fields: String) = EmuReadyClient.parseReport(JSONObject("""{"id":"r","customFieldValues":[$fields]}"""))
        val row = parse("$emulator,$game")
        assertEquals("3.0.5 + DLC", row.gameVersion)
        assertEquals("0.2.1 PGO", row.emulatorVersion)
        assertTrue(parse("$game,$game").gameVersion.isEmpty())
        assertTrue(parse(game.replace("TEXT", "SELECT")).gameVersion.isEmpty())
        assertTrue(parse(game.replace("3.0.5 + DLC", "https://test.invalid/3")).gameVersion.isEmpty())
        val details = sample("r", "Adreno 740")
        assertEquals(row.gameVersion, reportsForGpu(listOf(row), mapOf("r" to details), "", false).single().gameVersion)
    }
}
