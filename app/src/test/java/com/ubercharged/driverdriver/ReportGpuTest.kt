package com.ubercharged.driverdriver

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class ReportGpuTest {
    private fun report(id: String, gpu: String? = null): JSONObject {
        val chip = JSONObject().put("id", id).put("name", "Snapdragon 8 Gen 2").put("gpuModel", gpu)
        return JSONObject().put("id", "report-$id").put("device", JSONObject().put("soc", chip))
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
}
