package com.ubercharged.driverdriver

import android.os.Build
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BetaInvitationTest {
    @get:Rule val compose = createComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private fun label(id: Int) = app.getString(id)

    @Test fun optInFeatureDoesNotChangeTheAppUpdateChannelOrDefaultFolder() {
        val preview = app.packageName == "com.ubercharged.driverdriver.preview"
        if (!preview) assertEquals("com.ubercharged.driverdriver", app.packageName)
        assertEquals(if (preview) "Driver Driver Preview" else "Driver Driver", downloadsDirectory)
        assertEquals(!preview, AppRelease.parse(BuildConfig.VERSION_NAME) != null)
        assertEquals(Build.VERSION.SDK_INT >= 30, edenProfilesAvailable)
        val updates = (app.applicationContext as DriverDriverApp).appUpdates
        compose.setContent { AppUpdateSettings(updates) {} }
        val check = compose.onNodeWithText(label(R.string.check_now))
        val testBuild = compose.onNodeWithText(label(R.string.eden_preview_updates))
        if (preview) {
            check.assertDoesNotExist()
            testBuild.assertExists()
            assertFalse(updates.state.value.automatic)
        } else {
            check.assertExists()
            testBuild.assertDoesNotExist()
        }
    }

    @Test fun gameEntryNamesTheBetaAndOffersFeedbackEvenIfEdenIsMissing() {
        val session = GameSession()
        val prefs = AppPreferences(app)
        val alreadyStarted = prefs.autopilotStarted
        try {
            prefs.autopilotStarted = false
            compose.setContent {
                GameReportsScreen(session, emptyList(), {}, "Virtual GPU", emptyList(), { _, _, _, _ -> }, { _, _ -> })
            }
            val entry = compose.onNodeWithText(label(R.string.eden_title))
            if (Build.VERSION.SDK_INT < 30) {
                entry.assertDoesNotExist()
                return
            }
            assertTrue(label(R.string.eden_title).contains("Autopilot"))
            entry.performClick()
            val intro = compose.onNodeWithTag("autopilot-intro")
            intro.performScrollToNode(hasText(label(R.string.autopilot_feedback)))
            compose.onNodeWithText(label(R.string.report_problem)).performClick()
            compose.onNodeWithTag("report-problem").assertExists()
            compose.onNodeWithText("Driver Driver " + BuildConfig.VERSION_NAME + " · " + label(R.string.eden_title)).assertExists()
            compose.onNodeWithContentDescription(label(R.string.close)).performClick()
            intro.performScrollToNode(hasText(label(R.string.autopilot_later)))
            compose.onNodeWithText(label(R.string.autopilot_later)).performClick()
            intro.assertDoesNotExist()
            assertFalse(prefs.autopilotStarted)
            entry.performClick()
            intro.performScrollToNode(hasText(label(R.string.autopilot_start)))
            compose.onNodeWithText(label(R.string.autopilot_start)).performClick()
            intro.assertDoesNotExist()
            assertTrue(prefs.autopilotStarted)
            compose.onNodeWithContentDescription(label(R.string.report_problem)).performClick()
            compose.onNodeWithTag("report-problem").assertExists()
            compose.onAllNodesWithContentDescription(label(R.string.close)).onLast().performClick()
            compose.onNodeWithContentDescription(label(R.string.close)).performClick()
            entry.performClick()
            intro.assertDoesNotExist()
            compose.onNodeWithContentDescription(label(R.string.report_problem)).assertExists()
        } finally {
            prefs.autopilotStarted = alreadyStarted
        }
    }

    @Test fun feedbackIsAvailableFromBothTheSimpleHelpAndTheSettingsHeader() {
        var open = 0
        val settings = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            if (settings.value) SettingsPages({}, { open++ }) { }
            else SimpleHelp({}, {}, { open++ })
        }
        compose.onNodeWithText(label(R.string.report_problem)).performClick()
        compose.runOnIdle { assertEquals(1, open); settings.value = true }
        val label = label(R.string.report_problem)
        compose.onNode(hasText(label) or hasContentDescription(label)).performClick()
        compose.runOnIdle { assertEquals(2, open) }
    }

    @Test fun simpleRefreshFailureOffersFeedbackAndRetryAsSeparateActions() {
        var reports = 0
        var retries = 0
        val state = DriverUiState(loadingState = LoadingState.ERROR, destinationName = "Drivers")
        compose.setContent {
            SimpleHome(state, null, DeviceProfile("Adreno 740", 7), emptyMap(),
                folderReady = true, observersReady = true, onFolder = {}, onRefresh = { retries++ },
                onReport = { reports++ }, onDownload = {}, onSettings = {}, onDetails = {}, onNotes = {},
                onChooseMode = {})
        }
        compose.onNodeWithText(label(R.string.report_problem)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, reports); assertEquals(0, retries) }
        compose.onNodeWithText(label(R.string.try_again)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, reports); assertEquals(1, retries) }
    }

    @Test fun enteringGamesSkipsReviewUntilDetailsAndNeverOffersStaleFiles() {
        val session = GameSession()
        val gpu = DeviceProfile("Adreno 740", 7)
        val asset = DriverAsset(10L, "Turnip_A740.zip", "https://github.com/org/files/releases/download/v1/Turnip_A740.zip", 100, 2)
        val source = DriverSource("org/files", "Org")
        val row = DriverRelease(source.repo, "Org", "v1", "Turnip", "", "", false, listOf(asset))
        val reads = java.util.concurrent.atomic.AtomicInteger()
        val list = object : AbstractList<DriverRelease>() {
            override val size = 1
            override fun get(index: Int): DriverRelease { reads.incrementAndGet(); return row }
        }
        val report = CommunityReport("r1", "Example", gpu.label, "Eden", "", "", "", "", reportedDriver = asset.name)
        val state = androidx.compose.runtime.mutableStateOf(DriverUiState(
            loadingState = LoadingState.READY, sources = listOf(source), releases = list))
        val readOnly = androidx.compose.runtime.mutableStateOf(false)
        val label = app.getString(R.string.download_named, asset.name)
        compose.setContent {
            val files = rememberGameFiles(session, state.value, gpu, readOnly.value)
            GameReportsScreen(session, emptyList(), {}, gpu.label, files, { _, _, _, _ -> }, { _, _ -> }, readOnly.value)
        }
        compose.runOnIdle {
            assertEquals(0, reads.get())
            session.selected.value = CommunityGame("g", "Sample", "", 1)
            session.reports.value = listOf(report)
        }
        compose.runOnIdle {
            assertEquals(0, reads.get())
            session.details.value = mapOf(report.id to report)
        }
        val results = compose.onNodeWithTag("game-reports")
        compose.waitUntil(5_000) { reads.get() > 0 }
        compose.waitForIdle()
        results.performScrollToNode(hasText(label))
        compose.onNodeWithText(label).assertExists()
        compose.runOnIdle {
            state.value = state.value.copy(sourceErrors = mapOf(source.repo to Problem(msg(R.string.needs_refresh))))
        }
        compose.onNodeWithText(label).assertDoesNotExist()
        compose.runOnIdle {
            readOnly.value = true
            state.value = state.value.copy(sourceErrors = emptyMap())
        }
        compose.onNodeWithText(label).assertDoesNotExist()
    }

    @Test fun launchFromSavedDriverAlsoWaitsForOptInAndLeavesItsDataOutOfFeedback() {
        if (Build.VERSION.SDK_INT < 30) return
        val prefs = AppPreferences(app)
        val previous = prefs.autopilotStarted
        val closed = androidx.compose.runtime.mutableStateOf(false)
        val file = DriverAsset(35, "Private.zip", "https://github.com/org/project/releases/download/v1/Private.zip", 155, 0)
        val entry = SavedDriver(file, "Private creator", "Private title", "", "content://private/storage",
            game = "Private game", notes = "Private notes")
        try {
            prefs.autopilotStarted = false
            compose.setContent {
                if (!closed.value) EdenDialog(entry) { closed.value = true }
            }
            val intro = compose.onNodeWithTag("autopilot-intro")
            intro.performScrollToNode(hasText(label(R.string.report_problem)))
            compose.onNodeWithText(label(R.string.report_problem)).performClick()
            compose.onNodeWithTag("report-problem").performTextInput("Copy failed")
            compose.onNodeWithText(label(R.string.report_review)).performScrollTo().assertIsEnabled()
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
            compose.onNodeWithText("Copy failed\n\nDriver Driver " + BuildConfig.VERSION_NAME +
                " · " + label(R.string.eden_title)).assertExists()
            compose.onNodeWithText("Private", substring = true).assertDoesNotExist()
            compose.onNodeWithText("content://", substring = true).assertDoesNotExist()
            assertFalse(prefs.autopilotStarted)
            compose.onNodeWithContentDescription(label(R.string.close)).performClick()
            compose.onNodeWithText(label(R.string.report_discard_action)).performClick()
            intro.performScrollToNode(hasText(label(R.string.autopilot_later)))
            compose.onNodeWithText(label(R.string.autopilot_later)).performClick()
            compose.runOnIdle { assertTrue(closed.value); assertFalse(prefs.autopilotStarted) }
        } finally {
            prefs.autopilotStarted = previous
        }
    }
}
