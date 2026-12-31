package com.ubercharged.driverdriver

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EdenResultActionsTest {
    @get:Rule val compose = createComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private fun label(id: Int) = app.getString(id)
    private fun button(id: Int) = compose.onNodeWithText(label(id))
    private fun help() = compose.onNodeWithTag("eden-launch-help")
    private fun helpAction(id: Int) = compose.onNode(hasText(label(id)) and hasAnyAncestor(hasTestTag("eden-launch-help")))
    private val status = mutableStateOf(EdenTestStatus.READY)
    private val busy = mutableStateOf(false)
    private val saved = mutableListOf<DriverVerdict>()
    private var left = 0
    private var reports = 0

    private fun screen(filename: String? = "example.zip") = compose.setContent {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            EdenResultActions(status.value, busy.value, filename, { saved.add(it) }, { left++ }, { reports++ }, reportOpen = false)
        }
    }

    @Test fun returningToAChangedEdenCopyStopsTheResultBeforeSaving() {
        val owner = object : androidx.lifecycle.LifecycleOwner {
            override val lifecycle = androidx.lifecycle.LifecycleRegistry(this)
        }
        val selected = mutableStateOf(false)
        val reads = java.util.concurrent.atomic.AtomicInteger()
        val failure = java.util.concurrent.atomic.AtomicReference<Exception?>(null)
        val entry = SavedDriver(DriverAsset(3, "example.zip", "https://github.com/Test/Test/releases/download/1/example.zip",
            399, 0), "Test", "Example", "")
        val device = EdenDevice("chip", "Adreno 740", "os", "eden", 35, 4096, true)
        compose.runOnIdle { owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.RESUMED }
        compose.setContent {
            androidx.compose.runtime.CompositionLocalProvider(androidx.lifecycle.compose.LocalLifecycleOwner provides owner) {
                val result = edenGuideInspection(entry, device, null, 0, selected.value,
                    inspect = { "Example" },
                    checkCopy = {
                        reads.incrementAndGet()
                        failure.get()?.let { throw it }
                    })
                if (result != null) {
                    androidx.compose.material3.Text(result.copyIssue?.text()
                        ?: label(if (selected.value) R.string.eden_ready else R.string.eden_prepare))
                }
            }
        }
        fun waitFor(id: Int) = compose.waitUntil(5_000) {
            compose.onAllNodesWithText(label(id)).fetchSemanticsNodes().isNotEmpty()
        }
        waitFor(R.string.eden_prepare)
        assertEquals(0, reads.get())
        compose.runOnIdle { selected.value = true }
        waitFor(R.string.eden_ready)
        assertTrue(reads.get() > 0)
        fun returnToGuide(problem: Exception?) = compose.runOnIdle {
            owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.STARTED
            failure.set(problem)
            owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.RESUMED
        }
        returnToGuide(AppFailure(Problem(msg(R.string.eden_conflict))))
        waitFor(R.string.eden_conflict)
        button(R.string.eden_ready).assertDoesNotExist()
        returnToGuide(SecurityException("Expired grant"))
        waitFor(R.string.eden_recheck_copy)
        button(R.string.eden_ready).assertDoesNotExist()
        returnToGuide(null)
        waitFor(R.string.eden_ready)
        button(R.string.eden_conflict).assertDoesNotExist()
        button(R.string.eden_recheck_copy).assertDoesNotExist()
        compose.runOnIdle { owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.DESTROYED }
    }

    @Test fun aNarrowedListKeepsItsClearButtonWhenTheLastFilteredRecordIsForgotten() {
        val count = mutableStateOf(5)
        val query = mutableStateOf("old game")
        compose.setContent {
            EdenFilter(count.value, 4, query.value, R.string.search_games) { query.value = it }
        }
        compose.runOnIdle { count.value = 4 }
        compose.onNodeWithContentDescription(label(R.string.clear_search)).assertIsDisplayed().performClick()
        compose.runOnIdle { assertEquals("", query.value) }
        compose.onNodeWithContentDescription(label(R.string.search_games)).assertDoesNotExist()
        compose.runOnIdle { count.value = 5 }
        compose.onNodeWithContentDescription(label(R.string.search_games)).assertIsDisplayed()
    }

    @Test fun pastedSuffixesCannotDisappearBehindWhitespaceAndSelectAnotherGame() {
        val title = mutableStateOf("Game")
        val id = mutableStateOf("01DD000000001000")
        val version = mutableStateOf("1.0.0")
        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                EdenGameFields(title.value, id.value, version.value,
                    { title.value = it }, { id.value = it }, { version.value = it })
            }
        }
        val inputs = compose.onAllNodes(hasSetTextAction())
        fun invalid() = compose.runOnIdle { assertNull(EdenTitle.create(title.value, id.value, version.value)) }
        inputs[2].performTextReplacement("1.0.0" + " ".repeat(48) + "+ DLC")
        invalid()
        inputs[2].performTextReplacement("1.0.0")
        inputs[1].performTextReplacement("01DD000000001000         X")
        invalid()
        inputs[1].performTextReplacement("01DD000000001000")
        inputs[0].performTextReplacement("Game" + " ".repeat(170) + "Deluxe")
        invalid()
        inputs[0].performTextReplacement("Game Deluxe")
        compose.runOnIdle { assertNotNull(EdenTitle.create(title.value, id.value, version.value)) }
    }

    @Test fun manualDetailsAllowDpadAndKeyboardNavigationWithoutChangingValues() {
        val title = mutableStateOf("")
        val id = mutableStateOf("")
        val version = mutableStateOf("")
        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                EdenGameFields(title.value, id.value, version.value,
                    { title.value = it }, { id.value = it }, { version.value = it })
            }
        }
        val inputs = compose.onAllNodes(hasSetTextAction())
        val first = inputs[0]
        val second = inputs[1]
        val third = inputs[2]
        first.performTextInput("Test A")
        first.performKeyInput { pressKey(Key.DirectionDown) }
        second.assertIsFocused()
        second.performTextInput("01DD")
        compose.onNodeWithText("4 / 16").assertExists()
        second.performKeyInput { pressKey(Key.Tab) }
        third.assertIsFocused()
        button(R.string.eden_bad_id).assertExists()
        third.performTextInput("1".repeat(49))
        third.performKeyInput { pressKey(Key.DirectionUp) }
        second.assertIsFocused()
        button(R.string.eden_bad_revision).assertExists()
        second.performTextReplacement("01DD000000001000")
        second.performImeAction()
        third.assertIsFocused()
        third.performTextReplacement("1.0.0")
        third.performImeAction()
        button(R.string.eden_bad_revision).assertDoesNotExist()
        button(R.string.eden_bad_id).assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(EdenTitle("Test A", "01DD000000001000", "1.0.0"), EdenTitle.create(title.value, id.value, version.value))
        }
    }

    @Test fun anUnconfirmedSelectionCannotBeRecordedEitherWayButHelpAndExitStillWork() {
        status.value = EdenTestStatus.MISMATCH
        screen()
        button(R.string.eden_different).assertExists()
        button(R.string.worked).assertIsNotEnabled()
        button(R.string.had_issue).assertIsNotEnabled()
        button(R.string.eden_issue_review).performScrollTo().performClick()
        help().assertExists()
        helpAction(R.string.eden_save_issue).assertDoesNotExist()
        help().performScrollToNode(hasText(label(R.string.report_problem)))
        helpAction(R.string.report_problem).performClick()
        help().performScrollToNode(hasText(label(R.string.untested)))
        helpAction(R.string.untested).performClick()
        compose.runOnIdle { assertEquals(1, reports); assertEquals(1, left); assertTrue(saved.isEmpty()) }
    }

    @Test fun reportingHidesLaunchHelpUntilTheDraftClosesWithoutRecordingAnIssue() {
        val restore = androidx.compose.ui.test.junit4.StateRestorationTester(compose)
        restore.setContent {
            val reporting = androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
            Column(Modifier.verticalScroll(rememberScrollState())) {
                EdenResultActions(EdenTestStatus.READY, false, "example.zip", { saved.add(it) }, { left++ },
                    report = { reporting.value = true }, reportOpen = reporting.value)
            }
            if (reporting.value) ReportDialog(ReportArea.LAUNCH, null) { reporting.value = false }
        }
        button(R.string.had_issue).performScrollTo().performClick()
        help().performScrollToNode(hasText(label(R.string.report_problem)))
        helpAction(R.string.report_problem).performClick()
        help().assertDoesNotExist()
        compose.onNodeWithTag("report-problem").performTextInput("The title screen froze")
        restore.emulateSavedInstanceStateRestore()
        help().assertDoesNotExist()
        compose.onNodeWithTag("report-problem").assertTextContains("The title screen froze")
        compose.onNodeWithContentDescription(label(R.string.close)).performClick()
        button(R.string.report_discard_action).performClick()
        compose.onNodeWithTag("report-problem").assertDoesNotExist()
        help().assertExists()
        help().performScrollToNode(hasText(label(R.string.untested)))
        helpAction(R.string.untested).performClick()
        compose.runOnIdle { assertEquals(1, left); assertTrue(saved.isEmpty()) }
    }

    @Test fun anIssueRequiresExplicitConfirmationAndCancelPreservesTheLastResult() {
        screen()
        button(R.string.had_issue).performScrollTo().performClick()
        help().assertExists()
        compose.onNodeWithText("example.zip").assertExists()
        button(R.string.eden_launch_storage).assertExists()
        compose.onNodeWithContentDescription(label(R.string.close)).performClick()
        help().assertDoesNotExist()
        compose.runOnIdle { assertTrue(saved.isEmpty()); assertEquals(0, left) }
        button(R.string.had_issue).performClick()
        help().performScrollToNode(hasText(label(R.string.eden_save_issue)))
        helpAction(R.string.eden_save_issue).performClick()
        help().assertDoesNotExist()
        compose.runOnIdle { assertEquals(listOf(DriverVerdict.ISSUES), saved); assertEquals(0, reports) }
    }

    @Test fun systemDoesNotSuggestSwitchingToItselfAndAnInterruptedTestDoesNotSave() {
        screen(filename = null)
        button(R.string.had_issue).performScrollTo().performClick()
        help().performScrollToNode(hasText(label(R.string.eden_restart)))
        button(R.string.eden_launch_retry).assertDoesNotExist()
        help().performScrollToNode(hasText(label(R.string.untested)))
        helpAction(R.string.untested).performClick()
        compose.runOnIdle { assertTrue(saved.isEmpty()); assertEquals(1, left) }
    }

    @Test fun recheckCanUnlockBothResultsAndBusyCannotSubmitTwice() {
        status.value = EdenTestStatus.MISMATCH
        screen()
        compose.runOnIdle { status.value = EdenTestStatus.READY; busy.value = true }
        button(R.string.had_issue).assertIsNotEnabled()
        button(R.string.worked).assertIsNotEnabled()
        compose.runOnIdle { busy.value = false }
        button(R.string.had_issue).assertIsEnabled()
        button(R.string.worked).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(listOf(DriverVerdict.WORKS), saved) }
    }

    @Test fun anUnavailableZipCanBeRetriedButAReplacedZipNeedsAReview() {
        val stale = mutableStateOf(false)
        var retries = 0
        compose.setContent {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                EdenInspectionFailure(msg(if (stale.value) R.string.stale_entry else R.string.unreadable_file),
                    stale.value, false, { retries++ }, { left++ }, { reports++ })
            }
        }
        button(R.string.try_again).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, retries); stale.value = true }
        button(R.string.try_again).assertDoesNotExist()
        button(R.string.review_driver).performScrollTo().performClick()
        button(R.string.report_problem).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, left); assertEquals(1, reports); assertTrue(saved.isEmpty()) }
    }
}
