package com.ubercharged.driverdriver

import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.Looper
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.UUID
import org.junit.After
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReportBookmarkTest {
    @get:Rule val compose = createComposeRule()
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val name = "report-bookmark-" + UUID.randomUUID()
    private val disk = app.getSharedPreferences(name, 0)
    @Volatile private var refuseRead = false
    @Volatile private var refuse = false
    @Volatile private var committedOnMain = false
    private val context = object : ContextWrapper(app) {
        override fun getSharedPreferences(key: String, mode: Int): SharedPreferences {
            check(key == "reports")
            return object : SharedPreferences by disk {
                override fun getAll(): MutableMap<String, *> {
                    if (refuseRead) throw IllegalStateException("private test path")
                    return disk.all
                }
                override fun edit(): SharedPreferences.Editor {
                    val writer = disk.edit()
                    return object : SharedPreferences.Editor by writer {
                        override fun putString(key: String, value: String?) = apply { writer.putString(key, value) }
                        override fun commit(): Boolean {
                            if (Looper.myLooper() == Looper.getMainLooper()) committedOnMain = true
                            if (!refuse) return writer.commit()
                            // SharedPreferences publishes the edit to memory before reporting a failure.
                            writer.apply()
                            return false
                        }
                    }
                }
            }
        }
    }

    @After fun cleanup() { app.deleteSharedPreferences(name) }

    private val session = GameSession().apply {
        selected.value = CommunityGame("g", "Example", "", 1)
        reports.value = listOf(CommunityReport("r", "Test phone", "", "Eden", "", "", "", ""))
    }
    private val label = "Example • Test phone • Eden"
    private fun show() {
        compose.setContent {
            CompositionLocalProvider(LocalContext provides context) {
                GameReportsScreen(session, emptyList(), {}, "Virtual GPU", emptyList(), { _, _, _, _ -> }, { _, _ -> })
            }
        }
    }
    private fun waitFor(id: Int) {
        val text = app.getString(id)
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(text).assertExists()
    }
    private fun click(id: Int) {
        // The initial read and each retry run on an I/O thread. Wait for a usable action,
        // including its enabled state, before tapping a button in an already visible row.
        val enabled = hasText(app.getString(id)) and isEnabled()
        compose.waitUntil(5_000) { compose.onAllNodes(enabled).fetchSemanticsNodes().size == 1 }
        compose.onNode(enabled).performClick()
    }
    private fun position() = compose.onNodeWithTag("game-reports")
        .performScrollToNode(hasText(app.getString(R.string.original_report)))

    @Test fun aFailedReadKeepsTheStoredReportAndRetryRestoresItsButton() {
        disk.edit().putString("r", label).apply()
        refuseRead = true
        show()
        waitFor(R.string.report_bookmark_failed)
        compose.onNodeWithText("private test path").assertDoesNotExist()
        refuseRead = false
        click(R.string.retry)
        position()
        waitFor(R.string.remove_report)
        assertEquals(label, disk.getString("r", null))
    }

    @Test fun unsuccessfulSaveOrRemovalKeepsBothTheButtonAndStoredValue() {
        disk.edit().putString("other", "Keep").apply()
        refuse = true
        show()
        position()
        click(R.string.save_report)
        waitFor(R.string.report_bookmark_failed)
        waitFor(R.string.save_report)
        assertFalse(disk.contains("r"))
        refuse = false
        click(R.string.retry)
        waitFor(R.string.remove_report)
        assertEquals(label, disk.getString("r", null))
        refuse = true
        click(R.string.remove_report)
        waitFor(R.string.report_bookmark_failed)
        waitFor(R.string.remove_report)
        assertEquals(label, disk.getString("r", null))
        assertEquals("Keep", disk.getString("other", null))
        assertFalse(committedOnMain)
    }

    @Test fun unsuccessfulUndoOffersRetryWithoutOverwritingANewerBookmark() {
        disk.edit().putString("r", label).apply()
        show()
        position()
        waitFor(R.string.remove_report)
        click(R.string.remove_report)
        waitFor(R.string.undo)
        refuse = true
        click(R.string.undo)
        waitFor(R.string.report_bookmark_failed)
        waitFor(R.string.save_report)
        assertFalse(disk.contains("r"))
        refuse = false
        disk.edit().putString("r", "Newer choice").apply()
        click(R.string.retry)
        waitFor(R.string.remove_report)
        assertEquals("Newer choice", disk.getString("r", null))
        assertFalse(committedOnMain)
    }
}
