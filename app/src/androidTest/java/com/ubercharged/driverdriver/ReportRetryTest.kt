package com.ubercharged.driverdriver

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReportRetryTest {
    @get:Rule val compose = createComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val session = GameSession()
    private fun text(id: Int) = app.getString(id)
    private fun list() = compose.onNodeWithTag("game-reports")
    private fun click(id: Int) {
        list().performScrollToNode(hasText(text(id)))
        compose.onNodeWithText(text(id)).performClick()
        compose.waitUntil(5_000) { session.pending == null }
        compose.waitForIdle()
    }
    private fun render(api: EmuReadyClient) {
        compose.setContent {
            GameReportsScreen(session, emptyList(), {}, "Virtual GPU", emptyList(),
                { _, _, _, _ -> }, { _, _ -> }, client = api)
        }
    }

    @Test fun aFailedDetailStaysWithItsReportAndRetryDoesNotDiscardResults() {
        session.selected.value = CommunityGame("g", "Example", "", 1)
        val previous = CommunityReport("r", "Example device", "", "Eden", "", "", "", "")
        session.reports.value = listOf(previous)
        var calls = 0
        render(EmuReadyClient(ReportCache()) { _, _ ->
            if (++calls == 1) throw java.io.IOException("private test path")
            JSONObject("""{"id":"r","gameId":"g","status":"APPROVED","notes":"New detail"}""")
        })
        click(R.string.report_details)
        val notice = text(R.string.emuready_offline)
        list().performScrollToNode(hasText(notice))
        compose.onNode(hasText(notice) and hasAnyAncestor(hasTestTag("report:r"))).assertExists()
        compose.onNodeWithText("private test path", substring = true).assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(previous), session.reports.value) }
        click(R.string.report_details)
        compose.onNodeWithText(notice).assertDoesNotExist()
        list().performScrollToNode(hasText("New detail"))
        compose.onNodeWithText("New detail").assertExists()
        assertEquals(2, calls)
    }

    @Test fun versionFiltersStayLocalAndClearWhenLeavingTheGame() {
        session.selected.value = CommunityGame("g", "Example", "", 3)
        session.edenOnly.value = true
        session.total.intValue = 3
        val row = CommunityReport("1", "Device A", "Adreno 740", "Eden", "", "", "", "",
            emulatorVersion = "0.2.1", gameVersion = "3.0.5")
        session.reports.value = listOf(row, row.copy(id = "2", device = "Device B", gameVersion = "3.0.5 + DLC"),
            row.copy(id = "3", device = "Unknown", emulatorVersion = "", gameVersion = ""))
        render(EmuReadyClient(ReportCache()) { _, _ -> error("Filters must stay local") })
        val label = text(R.string.eden_build)
        list().performScrollToNode(hasText(label))
        compose.onNodeWithText(label).performClick()
        compose.onNodeWithText("0.2.1").performClick()
        list().performScrollToNode(hasText(text(R.string.eden_version)))
        compose.onNodeWithText(text(R.string.eden_version)).performClick()
        compose.onNodeWithText("3.0.5").performClick()
        val count = app.getString(R.string.reports_loaded, 3, 3, 1)
        list().performScrollToNode(hasText(count, substring = true))
        compose.onNodeWithText(count, substring = true).assertExists()
        compose.runOnIdle { session.details.value = mapOf("1" to row.copy(gameVersion = "3.0.6")) }
        list().performScrollToNode(hasText(text(R.string.no_versions)))
        click(R.string.all_reports)
        list().performScrollToNode(hasText(app.getString(R.string.reports_loaded, 3, 3, 3), substring = true))
        list().performScrollToNode(hasText(label))
        compose.onNodeWithText(label).performClick()
        compose.onNodeWithText("0.2.1").performClick()
        click(R.string.back_games)
        compose.runOnIdle { session.selected.value = CommunityGame("other", "Title", "", 3); session.edenOnly.value = true }
        list().performScrollToNode(hasText(label))
        compose.onNodeWithText(label).assertExists()
        compose.runOnIdle { assertNull(session.pending) }
    }

    @Test fun retryingTheNextPageKeepsResultsAndNeverSkipsAPage() {
        session.selected.value = CommunityGame("g", "Example", "", 2)
        session.more.value = true
        session.reports.value = listOf(CommunityReport("first", "Device", "", "Eden", "", "", "", ""))
        val pages = mutableListOf<Int>()
        render(EmuReadyClient(ReportCache()) { _, input ->
            pages.add(input.getInt("page"))
            if (pages.size == 1) JSONObject()
            else JSONObject("""{"listings":[{"id":"second","status":"APPROVED","gameId":"g"}],
                "pagination":{"total":2,"page":2,"hasNextPage":false}}""")
        })
        click(R.string.more_reports)
        val notice = text(R.string.emuready_data)
        list().performScrollToNode(hasText(notice))
        compose.onNode(hasText(notice) and hasAnyAncestor(hasTestTag("report-more"))).assertExists()
        compose.runOnIdle {
            assertEquals(1, session.page.intValue)
            assertTrue(session.more.value)
        }
        click(R.string.more_reports)
        compose.onNodeWithText(notice).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(listOf(2, 2), pages)
            assertEquals(2, session.page.intValue)
            assertEquals(listOf("first", "second"), session.reports.value.map { it.id })
            assertFalse(session.more.value)
        }
    }
}
