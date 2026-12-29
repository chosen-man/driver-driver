package com.ubercharged.driverdriver

import android.content.res.Configuration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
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
                compose.onNodeWithText(ctx.getString(id)).performClick().assertIsSelected()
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
}
