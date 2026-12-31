package com.ubercharged.driverdriver

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CatalogIssuesTest {
    @get:Rule val compose = createComposeRule()
    private val app: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private fun button(id: Int) = compose.onNodeWithText(app.getString(id))
    private val primary = DriverCatalog.starter.first()
    private val secondary = DriverCatalog.starter[1]
    private val state = mutableStateOf(DriverUiState(
        loadingState = LoadingState.READY, sources = DriverCatalog.starter,
        sourceErrors = mapOf(primary.repo to Problem(msg(R.string.network_unavailable), true)),
        deviceProfile = "Adreno 740", destinationName = "Drivers",
    ))
    private val retries = mutableListOf<Set<String>?>()
    private var signIns = 0
    private var reports = 0
    private fun screen() = compose.setContent {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            DeviceOverview(state.value, false, true, false, state.value.sources.size, {}, {}, {})
            CatalogIssues(state.value, false, { signIns++ }, { retries.add(it) }, { reports++ })
        }
    }

    @Test @androidx.test.filters.SdkSuppress(minSdkVersion = 29)
    fun aSameSizeFileReplacementIsDetectedWhenTheGuideResumes() {
        val creator = "Guide-" + java.util.UUID.randomUUID().toString().take(10)
        val data = ByteArray(2048) { (it % 251).toByte() }
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(data).joinToString("") { "%02x".format(it) }
        val asset = DriverAsset(43, "guide.zip", "https://github.com/Test/Files/releases/download/v1/guide.zip",
            data.size.toLong(), 1, digest)
        val saved = DriverDownloader(app) { data.inputStream() }.download(downloadsFolder(), creator, asset)
        val uri = android.net.Uri.parse(saved.uri)
        try {
            val entry = SavedDriver(asset, creator, "Guide", "", documentUri = saved.uri)
            val owner = object : androidx.lifecycle.LifecycleOwner {
                override val lifecycle = androidx.lifecycle.LifecycleRegistry(this)
            }
            compose.runOnIdle { owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.RESUMED }
            compose.setContent {
                CompositionLocalProvider(androidx.lifecycle.compose.LocalLifecycleOwner provides owner,
                    LocalArchiveChecks provides mapOf(asset.archiveKey to FileCheck.PRESENT)) {
                    InstallDialog(entry, onDismiss = {})
                }
            }
            fun waitFor(id: Int) = compose.waitUntil(5_000) {
                compose.onAllNodesWithText(app.getString(id)).fetchSemanticsNodes().isNotEmpty()
            }
            // The fixture is intentionally inert. It passes the checksum but isn't an installable ZIP.
            waitFor(R.string.invalid_package)
            compose.runOnIdle { owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.STARTED }
            compose.waitForIdle()
            app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(ByteArray(data.size)) }
            assertEquals(FileCheck.PRESENT, checkArchive(app, entry, deep = false))
            compose.runOnIdle { owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.RESUMED }
            waitFor(R.string.copy_changed)
            button(R.string.invalid_package).assertDoesNotExist()
            // A paused activity may not draw a single frame before Android resumes it.
            app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(data) }
            compose.runOnIdle {
                owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.STARTED
                owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.RESUMED
            }
            waitFor(R.string.invalid_package)
            button(R.string.copy_changed).assertDoesNotExist()
            compose.runOnIdle { owner.lifecycle.currentState = androidx.lifecycle.Lifecycle.State.DESTROYED }
        } finally {
            app.contentResolver.delete(uri, null, null)
        }
    }

    @Test fun disconnectedFileStopsAnOpenInstallGuideUntilItIsCheckedAgain() {
        val asset = DriverAsset(42, "guide.zip", "https://github.com/Test/Files/releases/download/v1/guide.zip", 12, 1)
        val entry = SavedDriver(asset, "Test", "Guide", "")
        val status = mutableStateOf(FileCheck.DISCONNECTED)
        compose.setContent {
            CompositionLocalProvider(LocalArchiveChecks provides mapOf(asset.archiveKey to status.value)) {
                InstallDialog(entry, onDismiss = {})
            }
        }
        button(R.string.storage_disconnected).assertExists()
        button(R.string.review_or_replace).assertDoesNotExist()
        compose.runOnIdle { status.value = FileCheck.PRESENT }
        // Even a healthy-looking status must rerun the check. This fixture has no file.
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText(app.getString(R.string.unreadable_file)).fetchSemanticsNodes().isNotEmpty()
        }
        button(R.string.storage_disconnected).assertDoesNotExist()
        compose.runOnIdle { status.value = FileCheck.CHANGED }
        button(R.string.copy_changed).assertExists()
        button(R.string.unreadable_file).assertDoesNotExist()
        for (state in listOf(FileCheck.MISSING, FileCheck.UNREADABLE)) {
            compose.runOnIdle { status.value = state }
            button(R.string.copy_changed).assertDoesNotExist()
            button(R.string.unreadable_file).assertExists()
        }
        compose.runOnIdle { status.value = FileCheck.DISCONNECTED }
        button(R.string.storage_disconnected).assertExists()
        button(R.string.unreadable_file).assertDoesNotExist()
    }

    @Test fun oneFailureNamesTheCreatorAndReasonAndOnlyRetriesThatSource() {
        screen()
        compose.onNodeWithText(app.getString(R.string.checked_partial, 3, 4)).assertExists()
        compose.onNodeWithText(primary.displayName).assertExists()
        button(R.string.network_unavailable).assertExists()
        button(R.string.try_again).performScrollTo().performClick()
        button(R.string.details).assertDoesNotExist()
        button(R.string.report_problem).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(listOf(setOf(primary.repo)), retries)
            assertEquals(1, reports)
            state.value = state.value.copy(loadingState = LoadingState.LOADING)
        }
        button(R.string.try_again).assertIsNotEnabled()
    }

    @Test fun quotaAndReadOnlyFolderAreDifferentActionsAndDoNotHideEachOther() {
        val problem = githubProblem(429)
        state.value = state.value.copy(destinationProblem = msg(R.string.storage_read_only),
            sourceErrors = mapOf(primary.repo to problem, secondary.repo to problem))
        screen()
        button(R.string.storage_read_only).assertExists()
        button(R.string.github_limit).assertExists()
        button(R.string.github_signin).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals(1, signIns)
            assertTrue(retries.isEmpty())
            state.value = state.value.copy(githubUser = "example")
        }
        button(R.string.github_signin).assertDoesNotExist()
    }

    @Test fun anOverallFailureWithOlderErrorsStillRetriesTheWholeCatalog() {
        state.value = state.value.copy(loadingState = LoadingState.ERROR)
        screen()
        button(R.string.try_again).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(1, retries.size); assertNull(retries.single()) }
    }
}
