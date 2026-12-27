package com.ubercharged.driverdriver

import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

internal enum class GuideAction { CREATORS, CHECKING, FOLDER, NO_MATCH, DOWNLOAD, TRANSFER, INSTALL, RESULT, REVIEW_FOLDER, REVIEW_DRIVER }

// Reconcile against the live folder, WorkManager and library. A bookmark, an unrelated
// worker's success, or an old file behind a reused GitHub link cannot advance the guide.
internal fun guideAction(
    step: TourStep, folder: Boolean?, ready: Boolean, supported: Boolean,
    asset: DriverAsset?, saved: SavedDriver?, health: FileCheck?, busy: Boolean, selected: String?,
): GuideAction = when {
    step in listOf(TourStep.TEST, TourStep.NO_MENU, TourStep.RECOVERY, TourStep.DONE) -> GuideAction.RESULT
    step == TourStep.CREATORS -> GuideAction.CREATORS
    !ready || folder == null -> GuideAction.CHECKING
    !supported -> GuideAction.NO_MATCH
    !folder -> GuideAction.FOLDER
    asset == null || selected != null && selected != asset.archiveKey -> GuideAction.NO_MATCH
    busy -> GuideAction.TRANSFER
    saved?.asset?.archiveKey != asset.archiveKey || saved.documentUri == null -> GuideAction.DOWNLOAD
    health == null -> GuideAction.CHECKING
    saved.checksum == null || !TourStep.canImport(health, false) -> GuideAction.DOWNLOAD
    else -> GuideAction.INSTALL
}

// Keep the old names readable for people who started the previous walkthrough.
internal enum class TourStep {
    INTRO, CREATORS, FOLDER, FILE, IMPORT, HANDOFF, TEST, RECOVERY, NO_MENU, DONE;

    companion object {
        fun forMode(mode: AppMode) = entries.filter { it != CREATORS || mode == AppMode.ADVANCED }
        fun resume(step: String?, mode: AppMode) = when (val saved = forMode(mode).find { it.name == step }) {
            null, INTRO -> if (mode == AppMode.SIMPLE) FOLDER else CREATORS
            HANDOFF -> TEST
            else -> saved
        }
        fun canImport(check: FileCheck?, busy: Boolean) = !busy && check != null && !check.problem && check != FileCheck.NO_HASH
    }
}

internal class LiveGuide(
    val action: GuideAction,
    val pick: SimplePick?,
    val file: SavedDriver?,
    val creatorsDone: () -> Unit,
    val download: (SimplePick) -> Unit,
    val install: () -> Unit,
    val another: () -> Unit,
    val retry: () -> Unit,
    val skip: () -> Unit,
    val review: (SimpleReview?) -> Unit,
    val previous: (() -> Unit)?,
) {
    val needsDownload get() = action == GuideAction.DOWNLOAD || action == GuideAction.TRANSFER
    val needsLibrary get() = action == GuideAction.INSTALL || action == GuideAction.RESULT
}

