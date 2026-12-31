package com.ubercharged.driverdriver

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NavigationLanguageTest {
    @get:Rule val compose = createComposeRule()

    @Test fun everyDestinationHasItsOwnTranslatedLabelAndSelectsTheCorrectTab() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val state = mutableStateOf(Destination.DRIVERS)
        val compact = mutableStateOf(true)
        fun contextFor(tag: String) = app.createConfigurationContext(
            Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
        )
        val localized = mutableStateOf(contextFor("de"))
        compose.setContent {
            val context = localized.value
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides context.resources.configuration) {
                if (compact.value) CompactDestinations(state.value, { state.value = it })
                else {
                    val width = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() }
                    DriverHeader(state.value, headerBrandWidth(width), { state.value = it }, {}, {}, {}, {})
                }
            }
        }
        val labels = mapOf(Destination.DRIVERS to R.string.drivers, Destination.LIBRARY to R.string.my_drivers, Destination.GAMES to R.string.games)
        for (tag in supportedLanguages.keys) {
            val ctx = contextFor(tag)
            compose.runOnIdle {
                localized.value = ctx
                compact.value = ctx.resources.configuration.screenWidthDp < 820 || tag == "de"
            }
            labels.forEach { (tab, id) ->
                val label = ctx.getString(id)
                compose.onNodeWithText(label).performClick()
                // The selected item can be replaced while the navigation bar animates.
                compose.onNodeWithText(label).assertIsSelected()
                compose.runOnIdle { assertEquals(tab, state.value) }
            }
        }
    }

    @Test fun recoveryCanLogAProblemOrFinishWithoutAnotherDialog() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        var finishes = 0
        var notes = 0
        var transitions = 0
        compose.setContent {
            OutcomeDialog(
                step = TourStep.RECOVERY, canLog = true, onBack = {},
                onOutcome = { _, _ -> transitions++ }, onAnother = {},
                onSkip = { finishes++ }, onLog = { notes++ },
            )
        }
        compose.onNodeWithText(app.getString(R.string.finish)).performClick()
        compose.runOnIdle {
            assertEquals(1, finishes)
            assertEquals(0, transitions)
            assertEquals(0, notes)
        }
        compose.onNodeWithText(app.getString(R.string.log_test)).performClick()
        compose.runOnIdle {
            assertEquals(1, notes)
            assertEquals(1, finishes)
        }
    }

    @Test fun switchingLanguageDuringQuotaBackoffKeepsOnlyTheSelectedSavedFile() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "tour-" + java.util.UUID.randomUUID()
        val context = object : android.content.ContextWrapper(app) {
            override fun getSharedPreferences(key: String, mode: Int) = app.getSharedPreferences(name, mode)
        }
        val repo = "StevenMXZ/Adreno-Tools-Drivers"
        val asset = DriverAsset(1, "Turnip-A740.zip", "https://github.com/$repo/releases/download/v1/Turnip-A740.zip",
            123L, 0, "d".repeat(64))
        val release = DriverRelease(repo, "StevenMXZ", "v1", "Turnip", "", "https://github.com/$repo/releases/tag/v1",
            false, listOf(asset))
        val file = SavedDriver(asset, "StevenMXZ", "Turnip", release.htmlUrl, "content://fixture/1")
        val preferences = AppPreferences(context)
        val mode = AppMode.ADVANCED
        val health = mutableStateOf(FileCheck.PRESENT)
        val state = mutableStateOf(DriverUiState(loadingState = LoadingState.READY,
            sources = DriverCatalog.curated, releases = listOf(release), library = listOf(file),
            sourceErrors = mapOf(repo to githubProblem(429))))
        val spanish = app.createConfigurationContext(
            Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag("es")) }
        )
        lateinit var guide: LiveGuide
        try {
            preferences.saveTour(mode, TourStep.IMPORT.name, asset.archiveKey)
            compose.setContent {
                CompositionLocalProvider(LocalContext provides spanish, LocalConfiguration provides spanish.resources.configuration) {
                    guide = rememberLiveGuide(mode, preferences, state.value, DeviceProfile("Adreno 740", 7),
                        mapOf(asset.archiveKey to health.value), folderReady = true, observersReady = true, paused = true,
                        onFinish = {}, onRetry = {}, onNotes = {}, onDownload = { error("Unexpected transfer") }, onDrivers = {})
                }
            }
            compose.runOnIdle {
                assertEquals(GuideAction.INSTALL, guide.action)
                assertEquals(asset.archiveKey, guide.pick?.asset?.archiveKey)
                health.value = FileCheck.CHANGED
            }
            compose.runOnIdle {
                assertEquals(GuideAction.NO_MATCH, guide.action)
                health.value = FileCheck.PRESENT
                state.value = state.value.copy(library = emptyList())
            }
            compose.runOnIdle { assertEquals(GuideAction.NO_MATCH, guide.action) }
        } finally {
            app.deleteSharedPreferences(name)
        }
    }

    @Test fun removingAndUndoingASavedReportRequiresNoNetwork() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "reports-" + java.util.UUID.randomUUID()
        val context = object : android.content.ContextWrapper(app) {
            override fun getSharedPreferences(key: String, mode: Int) = app.getSharedPreferences(name, mode)
        }
        val prefs = context.getSharedPreferences("reports", 0)
        val label = "Offline game · Eden"
        val remove = app.getString(R.string.remove_report) + " · " + label
        prefs.edit().putString("one", label).putString("two", "Keep me").apply()
        val session = GameSession()
        try {
            compose.setContent {
                CompositionLocalProvider(LocalContext provides context) {
                    GameReportsScreen(session, emptyList(), {}, "Virtual GPU", emptyList(), { _, _, _, _ -> }, { _, _ -> })
                }
            }
            val list = compose.onNodeWithTag("game-reports")
            compose.waitUntil(5_000) {
                compose.onAllNodesWithText(app.getString(R.string.saved_reports)).fetchSemanticsNodes().isNotEmpty()
            }
            list.performScrollToNode(hasContentDescription(remove))
            compose.onNodeWithContentDescription(remove).performClick()
            compose.waitUntil(5_000) { compose.onAllNodesWithText(app.getString(R.string.undo)).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(app.getString(R.string.undo)).assertExists()
            compose.runOnIdle { assertEquals(setOf("two"), prefs.all.keys) }
            compose.onNodeWithText(app.getString(R.string.undo)).performClick()
            compose.waitUntil(5_000) { label == prefs.getString("one", null) }
            compose.runOnIdle { assertEquals(label, prefs.getString("one", null)) }
            list.performScrollToNode(hasText(label))
            compose.onNodeWithText(label).assertExists()
        } finally { app.deleteSharedPreferences(name) }
    }

    @Test fun editingQueryCancelsTheOldRequestAndDiscardsTheEarlierGameList() {
        val session = GameSession()
        val task = kotlinx.coroutines.Job()
        session.pending = task
        session.games.value = listOf(CommunityGame("id", "Earlier title", "", 0))
        session.searched.value = true
        compose.setContent {
            GameReportsScreen(session, emptyList(), {}, "Virtual GPU", emptyList(), { _, _, _, _ -> }, { _, _ -> })
        }
        compose.onNode(hasSetTextAction()).performTextInput("Updated")
        compose.runOnIdle {
            assertEquals(true, task.isCancelled)
            assertEquals(null, session.pending)
            assertEquals("Updated", session.query.value)
            assertEquals(false, session.searched.value)
            assertEquals(emptyList<CommunityGame>(), session.games.value)
        }
    }

    @Test fun edenProfilesAreReachableAfterSearchAndInEdenReportsOnSupportedAndroid() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val session = GameSession()
        session.searched.value = true
        val game = CommunityGame("example", "Lab game", "Switch", 1, platform = EdenReports.PLATFORM)
        session.games.value = listOf(game)
        compose.setContent {
            GameReportsScreen(session, emptyList(), {}, "Virtual GPU", emptyList(), { _, _, _, _ -> }, { _, _ -> })
        }
        fun checkEntry(visible: Boolean) {
            val entry = compose.onNodeWithText(app.getString(R.string.eden_title))
            if (android.os.Build.VERSION.SDK_INT >= 30 && visible) entry.assertExists()
            else entry.assertDoesNotExist()
        }
        checkEntry(true)
        compose.runOnIdle { session.selected.value = game }
        checkEntry(false)
        compose.runOnIdle { session.edenOnly.value = true }
        checkEntry(true)
    }

    @Test fun aReportCannotOfferAnArchiveThatContradictsEitherGpu() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val local = mutableStateOf("Adreno 740")
        val session = GameSession()
        val file = DriverAsset(1, "turnip-A7xx.zip", "https://github.com/example/files/releases/download/v1/turnip-A7xx.zip", 1, 2)
        val release = DriverRelease("example/files", "Example", "v1", "v1", "", "", false, listOf(file))
        val row = CommunityReport("m", "Example device", "Mali-G720 MP7", "Eden", "Good", "", "", "",
            gameTitle = "Example game", reportedDriver = "[Example] Turnip|||" + file.name)
        session.showShared(row)
        compose.setContent {
            GameReportsScreen(session, emptyList(), {}, local.value, listOf(release), { _, _, _, _ -> }, { _, _ -> })
        }
        val list = compose.onNodeWithTag("game-reports")
        val download = app.getString(R.string.download_named, file.name)
        fun noShortcut() {
            list.performScrollToNode(hasText(app.getString(R.string.original_report)))
            compose.onNodeWithText(download).assertDoesNotExist()
            compose.onNodeWithText(app.getString(R.string.save_for_game)).assertDoesNotExist()
        }
        noShortcut()
        compose.runOnIdle { session.showShared(row.copy(gpu = "Adreno 740")) }
        list.performScrollToNode(hasText(download))
        compose.onNodeWithText(download).assertExists()
        compose.runOnIdle { local.value = "Mali-G720" }
        noShortcut()
    }

    @Test fun aFinishedFilterWithNoMatchesCanReturnToAllReports() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val session = GameSession().apply {
            selected.value = CommunityGame("id", "Testing", "Switch", 1)
            sameGpu.value = true
            total.intValue = 1
            reports.value = listOf(CommunityReport("test", "Other device", "Adreno 650", "Eden", "", "",
                "2026-12-01T01:23:45Z", ""))
        }
        compose.setContent {
            GameReportsScreen(session, emptyList(), {}, "Adreno 740", emptyList(), { _, _, _, _ -> }, { _, _ -> })
        }
        val all = app.getString(R.string.all_reports)
        compose.onNodeWithTag("game-reports").performScrollToNode(hasText(all))
        compose.onNodeWithText(app.getString(R.string.more_reports)).assertDoesNotExist()
        compose.onNodeWithText(all).performClick()
        compose.runOnIdle { assertEquals(false, session.sameGpu.value) }
        compose.onNodeWithTag("game-reports").performScrollToNode(hasText("Other device"))
        compose.onNodeWithText("Other device").assertExists()
    }
}
