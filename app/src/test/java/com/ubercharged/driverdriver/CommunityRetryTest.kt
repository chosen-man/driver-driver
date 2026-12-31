package com.ubercharged.driverdriver

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class CommunityRetryTest {
    @Test fun edenReportsAreRequestedExplicitlyAndCannotMixWithTheAllEmulatorsCache() {
        val calls = mutableListOf<String>()
        val eden = EdenReports.EMULATOR
        val api = EmuReadyClient(ReportCache()) { route, input ->
            assertEquals("listings.get", route)
            calls += input.optJSONArray("emulatorIds")?.getString(0) ?: "all"
            JSONObject("""{"listings":[
                {"id":"one","status":"APPROVED","gameId":"game","emulatorId":"$eden",
                 "game":{"system":{"key":"nintendo_switch"}},"emulator":{"id":"$eden"}},
                {"id":"two","status":"APPROVED","gameId":"game","emulatorId":"other"}],
                "pagination":{"total":2,"page":1,"hasNextPage":false}}""")
        }
        assertEquals(listOf("one", "two"), api.reports("game").rows.map { it.id })
        assertEquals(listOf("one"), api.reports("game", edenOnly = true).rows.map { it.id })
        assertEquals(2, api.reports("game").rows.size)
        assertEquals(listOf("all", eden), calls)
    }

    @Test fun aCachedGeneralReportCannotBypassEdenDetailValidation() {
        var calls = 0
        val api = EmuReadyClient(ReportCache()) { _, _ ->
            calls++
            JSONObject("""{"id":"r","status":"APPROVED","gameId":"game","emulatorId":"other"}""")
        }
        assertEquals("r", api.detail("r", "game").id)
        val problem = assertThrows(AppFailure::class.java) { api.detail("r", "game", edenOnly = true) }
        assertEquals(R.string.report_unavailable, problem.problem.message.id)
        assertEquals(1, calls)
    }

    @Test fun malformedSearchCanRetryImmediatelyAndOnlyGoodRepliesAreReused() {
        var calls = 0
        val api = EmuReadyClient(ReportCache()) { _, _ ->
            calls++
            if (calls == 1) JSONObject("""{"games":null}""")
            else JSONObject("""{"games":[{"id":"title","title":"Example"}]}""")
        }
        val issue = assertThrows(AppFailure::class.java) { api.search("Example") }
        assertEquals(R.string.emuready_data, issue.problem.message.id)
        assertEquals("title", api.search("Example").single().id)
        assertEquals("title", api.search(" Example ").single().id)
        assertEquals(2, calls)
    }

    @Test fun malformedPaginationCannotAdvanceOrPoisonTheNextRequest() {
        val replies = listOf(
            """{"total":42,"page":1,"hasNextPage":true}""",
            """{"total":-1,"page":2,"hasNextPage":false}""",
            """{"total":62,"page":2,"hasNextPage":"yes"}""",
            """{"total":62,"page":2,"hasNextPage":false}""",
        ).iterator()
        val api = EmuReadyClient(ReportCache()) { _, _ ->
            JSONObject().put("listings", org.json.JSONArray()).put("pagination", JSONObject(replies.next()))
        }
        repeat(3) { assertThrows(AppFailure::class.java) { api.reports("game", 2) } }
        val page = api.reports("game", 2)
        assertFalse(page.more)
        assertEquals(62, page.total)
        assertEquals(page, api.reports("game", 2))
    }

    @Test fun wrongGameOrUnavailableChipCatalogDoesNotStickAfterRetry() {
        var loads = 0
        var chips = 0
        val api = EmuReadyClient(ReportCache()) { route, _ ->
            if (route == "socs.get") {
                chips++
                if (chips == 1) JSONObject() else JSONObject("""{"socs":[{"id":"c","gpuModel":"Adreno 740"}]}""")
            } else {
                loads++
                JSONObject("""{"id":"test","status":"APPROVED","device":{"soc":{"id":"c"}}}""")
                    .put("gameId", if (loads == 1) "other" else "game")
            }
        }
        assertThrows(AppFailure::class.java) { api.detail("test", "game") }
        assertEquals("", api.detail("test", "game").gpu)
        assertEquals("Adreno 740", api.detail("test", "game").gpu)
        assertEquals(2, loads)
        assertEquals(2, chips)
    }
}