@Composable
internal fun rememberLiveGuide(
    mode: AppMode, preferences: AppPreferences, state: DriverUiState, detected: DeviceProfile,
    checks: Map<String, FileCheck>, folderReady: Boolean?, observersReady: Boolean,
    onFinish: () -> Unit, onRetry: () -> Unit, onNotes: (SavedDriver) -> Unit,
    onDownload: (SimplePick) -> Unit, onDrivers: () -> Unit,
): LiveGuide {
    var step by remember(mode) { mutableStateOf(TourStep.resume(preferences.tourStep(mode), mode)) }
    var target by remember(mode) { mutableStateOf(preferences.tourKey(mode)) }
    var skipped by rememberSaveable(mode) { mutableStateOf(listOf<String>()) }
    var review by rememberSaveable(mode) { mutableStateOf<SimpleReview?>(null) }
    var verdict by rememberSaveable(mode, target) { mutableStateOf(DriverVerdict.UNTESTED) }
    val pick = remember(state.releases, state.sources, state.sourceErrors, detected, state.library, skipped, target) {
        val releases = state.releases.filter { release ->
            release.htmlUrl !in skipped && (target == null || release.assets.any { it.archiveKey == target })
        }
        SimpleAdvice.recommend(releases, state.sources.filterNot { it.repo in state.sourceErrors }, detected, state.library)
            ?.takeIf { target == null || it.asset.archiveKey == target }
    }
    val entry = state.library.find { it.asset.archiveKey == (target ?: pick?.asset?.archiveKey) }
    val loading = state.loadingState == LoadingState.IDLE || state.loadingState == LoadingState.LOADING
    val action = guideAction(step, folderReady, observersReady && !loading,
        SimpleAdvice.hardware(detected) == SimpleAdvice.Hardware.SUPPORTED, pick?.asset, entry,
        checks[entry?.asset?.archiveKey], pick?.asset?.downloadUrl in state.downloadingUrls, target).reviewing(review)
    fun go(next: TourStep, selected: String? = target) {
        review = null
        target = selected
        step = next
        preferences.saveTour(mode, next.name, selected)
    }
    fun another() {
        (pick?.release?.htmlUrl ?: entry?.releaseUrl)?.let { skipped = skipped + it }
        go(TourStep.FILE, null)
        onDrivers()
    }
    // An existing download goes straight to the highlighted install control. Never
    // run a transfer or launch another app as a side effect of entering the guide.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        if (step == TourStep.HANDOFF) go(TourStep.TEST)
    }
    if ((step == TourStep.IMPORT || step == TourStep.HANDOFF) && action == GuideAction.INSTALL && entry != null) {
        key(entry.asset.archiveKey, entry.documentUri, entry.checksum) {
            InstallDialog(entry, onDismiss = { go(TourStep.FILE) }, onTest = { go(TourStep.TEST) },
                onSkip = onFinish, onAnother = ::another, onLaunched = { go(TourStep.HANDOFF) })
        }
    }
    if (action == GuideAction.RESULT) {
        OutcomeDialog(step, entry != null && verdict != DriverVerdict.UNTESTED,
            onBack = { go(if (step == TourStep.TEST) TourStep.IMPORT else TourStep.TEST) },
            onOutcome = { next, result -> verdict = result; go(next) },
            onAnother = ::another, onSkip = onFinish, onLog = {
                entry?.let { onFinish(); onNotes(it.copy(verdict = verdict)) }
            })
    }
    // SimpleHome handles Back one step at a time. Skip remains explicit in the guide.
    BackHandler(mode == AppMode.ADVANCED) { onFinish() }
    return LiveGuide(action, pick, entry, creatorsDone = { if (step == TourStep.CREATORS) go(TourStep.FOLDER) },
        download = { choice ->
            if (action == GuideAction.DOWNLOAD && choice.asset.archiveKey == pick?.asset?.archiveKey) {
                go(TourStep.FILE, choice.asset.archiveKey)
                onDownload(choice)
            }
        },
        install = { if (action == GuideAction.INSTALL && entry != null) go(TourStep.IMPORT, entry.asset.archiveKey) },
        another = ::another,
        retry = {
            if (skipped.isEmpty() && target == null) onRetry()
            skipped = emptyList()
            go(TourStep.FILE, null)
            onDrivers()
        },
        skip = onFinish,
        review = { review = it },
        previous = if (skipped.isEmpty()) null else ({
            skipped = skipped.dropLast(1)
            go(TourStep.FILE, null)
        }),
    )
}

@Composable
internal fun Modifier.guideTarget(active: Boolean): Modifier {
    if (!active) return this
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(requester) { requester.bringIntoView() }
    val shape = MaterialTheme.shapes.medium
    return this.bringIntoViewRequester(requester)
        .semantics { stateDescription = "Walkthrough, next action" }
        .border(2.dp, Accent, shape).background(AccentDim, shape).padding(4.dp)
}

