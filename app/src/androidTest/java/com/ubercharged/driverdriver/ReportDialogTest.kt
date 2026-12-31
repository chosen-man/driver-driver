package com.ubercharged.driverdriver

import android.content.ActivityNotFoundException
import android.content.ContextWrapper
import android.content.Intent
import android.view.KeyEvent
import androidx.compose.ui.input.key.Key
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReportDialogTest {
    @get:Rule val compose = createComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private fun label(id: Int) = app.getString(id)
    private fun tap(id: Int) {
        val action = compose.onNodeWithText(label(id)).performScrollTo()
        // IME animation can move the form while a coordinate tap is in flight.
        // Exercise the same accessibility action after scrolling to each enabled control.
        action.assertIsEnabled().performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    }
    private val opened = mutableStateOf(true)
    private val launches = mutableListOf<Intent>()
    private val copied = mutableListOf<String>()
    private var clipboardAllowed = true
    private var unavailable = false

    @Composable
    private fun Fixture(area: ReportArea = ReportArea.HANDOFF) {
        val parent = LocalContext.current
        val testContext = remember(parent) {
            object : ContextWrapper(parent) {
                override fun startActivity(intent: Intent) {
                    if (unavailable) throw ActivityNotFoundException()
                    launches += intent
                }
            }
        }
        CompositionLocalProvider(LocalContext provides testContext) {
            if (opened.value) ReportDialog(area, "Adreno 740", copy = { clipboardAllowed && copied.add(it) }) { opened.value = false }
        }
    }

    @Test fun keyboardAndDpadCanLeaveBothFieldsWithoutEditingOrOptingIn() {
        compose.setContent { Fixture() }
        val summary = compose.onNodeWithTag("report-problem")
        val steps = compose.onNodeWithTag("report-steps")
        val device = compose.onNodeWithText(label(R.string.report_include_device))
        summary.performTextInput("Kept blank lines\n\nSecond line")
        summary.performKeyInput { pressKey(Key.Tab) }
        summary.assertTextContains("Kept blank lines\n\nSecond line")
        steps.assertIsFocused()
        steps.performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.Tab) } }
        summary.assertIsFocused()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        fun dpad(code: Int) {
            val now = android.os.SystemClock.uptimeMillis()
            for (action in listOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) {
                instrumentation.sendKeySync(KeyEvent(now, now, action, code, 0, 0, -1, 0, 0,
                    android.view.InputDevice.SOURCE_DPAD))
            }
            compose.waitForIdle()
        }
        dpad(KeyEvent.KEYCODE_DPAD_DOWN)
        steps.assertIsFocused()
        dpad(KeyEvent.KEYCODE_DPAD_UP)
        summary.assertIsFocused()
        dpad(KeyEvent.KEYCODE_DPAD_DOWN)
        dpad(KeyEvent.KEYCODE_DPAD_DOWN)
        device.assertIsFocused().assertIsOff()
        dpad(KeyEvent.KEYCODE_DPAD_DOWN)
        compose.onNodeWithText(label(R.string.report_review)).assertIsFocused()
        assertTrue(launches.isEmpty())
        assertTrue(copied.isEmpty())
    }

    @Test fun reviewIsExplicitAndOnlyTheUserApprovedDraftLeavesTheApp() {
        compose.setContent { Fixture() }
        compose.onNodeWithText(label(R.string.report_review)).assertIsNotEnabled()
        compose.onNodeWithTag("report-problem").performTextInput("Copy stopped at 50% & #1 + test")
        compose.onNodeWithTag("report-steps").performTextInput("Café = ZIP?")
        tap(R.string.report_review)
        assertTrue(launches.isEmpty())
        tap(R.string.github_review)
        val intent = compose.runOnIdle { launches.single() }
        assertEquals(Intent.ACTION_VIEW, intent.action)
        val uri = requireNotNull(intent.data)
        assertEquals("https", uri.scheme)
        assertEquals("github.com", uri.host)
        assertEquals("/chosen-man/driver-driver/issues/new", uri.path)
        assertEquals(setOf("title", "body"), uri.queryParameterNames)
        val body = requireNotNull(uri.getQueryParameter("body"))
        assertTrue(body.contains("Copy stopped at 50% & #1 + test"))
        assertTrue(body.contains("Café = ZIP?"))
        assertFalse(body.contains("Adreno"))
        assertFalse(body.contains("Android API"))
        assertTrue(body.contains(label(R.string.eden_title)))
        compose.onNodeWithText(body).assertExists()
        assertNull(intent.clipData)
        assertNull(intent.extras)
        tap(R.string.report_email)
        val mail = compose.runOnIdle { launches.last() }
        assertEquals(Intent.ACTION_SENDTO, mail.action)
        assertEquals("mailto", mail.data?.scheme)
        assertEquals(REPORT_EMAIL, mail.data?.schemeSpecificPart?.substringBefore('?'))
        assertEquals(body, mail.getStringExtra(Intent.EXTRA_TEXT))
        assertEquals(uri.getQueryParameter("title"), mail.getStringExtra(Intent.EXTRA_SUBJECT))
        assertNull(mail.clipData)
        assertFalse(mail.hasExtra(Intent.EXTRA_STREAM))
        assertTrue(copied.isEmpty())
        tap(R.string.report_copy)
        compose.runOnIdle {
            assertEquals(uri.getQueryParameter("title") + "\n\n" + body, copied.single())
            assertEquals(2, launches.size)
        }
    }

    @Test fun anUnavailableAppKeepsTheDraftAndDiscardRequiresConfirmation() {
        compose.setContent { Fixture(ReportArea.APP) }
        compose.onNodeWithTag("report-problem").performTextInput("Still waiting")
        val toggle = compose.onNodeWithText(label(R.string.report_include_device))
        toggle.assertIsOff()
        tap(R.string.report_include_device)
        toggle.assertIsOn()
        tap(R.string.report_review)
        compose.onNodeWithText("Adreno 740", substring = true).assertExists()
        unavailable = true
        tap(R.string.github_review)
        compose.onNodeWithText(label(R.string.report_failed)).assertExists()
        compose.onNodeWithContentDescription(label(R.string.report_edit)).performClick()
        compose.onNodeWithTag("report-problem").assertTextContains("Still waiting")
        compose.onNodeWithContentDescription(label(R.string.close)).performClick()
        compose.onNodeWithText(label(R.string.report_keep)).performClick()
        compose.onNodeWithText(label(R.string.report_discard)).assertDoesNotExist()
        toggle.assertIsOn()
        tap(R.string.report_review)
        compose.onNodeWithText("Adreno 740", substring = true).assertExists()
        compose.onNodeWithContentDescription(label(R.string.close)).performClick()
        compose.onNodeWithText(label(R.string.report_discard_action)).performClick()
        compose.onNodeWithTag("report-problem").assertDoesNotExist()
        assertTrue(launches.isEmpty())
        compose.runOnIdle { opened.value = true }
        compose.onNodeWithText(label(R.string.report_review)).assertIsNotEnabled()
        compose.onNodeWithText("Still waiting").assertDoesNotExist()
    }

    @Test fun reviewAndOptInSurviveStateRestorationWithoutResending() {
        val restore = StateRestorationTester(compose)
        restore.setContent { Fixture() }
        compose.onNodeWithTag("report-problem").performTextInput("Lost selection")
        compose.onNodeWithTag("report-steps").performTextInput("Returned from Eden")
        tap(R.string.report_include_device)
        tap(R.string.report_review)
        restore.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Returned from Eden", substring = true).assertExists()
        compose.onNodeWithText("Adreno 740", substring = true).assertExists()
        compose.onNodeWithContentDescription(label(R.string.report_edit)).performClick()
        compose.onNodeWithTag("report-problem").assertTextContains("Lost selection")
        compose.onNodeWithTag("report-steps").assertTextContains("Returned from Eden")
        assertTrue(launches.isEmpty())
    }

    @Test fun longNonLatinDraftUsesAnExplicitPasteActionWithoutDroppingText() {
        val text = "再現手順 🎮 ".repeat(80)
        compose.setContent { Fixture() }
        compose.onNodeWithTag("report-problem").performTextInput(text)
        tap(R.string.report_review)
        compose.onNodeWithText(label(R.string.report_long)).assertExists()
        assertTrue(launches.isEmpty())
        tap(R.string.report_copy_github)
        val web = compose.runOnIdle { launches.single() }
        assertEquals(setOf("title"), requireNotNull(web.data).queryParameterNames)
        assertTrue(web.dataString!!.length < ProblemReport.LINK_LIMIT)
        val pasted = compose.runOnIdle { copied.single() }
        assertTrue(pasted.startsWith(text.trim() + "\n\n"))
        compose.onNodeWithText(pasted).assertExists()
        tap(R.string.report_copy_email)
        val mail = compose.runOnIdle { launches.last() }
        assertEquals(listOf(pasted, pasted), copied)
        assertFalse(mail.hasExtra(Intent.EXTRA_TEXT))
        assertFalse(mail.dataString!!.contains("&body="))
        assertEquals(web.data!!.getQueryParameter("title"), mail.getStringExtra(Intent.EXTRA_SUBJECT))
        compose.onNodeWithContentDescription(label(R.string.report_edit)).performClick()
        compose.onNodeWithTag("report-problem").assertTextContains(text)
    }

    @Test fun refreshReportOnlyContainsTypedTextAndTheVisibleAppContext() {
        compose.setContent { Fixture(ReportArea.REFRESH) }
        val problem = compose.onNodeWithTag("report-problem")
        problem.performTextInput("  ")
        compose.onNodeWithText(label(R.string.report_review)).assertIsNotEnabled()
        problem.performTextReplacement("Refresh stalled")
        tap(R.string.report_review)
        tap(R.string.github_review)
        val data = compose.runOnIdle { requireNotNull(launches.single().data) }
        assertEquals("[Driver Driver] Refresh stalled", data.getQueryParameter("title"))
        assertEquals("Refresh stalled\n\nDriver Driver " + BuildConfig.VERSION_NAME + " · " +
            label(R.string.refresh_drivers), data.getQueryParameter("body"))
        assertFalse(data.toString().contains("Autopilot"))
        compose.onNodeWithContentDescription(label(R.string.report_edit)).performClick()
        tap(R.string.report_include_device)
        tap(R.string.report_review)
        tap(R.string.github_review)
        val body = compose.runOnIdle { requireNotNull(launches.last().data?.getQueryParameter("body")) }
        assertTrue(body.contains("Adreno 740"))
        assertFalse(body.contains(android.os.Build.FINGERPRINT))
        assertFalse(body.contains("content://"))
        assertFalse(body.contains("file://"))
        assertFalse(body.contains("https://"))
    }

    @Test fun clipboardRefusalDoesNotOpenAnEmptyDraftOrLoseLongInput() {
        clipboardAllowed = false
        compose.setContent { Fixture(ReportArea.APP) }
        val text = "x".repeat(ProblemReport.FIELD_LIMIT)
        compose.onNodeWithTag("report-problem").performTextInput(text + "extra")
        tap(R.string.report_review)
        tap(R.string.report_copy_github)
        tap(R.string.report_copy_email)
        compose.runOnIdle { assertTrue(launches.isEmpty()); assertTrue(copied.isEmpty()) }
        compose.onNodeWithContentDescription(label(R.string.report_edit)).performClick()
        compose.onNodeWithTag("report-problem").assertTextContains(text)
    }
}