@Composable
internal fun GuideBar(guide: LiveGuide, mode: AppMode, currentTab: String, device: String, field: Boolean) {
    val advanced = mode == AppMode.ADVANCED
    val creators = if (field) "Crew" else "Creators"
    val (number, title, detail) = when (guide.action) {
        GuideAction.CREATORS -> Triple(1, "Open $creators", "Choose who to follow, then tap Done. If your game runs well, keep the system driver.")
        GuideAction.CHECKING -> Triple(2, "Checking your setup", "Looking for a suitable file and checking your folder…")
        GuideAction.FOLDER -> Triple(2, "Tap Choose a folder", "In Documents, create a Drivers folder. Open it, tap Use this folder, then Allow.")
        GuideAction.REVIEW_FOLDER -> Triple(2, "Review your folder", "Keep this folder or choose a different one for future downloads.")
        GuideAction.REVIEW_DRIVER -> Triple(3, "Review your driver", "You already have a copy. Tap Use saved file to continue.")
        GuideAction.NO_MATCH -> Triple(3, "Keep the system driver", "No confirmed match right now. Check your connection or review creators in Advanced.")
        GuideAction.DOWNLOAD -> Triple(3, if (guide.file?.documentUri == null) "Download the highlighted file" else "Download a new copy",
            if (advanced) "One suggestion for $device. Your usual filters stay saved." else "The file stays zipped. Your Android system driver stays unchanged.")
        GuideAction.TRANSFER -> Triple(3, "Saving your driver", "Wait for the file check. Keep the archive zipped.")
        GuideAction.INSTALL -> when {
            advanced && currentTab != "My drivers" -> Triple(4, "Open My drivers", "Your file is saved. Find the highlighted tab to see where it went.")
            advanced -> Triple(5, "Tap Install guide", "Check the file and see exactly where to find it in your emulator.")
            else -> Triple(5, "Tap Show install steps", "The file is saved. Your emulator is where you choose which driver to use.")
        }
        GuideAction.RESULT -> Triple(6, "Check your game", "Check the picture and performance, then choose an answer.")
    }
    val count = if (advanced) 6 else 4
    val index = if (advanced) number else if (number >= 5) number - 2 else number - 1
    Column(Modifier.fillMaxWidth().background(AccentDim)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(progress = { index / count.toFloat() }, strokeWidth = 3.dp,
                    modifier = Modifier.fillMaxSize(), color = Accent, trackColor = Accent.copy(alpha = .16f))
                Text("$index/$count", style = type.labelSmall, color = Accent)
            }
            Column(Modifier.weight(1f).heightIn(max = 102.dp).verticalScroll(rememberScrollState())
                .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }) {
                Text(title, style = type.titleSmall, color = OnSurface)
                Text(detail, style = type.bodySmall, color = Muted)
            }
            TextButton(onClick = guide.skip) { Text("Skip") }
        }
    }
}

@Composable
private fun OutcomeDialog(
    step: TourStep, canLog: Boolean, onBack: () -> Unit, onOutcome: (TourStep, DriverVerdict) -> Unit,
    onAnother: () -> Unit, onSkip: () -> Unit, onLog: () -> Unit,
) {
    val title = when (step) {
        TourStep.NO_MENU -> "No driver menu?"
        TourStep.RECOVERY -> "Switch back"
        TourStep.DONE -> "You’re all set"
        else -> "How did it run?"
    }
    AlertDialog(onDismissRequest = onBack, title = { Text(title) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (step) {
                TourStep.NO_MENU -> Text("Check Graphics in both the game and emulator settings. If there’s no driver option, leave System selected. Some emulators only use that driver.")
                TourStep.RECOVERY -> {
                    Text("Close the game. Open the emulator’s GPU driver menu, choose System, Default or your last working driver and restart the game. Keep your files and saves.")
                    ToolButton("Try another driver", Icons.Outlined.Refresh, action = onAnother)
                }
                TourStep.DONE -> {
                    Text("Find the steps again from your saved file. Replay the walkthrough from Help or Settings → Appearance.")
                    if (canLog) ToolButton("Log a test", Icons.Outlined.EditNote, action = onLog)
                }
                else -> {
                    Text("Try the same game and check the picture. If you haven’t tried it yet, go back to the install steps.")
                    ToolButton("It worked", Icons.Outlined.CheckCircle) { onOutcome(TourStep.DONE, DriverVerdict.WORKS) }
                    ToolButton("I had a problem", Icons.Outlined.Restore) { onOutcome(TourStep.RECOVERY, DriverVerdict.ISSUES) }
                    ToolButton("I couldn’t find the driver menu", Icons.Outlined.Search) { onOutcome(TourStep.NO_MENU, DriverVerdict.UNTESTED) }
                }
            }
        }
    }, confirmButton = {
        when (step) {
            TourStep.TEST -> TextButton(onClick = onBack) { Text("Back to install steps") }
            TourStep.RECOVERY -> Button(onClick = { onOutcome(TourStep.DONE, DriverVerdict.ISSUES) }) { Text("Finish") }
            else -> Button(onClick = onSkip) { Text("Finish") }
        }
    }, dismissButton = { TextButton(onClick = onSkip) { Text("Skip") } })
}
